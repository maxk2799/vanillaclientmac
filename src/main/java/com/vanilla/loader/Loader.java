package com.vanilla.loader;

import com.sun.tools.attach.VirtualMachine;
import com.sun.tools.attach.VirtualMachineDescriptor;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.net.URISyntaxException;
import java.util.HashSet;
import java.util.Set;

/**
 * Daemon entry point. The installed .exe launches this on login; it lives in
 * the system tray with no window, polls the local JVM list on a short cadence,
 * and attaches our agent to any Minecraft JVM that appears. This means the
 * user can keep launching Minecraft through the official launcher as normal —
 * Vanilla hooks in automatically within a second of the game window opening.
 *
 * Nothing is written to .minecraft/mods and no launcher profile is modified.
 */
public final class Loader {

    private static final Set<String> ATTACHED = new HashSet<>();
    private static volatile boolean enabled = true;

    public static void main(String[] args) throws Exception {
        boolean once = args.length > 0 && args[0].equals("--once");
        File selfJar = currentJar();

        if (once) {
            attachNow(selfJar);
            return;
        }

        installTray(selfJar);

        //noinspection InfiniteLoopStatement
        while (true) {
            if (enabled) scanAndAttach(selfJar);
            try { Thread.sleep(1500L); } catch (InterruptedException ignored) {}
        }
    }

    private static void scanAndAttach(File selfJar) {
        for (VirtualMachineDescriptor d : ProcessFinder.findMinecraft()) {
            if (ATTACHED.contains(d.id())) continue;
            try {
                System.out.println("[vanilla] attaching pid " + d.id());
                VirtualMachine vm = VirtualMachine.attach(d);
                try {
                    vm.loadAgent(selfJar.getAbsolutePath(), "injected=true");
                    ATTACHED.add(d.id());
                    System.out.println("[vanilla] pid " + d.id() + " is ours now.");
                } finally { vm.detach(); }
            } catch (Throwable t) {
                System.err.println("[vanilla] attach failed for pid " + d.id() + ": " + t.getMessage());
            }
        }
        // Drop entries that no longer correspond to a live JVM so a second
        // minecraft session gets hooked too.
        Set<String> live = new HashSet<>();
        for (VirtualMachineDescriptor d : VirtualMachine.list()) live.add(d.id());
        ATTACHED.retainAll(live);
    }

    private static void attachNow(File selfJar) throws Exception {
        for (VirtualMachineDescriptor d : ProcessFinder.findMinecraft()) {
            VirtualMachine vm = VirtualMachine.attach(d);
            try { vm.loadAgent(selfJar.getAbsolutePath(), "injected=true"); }
            finally { vm.detach(); }
            System.out.println("[vanilla] attached pid " + d.id());
        }
    }

    private static void installTray(File selfJar) {
        if (!SystemTray.isSupported()) {
            System.err.println("[vanilla] system tray unsupported — daemon running headless.");
            return;
        }
        try {
            SystemTray tray = SystemTray.getSystemTray();

            Image icon = buildIcon();
            PopupMenu menu = new PopupMenu();

            MenuItem status = new MenuItem("Vanilla — idle");
            status.setEnabled(false);
            menu.add(status);
            menu.addSeparator();

            CheckboxMenuItem onOff = new CheckboxMenuItem("Auto-attach", true);
            onOff.addItemListener(e -> enabled = onOff.getState());
            menu.add(onOff);

            MenuItem now = new MenuItem("Attach now");
            now.addActionListener(e -> {
                try { attachNow(selfJar); } catch (Exception ex) { ex.printStackTrace(); }
            });
            menu.add(now);

            MenuItem about = new MenuItem("About");
            about.addActionListener(e ->
                    JOptionPane.showMessageDialog(null,
                            "Vanilla Client\nTarget: Minecraft Java 26.x (Deep Freeze line)\nDaemon running in tray.",
                            "Vanilla", JOptionPane.INFORMATION_MESSAGE));
            menu.add(about);

            menu.addSeparator();
            MenuItem quit = new MenuItem("Quit");
            quit.addActionListener(e -> System.exit(0));
            menu.add(quit);

            TrayIcon ti = new TrayIcon(icon, "Vanilla", menu);
            ti.setImageAutoSize(true);
            tray.add(ti);

            // Update status label periodically so he can see at a glance
            // whether we're hooked.
            new Thread(() -> {
                while (true) {
                    status.setLabel("Vanilla — " + (ATTACHED.isEmpty() ? "idle" : "hooked (" + ATTACHED.size() + ")"));
                    try { Thread.sleep(1500); } catch (InterruptedException ignored) { return; }
                }
            }, "vanilla-tray-status").start();
        } catch (AWTException e) {
            System.err.println("[vanilla] tray err: " + e);
        }
    }

    private static Image buildIcon() {
        int s = 16;
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(s, s, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(20, 20, 24));
        g.fillRoundRect(0, 0, s, s, 4, 4);
        g.setColor(new Color(200, 200, 210));
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        g.drawString("V", 4, 12);
        g.dispose();
        return img;
    }

    private static File currentJar() throws URISyntaxException {
        return new File(Loader.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    }
}
