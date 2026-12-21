// vanilla.dll — loaded into the target Minecraft JVM by vanilla-injector.exe.
//
// Flow:
//   1. DllMain fires on LoadLibrary, spawns a worker thread (DllMain itself
//      must return fast — can't do long work there).
//   2. Worker thread calls JNI_GetCreatedJavaVMs via jvm.dll to grab the
//      live JavaVM pointer (we're already inside the game JVM — no attach
//      socket / hsperfdata required).
//   3. Finds `instrument.dll` next to jvm.dll — that's the native backing
//      library of java.lang.instrument.
//   4. Calls Agent_OnAttach(jvm, "<path to vanilla-agent.jar>=injected=true",
//      nullptr) — the same entry point the external Attach API jumps to on
//      vm.loadAgent(). From there the JVM reads the jar's Agent-Class
//      manifest attr (com.vanilla.agent.VanillaAgent) and invokes
//      agentmain(String, Instrumentation) on our Java code.
//
// Result: all of the Java module + GUI code we already wrote runs with a
// real java.lang.instrument.Instrumentation handle, no changes needed.

#include <windows.h>
#include <stdio.h>
#include <string.h>
#include <stdint.h>

// Minimal JNI types — avoid pulling in <jni.h> so this builds without the
// JDK headers installed at compile time. Target process supplies the real
// jvm.dll at runtime; we just need function signatures that match.
typedef void JavaVM;
typedef int32_t jint;
#define JNICALL __stdcall
#define JNI_OK 0

typedef jint (JNICALL *AgentOnAttach_t)(JavaVM* vm, char* options, void* reserved);
typedef jint (JNICALL *GetCreatedJavaVMs_t)(JavaVM** vmBuf, jint bufLen, jint* nVMs);

static HMODULE g_selfModule = NULL;

static void self_dir(char* out, size_t cap) {
    out[0] = 0;
    if (!g_selfModule) return;
    GetModuleFileNameA(g_selfModule, out, (DWORD)cap);
    char* slash = strrchr(out, '\\');
    if (slash) *(slash + 1) = 0;
}

static void jvm_sibling(const char* leaf, char* out, size_t cap) {
    HMODULE jvm = GetModuleHandleA("jvm.dll");
    if (!jvm) { out[0] = 0; return; }
    char jvmPath[MAX_PATH];
    GetModuleFileNameA(jvm, jvmPath, MAX_PATH);
    // typical layout on Windows HotSpot:
    //   <jre>\bin\server\jvm.dll   or   <jre>\bin\client\jvm.dll
    // instrument.dll lives at   <jre>\bin\instrument.dll
    char* lastSlash = strrchr(jvmPath, '\\');
    if (!lastSlash) { out[0] = 0; return; }
    *lastSlash = 0;
    lastSlash = strrchr(jvmPath, '\\');
    if (!lastSlash) { out[0] = 0; return; }
    *lastSlash = 0;
    snprintf(out, cap, "%s\\%s", jvmPath, leaf);
}

static DWORD WINAPI worker(LPVOID) {
    HMODULE jvm = GetModuleHandleA("jvm.dll");
    if (!jvm) {
        MessageBoxA(NULL, "jvm.dll not in target process — is this actually a JVM?",
                    "Vanilla", MB_OK | MB_ICONERROR);
        return 1;
    }

    GetCreatedJavaVMs_t getVMs =
        (GetCreatedJavaVMs_t)GetProcAddress(jvm, "JNI_GetCreatedJavaVMs");
    if (!getVMs) {
        MessageBoxA(NULL, "JNI_GetCreatedJavaVMs symbol not found", "Vanilla", MB_OK | MB_ICONERROR);
        return 2;
    }

    JavaVM* vm = NULL;
    jint n = 0;
    if (getVMs(&vm, 1, &n) != JNI_OK || n == 0 || !vm) {
        MessageBoxA(NULL, "No live JavaVM in process", "Vanilla", MB_OK | MB_ICONERROR);
        return 3;
    }

    char instrumentPath[MAX_PATH];
    jvm_sibling("instrument.dll", instrumentPath, sizeof(instrumentPath));
    HMODULE inst = LoadLibraryA(instrumentPath);
    if (!inst) {
        MessageBoxA(NULL, "failed to load instrument.dll next to jvm.dll",
                    "Vanilla", MB_OK | MB_ICONERROR);
        return 4;
    }

    AgentOnAttach_t onAttach = (AgentOnAttach_t)GetProcAddress(inst, "Agent_OnAttach");
    if (!onAttach) {
        MessageBoxA(NULL, "Agent_OnAttach not exported by instrument.dll",
                    "Vanilla", MB_OK | MB_ICONERROR);
        return 5;
    }

    // "<jar path>=<options>" is the shape Agent_OnAttach parses.
    char dir[MAX_PATH]; self_dir(dir, sizeof(dir));
    char agentArgs[MAX_PATH + 64];
    snprintf(agentArgs, sizeof(agentArgs), "%svanilla-agent.jar=injected=dll", dir);

    jint result = onAttach(vm, agentArgs, NULL);
    if (result != 0) {
        char msg[256];
        snprintf(msg, sizeof(msg), "Agent_OnAttach returned %d\nagent=%s", (int)result, agentArgs);
        MessageBoxA(NULL, msg, "Vanilla — agent load failed", MB_OK | MB_ICONWARNING);
    }
    return 0;
}

BOOL APIENTRY DllMain(HMODULE hModule, DWORD reason, LPVOID) {
    if (reason == DLL_PROCESS_ATTACH) {
        g_selfModule = hModule;
        DisableThreadLibraryCalls(hModule);
        HANDLE t = CreateThread(NULL, 0, worker, NULL, 0, NULL);
        if (t) CloseHandle(t);
    }
    return TRUE;
}
