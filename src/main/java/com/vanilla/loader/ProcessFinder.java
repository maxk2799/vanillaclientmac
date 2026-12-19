package com.vanilla.loader;

import com.sun.tools.attach.VirtualMachine;
import com.sun.tools.attach.VirtualMachineDescriptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Scans the local JVM process list for Minecraft candidates. Every known
 * launcher — Mojang's official launcher, Modrinth Launcher (Theseus),
 * Prism, MultiMC, GDLauncher, ATLauncher, CurseForge, Lunar's native shim —
 * eventually invokes net.minecraft.client.main.Main or a mod-loader shim
 * that chains into it. We match any of those, scanning both the attach
 * display name and the system properties of the live JVM (some launchers
 * strip the main-class string from the command line but still load it).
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
            // modrinth launcher (theseus)
            "com.modrinth.theseus",
            // prism / multimc wrappers
            "org.multimc.EntryPoint",
            "org.multimc.onesix.OneSixLauncher",
            "org.prismlauncher.EntryPoint",
            "org.prismlauncher.launcher.impl.StandardLauncher",
            // lunar
            "com.moonsworth.launcher",
            // tlauncher
            "org.tlauncher",
            "net.minecraft.client.Minecraft",
            "tlauncher",
            // common fingerprints in the command line even when main is wrapped
            "minecraftforge",
            "net.minecraft.client",
            ".minecraft/versions"
    };

    public static List<VirtualMachineDescriptor> findMinecraft() {
        List<VirtualMachineDescriptor> matches = new ArrayList<>();
        for (VirtualMachineDescriptor d : VirtualMachine.list()) {
            if (looksLikeMinecraft(d)) matches.add(d);
        }
        return matches;
    }

    private static boolean looksLikeMinecraft(VirtualMachineDescriptor d) {
        String name = d.displayName() == null ? "" : d.displayName();
        if (hits(name)) return true;

        // Deep check: attach briefly, read system properties, detach. Fast,
        // and lets us catch launchers that hide the main class entirely.
        try {
            VirtualMachine vm = VirtualMachine.attach(d);
            try {
                Properties p = vm.getSystemProperties();
                String cp   = p.getProperty("java.class.path", "");
                String main = p.getProperty("sun.java.command", "");
                if (hits(cp) || hits(main)) return true;
            } finally { vm.detach(); }
        } catch (Throwable ignored) {}
        return false;
    }

    private static boolean hits(String s) {
        if (s == null || s.isEmpty()) return false;
        for (String needle : NEEDLES) {
            if (s.contains(needle)) return true;
        }
        return false;
    }
}
