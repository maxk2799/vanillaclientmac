package com.vanilla.loader;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Shells out to vanilla-injector.exe to do real DLL injection (Vape-style),
 * bypassing the JDK Attach API entirely. The injector + DLL ship in the
 * same folder as this JVM's main EXE — jpackage layout:
 *   <install>\Vanilla.exe
 *   <install>\app\vanilla-all-X.X.X.jar      <- we're loaded from here
 *   <install>\runtime\...
 *   <install>\vanilla-injector.exe           <- portable app-image layout
 *   <install>\vanilla.dll
 *   <install>\vanilla-agent.jar
 *
 * The native files may also live beside the jar in <install>\app\ (the
 * jpackage EXE-installer layout puts the whole --input directory there).
 *
 * If the native pieces aren't present (dev build / mac), returns false and
 * callers should fall back to the JDK attach-API path.
 */
public final class NativeInjector {

    /** Full result of an inject call so the UI can show the exact error. */
    public static final class Result {
        public final boolean ok;
        public final String  message;
        Result(boolean ok, String msg) { this.ok = ok; this.message = msg; }
    }

    public static boolean isAvailable() {
        return findInjector() != null && findDll() != null;
    }

    public static Result inject(long pid) {
        File injector = findInjector();
        File dll      = findDll();
        if (injector == null) return new Result(false, "vanilla-injector.exe not found in install folder");
        if (dll == null)      return new Result(false, "vanilla.dll not found in install folder");

        // Make sure vanilla-agent.jar is next to the DLL (the DLL reads it
        // from the same directory). jpackage ships us under app/, so we need
        // to copy once to the install root.
        try {
            File src = currentJar();
            if (src != null) {
                File dst = new File(dll.getParentFile(), "vanilla-agent.jar");
                if (!dst.exists() || dst.length() != src.length()
                        || dst.lastModified() != src.lastModified()) {
                    java.nio.file.Files.copy(src.toPath(), dst.toPath(),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            }
        } catch (Exception e) {
            return new Result(false, "couldn't stage vanilla-agent.jar: " + e.getMessage());
        }

        try {
            ProcessBuilder pb = new ProcessBuilder(
                    injector.getAbsolutePath(),
                    String.valueOf(pid),
                    dll.getAbsolutePath());
            pb.redirectErrorStream(true);
            Process p = pb.start();

            StringBuilder out = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) out.append(line).append('\n');
            }
            int exit = p.waitFor();
            String tail = out.toString().trim();
            if (exit == 0) return new Result(true, tail.isEmpty() ? "injected" : tail);
            return new Result(false, "injector exit " + exit + (tail.isEmpty() ? "" : ": " + tail));
        } catch (Exception e) {
            return new Result(false, e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private static File findInjector() {
        return findNearInstall("vanilla-injector.exe");
    }

    private static File findDll() {
        return findNearInstall("vanilla.dll");
    }

    /** Look next to the jar first (installer app/), then in the app-image root. */
    private static File findNearInstall(String name) {
        File jar = currentJar();
        if (jar == null) return null;
        File app = jar.getParentFile();
        if (app == null) return null;
        File[] dirs = { app, app.getParentFile() };
        for (File dir : dirs) {
            if (dir == null) continue;
            File f = new File(dir, name);
            if (f.isFile()) return f;
        }
        return null;
    }

    private static File currentJar() {
        try {
            return new File(NativeInjector.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
        } catch (Exception e) { return null; }
    }
}
