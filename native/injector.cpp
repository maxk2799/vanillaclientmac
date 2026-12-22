// vanilla-injector.exe - inject vanilla.dll and wait for its real result.
//
// Usage:
//   vanilla-injector.exe <pid> <absolute-path-to-vanilla.dll>
//
// The old injector treated a non-NULL LoadLibraryW return as success even
// though vanilla.dll only starts an asynchronous worker. This one creates a
// small shared result block and request/done events before LoadLibraryW runs.
// The worker in vanilla.dll signals "done" only after Agent_OnAttach returns.

#define WIN32_LEAN_AND_MEAN
#define NOMINMAX
#include <windows.h>

#include <cstdarg>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <cwchar>
#include <string>
#include <vector>

namespace {

struct InjectResult {
    DWORD code;
    wchar_t message[512];
};

struct UniqueHandle {
    HANDLE h;
    explicit UniqueHandle(HANDLE value = nullptr) : h(value) {}
    ~UniqueHandle() {
        if (h != nullptr && h != INVALID_HANDLE_VALUE) CloseHandle(h);
    }
    UniqueHandle(const UniqueHandle&) = delete;
    UniqueHandle& operator=(const UniqueHandle&) = delete;
};

template <typename F>
struct ScopeExit {
    F fn;
    explicit ScopeExit(F f) : fn(f) {}
    ~ScopeExit() { fn(); }
    ScopeExit(const ScopeExit&) = delete;
    ScopeExit& operator=(const ScopeExit&) = delete;
};

void write_utf8(const std::wstring& text) {
    HANDLE out = GetStdHandle(STD_OUTPUT_HANDLE);
    if (out == nullptr || out == INVALID_HANDLE_VALUE) return;
    if (text.empty()) return;
    int bytes = WideCharToMultiByte(CP_UTF8, 0, text.data(), static_cast<int>(text.size()),
                                    nullptr, 0, nullptr, nullptr);
    if (bytes <= 0) return;
    std::string utf8(static_cast<size_t>(bytes), '\0');
    WideCharToMultiByte(CP_UTF8, 0, text.data(), static_cast<int>(text.size()),
                        utf8.data(), bytes, nullptr, nullptr);
    DWORD wrote = 0;
    WriteFile(out, utf8.data(), static_cast<DWORD>(utf8.size()), &wrote, nullptr);
}

void write_line(const std::wstring& text) {
    write_utf8(text + L"\r\n");
}

std::wstring win32_error(DWORD code) {
    wchar_t* buffer = nullptr;
    DWORD n = FormatMessageW(FORMAT_MESSAGE_ALLOCATE_BUFFER | FORMAT_MESSAGE_FROM_SYSTEM |
                                 FORMAT_MESSAGE_IGNORE_INSERTS,
                             nullptr, code, MAKELANGID(LANG_NEUTRAL, SUBLANG_DEFAULT),
                             reinterpret_cast<wchar_t*>(&buffer), 0, nullptr);
    std::wstring message = n && buffer ? std::wstring(buffer, n) : L"unknown error";
    if (buffer) LocalFree(buffer);
    while (!message.empty() &&
           (message.back() == L'\r' || message.back() == L'\n' || message.back() == L' ')) {
        message.pop_back();
    }
    return L"GetLastError=" + std::to_wstring(code) + L" (" + message + L")";
}

struct Names {
    std::wstring mapping;
    std::wstring request;
    std::wstring done;
    std::wstring lock;
};

Names names_for(DWORD pid) {
    std::wstring suffix = L"_" + std::to_wstring(pid);
    return Names{
        L"Local\\VanillaInjectResult" + suffix,
        L"Local\\VanillaInjectRequest" + suffix,
        L"Local\\VanillaInjectDone" + suffix,
        L"Local\\VanillaInjectLock" + suffix,
    };
}

std::wstring hex_pointer_value(DWORD value) {
    wchar_t buf[24];
    std::swprintf(buf, sizeof(buf) / sizeof(buf[0]), L"0x%08lX", static_cast<unsigned long>(value));
    return buf;
}

}  // namespace

int wmain(int argc, wchar_t** argv) {
    auto fail = [](int code, const std::wstring& message) {
        write_line(message);
        return code;
    };

    if (argc < 3) {
        return fail(1, L"usage: vanilla-injector.exe <pid> <absolute-path-to-vanilla.dll>");
    }

    wchar_t* end = nullptr;
    unsigned long parsedPid = std::wcstoul(argv[1], &end, 10);
    if (end == argv[1] || *end != L'\0' || parsedPid == 0 || parsedPid > 0xFFFFFFFFul) {
        return fail(2, L"invalid pid: " + std::wstring(argv[1]));
    }
    DWORD pid = static_cast<DWORD>(parsedPid);

    std::vector<wchar_t> fullPath(32768);
    DWORD fullLen = GetFullPathNameW(argv[2], static_cast<DWORD>(fullPath.size()),
                                      fullPath.data(), nullptr);
    if (fullLen == 0 || fullLen >= fullPath.size()) {
        return fail(2, L"could not resolve DLL path: " + std::wstring(argv[2]) + L" (" +
                           win32_error(GetLastError()) + L")");
    }
    std::wstring dllPath(fullPath.data(), fullLen);
    DWORD attrs = GetFileAttributesW(dllPath.c_str());
    if (attrs == INVALID_FILE_ATTRIBUTES || (attrs & FILE_ATTRIBUTE_DIRECTORY)) {
        return fail(2, L"DLL file not found: " + dllPath);
    }
    if (dllPath.size() + 1 > 32767) {
        return fail(2, L"DLL path is too long");
    }

    Names names = names_for(pid);

    UniqueHandle lock(CreateMutexW(nullptr, FALSE, names.lock.c_str()));
    if (!lock.h) return fail(3, L"CreateMutexW failed: " + win32_error(GetLastError()));
    DWORD lockWait = WaitForSingleObject(lock.h, 30000);
    if (lockWait != WAIT_OBJECT_0 && lockWait != WAIT_ABANDONED) {
        return fail(3, L"another injection into pid " + std::to_wstring(pid) +
                           L" is still running (mutex wait " + std::to_wstring(lockWait) + L")");
    }
    ScopeExit unlock([&] {
        ReleaseMutex(lock.h);
        CloseHandle(lock.h);
        lock.h = nullptr;
    });

    UniqueHandle mapping(CreateFileMappingW(INVALID_HANDLE_VALUE, nullptr, PAGE_READWRITE, 0,
                                            sizeof(InjectResult), names.mapping.c_str()));
    if (!mapping.h) return fail(4, L"CreateFileMappingW failed: " + win32_error(GetLastError()));
    void* view = MapViewOfFile(mapping.h, FILE_MAP_ALL_ACCESS, 0, 0, sizeof(InjectResult));
    if (!view) return fail(4, L"MapViewOfFile failed: " + win32_error(GetLastError()));
    ScopeExit unmap([&] { UnmapViewOfFile(view); });
    ZeroMemory(view, sizeof(InjectResult));

    // These event objects persist while vanilla.dll's worker thread is alive.
    UniqueHandle request(CreateEventW(nullptr, FALSE, FALSE, names.request.c_str()));
    if (!request.h) return fail(5, L"CreateEventW(request) failed: " + win32_error(GetLastError()));
    UniqueHandle done(CreateEventW(nullptr, FALSE, FALSE, names.done.c_str()));
    if (!done.h) return fail(5, L"CreateEventW(done) failed: " + win32_error(GetLastError()));
    ResetEvent(request.h);
    ResetEvent(done.h);

    UniqueHandle process(OpenProcess(PROCESS_CREATE_THREAD | PROCESS_QUERY_INFORMATION |
                                         PROCESS_VM_OPERATION | PROCESS_VM_WRITE |
                                         PROCESS_VM_READ,
                                     FALSE, pid));
    if (!process.h) return fail(6, L"OpenProcess failed (pid " + std::to_wstring(pid) +
                                      L"): " + win32_error(GetLastError()));

    SIZE_T pathBytes = (dllPath.size() + 1) * sizeof(wchar_t);
    void* remote = VirtualAllocEx(process.h, nullptr, pathBytes, MEM_COMMIT | MEM_RESERVE,
                                  PAGE_READWRITE);
    if (!remote) return fail(7, L"VirtualAllocEx failed: " + win32_error(GetLastError()));

    bool freeRemoteOnExit = true;
    ScopeExit freeRemote([&] {
        if (freeRemoteOnExit && remote) VirtualFreeEx(process.h, remote, 0, MEM_RELEASE);
    });

    SIZE_T written = 0;
    if (!WriteProcessMemory(process.h, remote, dllPath.c_str(), pathBytes, &written) ||
        written != pathBytes) {
        return fail(8, L"WriteProcessMemory failed: " + win32_error(GetLastError()));
    }

    HMODULE kernel = GetModuleHandleW(L"kernel32.dll");
    FARPROC loadLibraryAddress = kernel ? GetProcAddress(kernel, "LoadLibraryW") : nullptr;
    if (!loadLibraryAddress) {
        return fail(9, L"could not resolve LoadLibraryW in kernel32.dll");
    }

    UniqueHandle thread(CreateRemoteThread(process.h, nullptr, 0,
                                           reinterpret_cast<LPTHREAD_START_ROUTINE>(loadLibraryAddress),
                                           remote, 0, nullptr));
    if (!thread.h) return fail(10, L"CreateRemoteThread failed: " + win32_error(GetLastError()));

    DWORD threadWait = WaitForSingleObject(thread.h, 15000);
    if (threadWait == WAIT_TIMEOUT) {
        // The remote thread still owns the path buffer in the target.
        freeRemoteOnExit = false;
        return fail(11, L"timed out waiting for LoadLibraryW in pid " + std::to_wstring(pid) +
                            L" (target may be starting up or blocked)");
    }
    if (threadWait != WAIT_OBJECT_0) {
        return fail(11, L"waiting for remote LoadLibraryW failed: " + win32_error(GetLastError()));
    }

    DWORD threadExit = 0;
    if (!GetExitCodeThread(thread.h, &threadExit)) {
        return fail(11, L"GetExitCodeThread failed: " + win32_error(GetLastError()));
    }

    // The remote call finished, so it no longer reads the remote path copy.
    freeRemoteOnExit = false;
    if (remote) {
        VirtualFreeEx(process.h, remote, 0, MEM_RELEASE);
        remote = nullptr;
    }

    if (!SetEvent(request.h)) {
        return fail(12, L"SetEvent(request) failed: " + win32_error(GetLastError()));
    }

    // If LoadLibraryW returned NULL there is no worker to answer. Give an
    // already-running worker a chance to answer anyway (the low DWORD of an
    // HMODULE is not a reliable success indicator on 64-bit Windows).
    DWORD doneWait = WaitForSingleObject(done.h, threadExit == 0 ? 2000 : 30000);
    if (doneWait != WAIT_OBJECT_0) {
        if (threadExit == 0) {
            return fail(13, L"LoadLibraryW returned NULL in pid " + std::to_wstring(pid) +
                                L" - DLL load failed inside the target (wrong architecture, missing runtime, or blocked)");
        }
        return fail(14, L"vanilla.dll is loaded in pid " + std::to_wstring(pid) +
                            L" but did not answer the injection request. " +
                            L"If an older Vanilla DLL was already injected, restart Minecraft and try again.");
    }

    InjectResult result{};
    std::memcpy(&result, view, sizeof(result));
    result.message[511] = L'\0';
    if (result.code != 0) {
        std::wstring message = L"injection worker failed in pid " + std::to_wstring(pid) +
                               L" (code " + std::to_wstring(result.code) + L"): " +
                               std::wstring(result.message);
        return fail(15, message);
    }

    write_line(L"injected pid " + std::to_wstring(pid) + L": agent loaded (remote LoadLibrary exit " +
               hex_pointer_value(threadExit) + L")");
    return 0;
}
