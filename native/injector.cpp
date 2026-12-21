// vanilla-injector.exe — classic Windows DLL injection.
// Usage:
//   vanilla-injector.exe <pid> <absolute-path-to-vanilla.dll>
// Exits 0 on success, non-zero on failure. Writes a short reason to stderr.
//
// Injection sequence:
//   OpenProcess(ALL_ACCESS) -> VirtualAllocEx -> WriteProcessMemory
//   -> CreateRemoteThread(LoadLibraryW, dllPath)
//   -> WaitForSingleObject -> read GetExitCodeThread (= HMODULE of our DLL)
//
// This is the same mechanism commercial injectable clients (Vape V4 etc)
// use — bypasses the JDK Attach API entirely and works regardless of
// hsperfdata / -XX:-UsePerfData / bundled JREs / class-sharing archives.

#include <windows.h>
#include <stdio.h>
#include <stdlib.h>

int wmain(int argc, wchar_t** argv) {
    if (argc < 3) {
        fwprintf(stderr, L"usage: %s <pid> <dll path>\n", argv[0]);
        return 1;
    }

    DWORD pid = (DWORD)_wtoi(argv[1]);
    wchar_t* dllPath = argv[2];

    HANDLE hProc = OpenProcess(PROCESS_CREATE_THREAD | PROCESS_QUERY_INFORMATION
                             | PROCESS_VM_OPERATION  | PROCESS_VM_WRITE
                             | PROCESS_VM_READ, FALSE, pid);
    if (!hProc) {
        fwprintf(stderr, L"OpenProcess failed (pid %lu, GetLastError=%lu)\n", pid, GetLastError());
        return 2;
    }

    SIZE_T size = (wcslen(dllPath) + 1) * sizeof(wchar_t);
    LPVOID remote = VirtualAllocEx(hProc, NULL, size, MEM_COMMIT | MEM_RESERVE, PAGE_READWRITE);
    if (!remote) {
        fwprintf(stderr, L"VirtualAllocEx failed (GetLastError=%lu)\n", GetLastError());
        CloseHandle(hProc);
        return 3;
    }

    if (!WriteProcessMemory(hProc, remote, dllPath, size, NULL)) {
        fwprintf(stderr, L"WriteProcessMemory failed\n");
        VirtualFreeEx(hProc, remote, 0, MEM_RELEASE);
        CloseHandle(hProc);
        return 4;
    }

    HMODULE kernel = GetModuleHandleW(L"kernel32.dll");
    LPTHREAD_START_ROUTINE loadLib =
        (LPTHREAD_START_ROUTINE)GetProcAddress(kernel, "LoadLibraryW");
    if (!loadLib) {
        fwprintf(stderr, L"GetProcAddress(LoadLibraryW) failed\n");
        VirtualFreeEx(hProc, remote, 0, MEM_RELEASE);
        CloseHandle(hProc);
        return 5;
    }

    HANDLE hThread = CreateRemoteThread(hProc, NULL, 0, loadLib, remote, 0, NULL);
    if (!hThread) {
        fwprintf(stderr, L"CreateRemoteThread failed (GetLastError=%lu)\n", GetLastError());
        VirtualFreeEx(hProc, remote, 0, MEM_RELEASE);
        CloseHandle(hProc);
        return 6;
    }

    WaitForSingleObject(hThread, 15000);
    DWORD loadedModule = 0;
    GetExitCodeThread(hThread, &loadedModule);
    CloseHandle(hThread);
    VirtualFreeEx(hProc, remote, 0, MEM_RELEASE);
    CloseHandle(hProc);

    if (loadedModule == 0) {
        fwprintf(stderr, L"remote LoadLibraryW returned NULL — DLL load failed inside target\n");
        return 7;
    }

    wprintf(L"injected: HMODULE=0x%lx in pid %lu\n", loadedModule, pid);
    return 0;
}
