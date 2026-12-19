package com.vanilla.loader;

import com.sun.tools.attach.VirtualMachine;
import com.sun.tools.attach.VirtualMachineDescriptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

/**
 * Finds Minecraft JVMs to attach to.
 *
 * Two strategies in sequence:
 *
 *  A) VirtualMachine.list() — the Attach API's own discovery. Works on JVMs
 *     that write hsperfdata. Modern game launchers often disable perfdata,
 *     so this frequently returns only the daemon itself.
 *
 *  B) Process-table scan — enumerate every java.exe / javaw.exe on the box
 *     via ProcessHandle, attempt VirtualMachine.attach(pid) on each. Attach
 *     by PID uses the on-demand Attach Listener socket, which is present
 *     even on JVMs without hsperfdata. Then read system properties and
 *     check if they fingerprint as Minecraft.
 *
 * Strategy B is the real workhorse on Windows.
 */
public final class ProcessFinder {

    private static final String[] NEEDLES = {
            // vanilla / mojang
            "net.minecraft.client.main.Main",
            "com.mojang.minecraft.client.Launch",
            // legacy forge / loaders
            "net.minecraft.launchwrapper.Launch",
            "cpw.mods.bootstraplauncher.BootstrapLauncher",
            "io.github.zekerzhayard.forgewrapper.installer.Main",
            "net.minecraftforge.fml.loading.FMLLoader",
            // fabric
            "net.fabricmc.loader.impl.launch.knot.KnotClient",
            "net.fabricmc.loader.impl.launch.knot.Knot",
            // quilt
            "org.quiltmc.loader.impl.launch.knot.KnotClient",
            "org.quiltmc.loader.impl.launch.knot.Knot",
            // neoforge
            "net.neoforged.fml.loading.FMLLoader",
            "net.neoforged.neoforge.client.NeoForgeClient",
            // launchers that wrap the above
            "com.modrinth.theseus",
            "org.multimc.EntryPoint",
            "org.prismlauncher.EntryPoint",
            "com.moonsworth.launcher",
            "org.tlauncher",
            // path heuristics
            "minecraftforge",
            ".minecraft/versions",
            ".minecraft\\versions",
            "\\minecraft\\",
            "/minecraft/"
    };

    public static List<VirtualMachineDescriptor> findMinecraft() {
        List<VirtualMachineDescriptor> matches = new ArrayList<>();

        // --- strategy A: hsperfdata-based discovery ---
        for (VirtualMachineDescriptor d : VirtualMachine.list()) {
            if (isSelf(d.id())) continue;
            if (nameMatches(d.displayName())) { matches.add(d); continue; }
            if (deepAttachMatches(d.id())) matches.add(d);
        }

        // --- strategy B: process-table walk ---
        long selfPid = ProcessHandle.current().pid();
        ProcessHandle.allProcesses().forEach(ph -> {
            long pid = ph.pid();
            if (pid == selfPid) return;
            Optional<String> cmd = ph.info().command();
            if (cmd.isEmpty()) return;
            String exe = cmd.get().toLowerCase();
            if (!exe.endsWith("java.exe") && !exe.endsWith("javaw.exe")
                    && !exe.endsWith("/java") && !exe.endsWith("/javaw")) return;
            // skip if we already found it via list()
            String id = String.valueOf(pid);
            for (VirtualMachineDescriptor d : matches) if (d.id().equals(id)) return;
            if (attachAndCheck(id)) matches.add(new PidDescriptor(id));
        });

        return matches;
    }

    // ---- helpers ----

    private static boolean isSelf(String id) {
        try { return Long.parseLong(id) == ProcessHandle.current().pid(); }
        catch (NumberFormatException e) { return false; }
    }

    private static boolean nameMatches(String display) {
        if (display == null || display.isEmpty()) return false;
        for (String n : NEEDLES) if (display.contains(n)) return true;
        return false;
    }

    private static boolean deepAttachMatches(String pid) {
        return attachAndCheck(pid);
    }

    private static boolean attachAndCheck(String pid) {
        try {
            VirtualMachine vm = VirtualMachine.attach(pid);
            try {
                Properties p = vm.getSystemProperties();
                String cp   = p.getProperty("java.class.path", "");
                String main = p.getProperty("sun.java.command", "");
                String home = p.getProperty("user.dir", "");
                return matches(cp) || matches(main) || matches(home);
            } finally { vm.detach(); }
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean matches(String s) {
        if (s == null || s.isEmpty()) return false;
        for (String n : NEEDLES) if (s.contains(n)) return true;
        return false;
    }

    /** VirtualMachineDescriptor shim for strategy-B hits — the Attach API
     *  normally produces these itself via list(). We fabricate one around a
     *  raw PID so the caller's code path is uniform. */
    private static final class PidDescriptor extends VirtualMachineDescriptor {
        PidDescriptor(String id) { super(DUMMY, id, "pid-scan:" + id); }
    }

    // Need a concrete AttachProvider only so we can instantiate the
    // Descriptor; we never actually use the provider.
    private static final com.sun.tools.attach.spi.AttachProvider DUMMY =
            new com.sun.tools.attach.spi.AttachProvider() {
                @Override public String name()  { return "pid-scan"; }
                @Override public String type()  { return "sun"; }
                @Override public VirtualMachine attachVirtualMachine(String id) { return null; }
                @Override public List<VirtualMachineDescriptor> listVirtualMachines() { return List.of(); }
            };
}
