// vanilla.dll - loaded into Minecraft by vanilla-injector.exe.
//
// The DLL stays resident and waits for commands from the injector. For every
// request it:
//   1. attaches the worker thread to the target JavaVM,
//   2. loads the target JRE's real instrument.dll (<jre>\bin\instrument.dll),
//   3. calls Agent_OnAttach("<vanilla-agent.jar>=injected=dll"),
//   4. writes the true result into shared memory and signals the injector.
//
// Attaching the worker thread to the JavaVM before Agent_OnAttach is essential:
// libinstrument assumes it is called on a thread that already has a JNIEnv.

#define WIN32_LEAN_AND_MEAN
#define NOMINMAX
#include <windows.h>

#include <cstdarg>
#include <cstdint>
#include <cstdio>
#include <cwchar>
#include <string>
#include <vector>

namespace {

typedef std::int32_t jint;
constexpr jint JNI_OK = 0;

struct JavaVM_;
typedef struct JavaVM_ JavaVM;

struct JNIInvokeInterface_ {
    void* reserved0;
    void* reserved1;
    void* reserved2;
    jint(__stdcall* DestroyJavaVM)(JavaVM*);
    jint(__stdcall* AttachCurrentThread)(JavaVM*, void**, void*);
    jint(__stdcall* DetachCurrentThread)(JavaVM*);
    jint(__stdcall* GetEnv)(JavaVM*, void**, jint);
    jint(__stdcall* AttachCurrentThreadAsDaemon)(JavaVM*, void**, void*);
};

struct JavaVM_ {
    const JNIInvokeInterface_* functions;
};

struct InjectResult {
    DWORD code;
    wchar_t message[512];
};

typedef jint(__stdcall* GetCreatedJavaVMs_t)(JavaVM**, jint, jint*);
typedef jint(__stdcall* AgentOnAttach_t)(JavaVM*, char*, void*);

HMODULE g_selfModule = nullptr;

struct Names {
    std::wstring mapping;
    std::wstring request;
    std::wstring done;
};

Names names_for_current_process() {
    std::wstring suffix = L"_" + std::to_wstring(GetCurrentProcessId());
    return Names{
        L"Local\\VanillaInjectResult" + suffix,
        L"Local\\VanillaInjectRequest" + suffix,
        L"Local\\VanillaInjectDone" + suffix,
    };
}

void set_result(InjectResult* result, DWORD code, const std::wstring& message) {
    result->code = code;
    wcsncpy_s(result->message, sizeof(result->message) / sizeof(result->message[0]),
              message.c_str(), _TRUNCATE);
}

std::wstring module_path(HMODULE module) {
    wchar_t buffer[32768];
    DWORD n = GetModuleFileNameW(module, buffer, static_cast<DWORD>(sizeof(buffer) / sizeof(buffer[0])));
    if (n == 0 || n >= sizeof(buffer) / sizeof(buffer[0])) return L"";
    return std::wstring(buffer, n);
}

std::wstring parent_directory(const std::wstring& path) {
    size_t slash = path.find_last_of(L"\\/");
    if (slash == std::wstring::npos) return L"";
    return path.substr(0, slash);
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

bool file_exists(const std::wstring& path) {
    DWORD attrs = GetFileAttributesW(path.c_str());
    return attrs != INVALID_FILE_ATTRIBUTES && !(attrs & FILE_ATTRIBUTE_DIRECTORY);
}

// HotSpot puts jvm.dll in <jre>\bin\server and instrument.dll in <jre>\bin.
// Search a few layouts so jlink runtimes and unusual distributions also work.
std::wstring find_instrument_path() {
    HMODULE jvm = GetModuleHandleW(L"jvm.dll");
    if (!jvm) return L"";
    std::wstring jvmDir = parent_directory(module_path(jvm));
    if (jvmDir.empty()) return L"";
    std::wstring binDir = parent_directory(jvmDir);
    std::wstring jreRoot = parent_directory(binDir);
    std::vector<std::wstring> candidates;
    if (!binDir.empty()) candidates.push_back(binDir + L"\\instrument.dll");
    candidates.push_back(jvmDir + L"\\instrument.dll");
    if (!jreRoot.empty()) {
        candidates.push_back(jreRoot + L"\\bin\\instrument.dll");
        candidates.push_back(jreRoot + L"\\instrument.dll");
    }
    for (const std::wstring& candidate : candidates) {
        if (file_exists(candidate)) return candidate;
    }
    return L"";
}

std::string wide_to_utf8(const std::wstring& value) {
    int bytes = WideCharToMultiByte(CP_UTF8, 0, value.data(), static_cast<int>(value.size()),
                                    nullptr, 0, nullptr, nullptr);
    if (bytes <= 0) return std::string();
    std::string out(static_cast<size_t>(bytes), '\0');
    WideCharToMultiByte(CP_UTF8, 0, value.data(), static_cast<int>(value.size()),
                        out.data(), bytes, nullptr, nullptr);
    return out;
}

void run_injection(InjectResult* result) {
    HMODULE jvm = GetModuleHandleW(L"jvm.dll");
    if (!jvm) {
        set_result(result, 1, L"jvm.dll is not loaded in this process - target is not a Java VM");
        return;
    }

    GetCreatedJavaVMs_t getVMs = reinterpret_cast<GetCreatedJavaVMs_t>(
        GetProcAddress(jvm, "JNI_GetCreatedJavaVMs"));
    if (!getVMs) {
        set_result(result, 2, L"JNI_GetCreatedJavaVMs was not exported by jvm.dll");
        return;
    }

    JavaVM* vm = nullptr;
    jint vmCount = 0;
    jint rc = getVMs(&vm, 1, &vmCount);
    if (rc != JNI_OK || vmCount == 0 || !vm || !vm->functions) {
        set_result(result, 3, L"no live JavaVM in process (JNI_GetCreatedJavaVMs returned " +
                                  std::to_wstring(rc) + L", count " + std::to_wstring(vmCount) + L")");
        return;
    }

    std::wstring selfDir = parent_directory(module_path(g_selfModule));
    std::wstring agentJar = selfDir + L"\\vanilla-agent.jar";
    if (!file_exists(agentJar)) {
        set_result(result, 4, L"vanilla-agent.jar is missing next to vanilla.dll: " + agentJar);
        return;
    }

    HMODULE instrument = GetModuleHandleW(L"instrument.dll");
    std::wstring instrumentPath;
    if (!instrument) {
        instrumentPath = find_instrument_path();
        if (instrumentPath.empty()) {
            set_result(result, 5, L"could not find instrument.dll next to jvm.dll (`<jre>\\bin\\instrument.dll`)");
            return;
        }
        instrument = LoadLibraryExW(instrumentPath.c_str(), nullptr,
                                   LOAD_LIBRARY_SEARCH_DLL_LOAD_DIR | LOAD_LIBRARY_SEARCH_DEFAULT_DIRS);
        if (!instrument) {
            set_result(result, 6, L"LoadLibraryExW failed for " + instrumentPath + L": " +
                                      win32_error(GetLastError()));
            return;
        }
    }

    AgentOnAttach_t onAttach = reinterpret_cast<AgentOnAttach_t>(
        GetProcAddress(instrument, "Agent_OnAttach"));
    if (!onAttach) {
        set_result(result, 7, L"Agent_OnAttach is not exported by instrument.dll");
        return;
    }

    // libinstrument expects the caller to already be attached to the VM.
    void* env = nullptr;
    jint attachRc = vm->functions->AttachCurrentThreadAsDaemon(vm, &env, nullptr);
    if (attachRc != JNI_OK) {
        set_result(result, 8, L"AttachCurrentThreadAsDaemon failed with JNI result " +
                                  std::to_wstring(attachRc));
        return;
    }

    std::wstring wideArgs = agentJar + L"=injected=dll";
    std::string args = wide_to_utf8(wideArgs);
    if (args.empty()) {
        vm->functions->DetachCurrentThread(vm);
        set_result(result, 9, L"could not encode the agent path as UTF-8");
        return;
    }

    jint agentRc = onAttach(vm, args.data(), nullptr);
    vm->functions->DetachCurrentThread(vm);
    if (agentRc != JNI_OK) {
        set_result(result, 10, L"Agent_OnAttach returned " + std::to_wstring(agentRc) +
                                   L" for " + agentJar);
        return;
    }

    set_result(result, 0, L"agent attached");
}

DWORD WINAPI worker(LPVOID) {
    Names names = names_for_current_process();

    HANDLE request = OpenEventW(SYNCHRONIZE | EVENT_MODIFY_STATE, FALSE, names.request.c_str());
    if (!request) return 1;
    HANDLE done = OpenEventW(EVENT_MODIFY_STATE | SYNCHRONIZE, FALSE, names.done.c_str());
    if (!done) {
        CloseHandle(request);
        return 2;
    }

    for (;;) {
        DWORD wait = WaitForSingleObject(request, INFINITE);
        if (wait != WAIT_OBJECT_0) break;

        HANDLE mapping = OpenFileMappingW(FILE_MAP_READ | FILE_MAP_WRITE, FALSE,
                                          names.mapping.c_str());
        if (!mapping) {
            SetEvent(done);
            continue;
        }
        void* view = MapViewOfFile(mapping, FILE_MAP_ALL_ACCESS, 0, 0, sizeof(InjectResult));
        if (!view) {
            CloseHandle(mapping);
            SetEvent(done);
            continue;
        }

        InjectResult* result = reinterpret_cast<InjectResult*>(view);
        ZeroMemory(result, sizeof(InjectResult));
        run_injection(result);

        UnmapViewOfFile(view);
        CloseHandle(mapping);
        SetEvent(done);
    }

    CloseHandle(done);
    CloseHandle(request);
    return 0;
}

}  // namespace

BOOL APIENTRY DllMain(HMODULE module, DWORD reason, LPVOID) {
    if (reason == DLL_PROCESS_ATTACH) {
        g_selfModule = module;
        DisableThreadLibraryCalls(module);
        HANDLE thread = CreateThread(nullptr, 0, worker, nullptr, 0, nullptr);
        if (thread) CloseHandle(thread);
    }
    return TRUE;
}
