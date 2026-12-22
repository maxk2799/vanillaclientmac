package com.vanilla.loader;

import com.sun.tools.attach.VirtualMachine;
import com.sun.tools.attach.VirtualMachineDescriptor;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Daemon entry. Lives in the tray, scans for Minecraft JVMs, and injects
 * through the native DLL path when it is installed. Every target PID can be
 * in exactly one of three states: idle, in-flight, or hooked. That reservation
 * is atomic, so the auto scanner and a manual click cannot inject the same
 * JVM twice or emit duplicate tray notifications.
 *
 * Log lives at %APPDATA%\Vanilla\vanilla.log.
 */
public final class Loader {

    private static final Set<Long> ATTACHED = ConcurrentHashMap.newKeySet();
    private static final Set<Long> IN_FLIGHT = ConcurrentHashMap.newKeySet();
    private static final ConcurrentHashMap<Long, Long> RETRY_AFTER = new ConcurrentHashMap<>();
    private static final long SCAN_INTERVAL_MS = 1_500L;
    private static final long AUTO_RETRY_MS = 30_000L;

    private static volatile boolean enabled = true;
    private static int emptyScans = 0;
    private static boolean warnedNoMc = false;
    private static ControlPanel panel;

    public static void main(String[] args) throws Exception {
        Log.init();

        // --uninstall path: triggered from Add/Remove Programs
        for (String a : args) if ("--uninstall".equals(a)) { SelfInstaller.uninstallAndExit(); return; }

        // first-run self-install dialog (unless --no-install / --daemon)
        boolean skipInstall = false;
        for (String a : args) if ("--no-install".equals(a) || "--daemon".equals(a)) skipInstall = true;
        if (!skipInstall && SelfInstaller.maybeInstall()) return;

        // single-instance lock - a second launch raises the existing window
        if (!SingleInstance.claim(() -> { if (panel != null) panel.show(); })) {
            Log.info("another Vanilla is already running - handing off and exiting");
            return;
        }

        boolean once = args.length > 0 && args[0].equals("--once");
        File selfJar = currentJar();
        Log.info("daemon starting - jar=" + selfJar.getAbsolutePath());

        if (once) {
            int n = injectAllOnce(selfJar);
            Log.info("one-shot injection - hooked " + n + " JVM(s)");
            return;
        }

        installTray(selfJar);

        // Launch the control panel window unless asked for silent-daemon mode
        boolean silent = false;
        for (String a : args) if ("--daemon".equals(a) || "--silent".equals(a)) silent = true;
        if (!silent) {
            panel = new ControlPanel(
                    () -> !ATTACHED.isEmpty(),
                    () -> injectOnce(selfJar));
            panel.show();
        }

        Updater.checkInBackground();

        // A single scheduler owns automatic injection. The old code started a
        // one-shot injectOnce thread *and* this scan loop at the same time;
        // both could inject the same PID and notify twice.
        Thread autoInjector = new Thread(() -> {
            while (true) {
                if (enabled) {
                    try {
                        scanAndInject(selfJar);
                    } catch (Throwable t) {
                        Log.error("auto-inject scan failed", t);
                    }
                }
                try {
                    Thread.sleep(SCAN_INTERVAL_MS);
                } catch (InterruptedException ignored) {
                    return;
                }
            }
        }, "vanilla-auto-inject");
        autoInjector.setDaemon(true);
        autoInjector.start();
    }

    /** Scan the process table and inject each fresh Minecraft JVM once. */
    private static void scanAndInject(File selfJar) {
        List<VirtualMachineDescriptor> mcs = ProcessFinder.findMinecraft();
        cleanupDeadTargets();

        if (mcs.isEmpty()) {
            emptyScans++;
            if (emptyScans == 20 && !warnedNoMc) {   // ~30s of nothing
                Toast.warn("Vanilla",
                        "No Minecraft JVM found yet. Launch Minecraft and Vanilla will hook it automatically.");
                warnedNoMc = true;
            }
            return;
        }
        emptyScans = 0;
        warnedNoMc = false;

        for (VirtualMachineDescriptor d : mcs) {
            long pid = parsePid(d.id());
            if (pid <= 0 || ATTACHED.contains(pid)) continue;

            long now = System.currentTimeMillis();
            Long retryAt = RETRY_AFTER.get(pid);
            if (retryAt != null && now < retryAt) continue;

            String label = friendlyLabel(d);
            boolean ok = injectIntoInternal(selfJar, d.id(), label, false);
            if (!ok) RETRY_AFTER.put(pid, System.currentTimeMillis() + AUTO_RETRY_MS);
        }
    }

    private static int injectAllOnce(File selfJar) {
        int n = 0;
        for (VirtualMachineDescriptor d : ProcessFinder.findMinecraft()) {
            if (injectIntoInternal(selfJar, d.id(), friendlyLabel(d), true)) n++;
        }
        return n;
    }

    /** User-triggered or tray-triggered inject; picks the first fresh target. */
    public static void injectOnce(File selfJar) {
        InjectState.scanning();
        List<VirtualMachineDescriptor> mcs;
        try { mcs = ProcessFinder.findMinecraft(); }
        catch (Throwable t) { InjectState.failed("scan error: " + t.getMessage()); return; }

        if (mcs.isEmpty()) {
            InjectState.noMc();
            Toast.warn("Vanilla", "No Minecraft detected. Launch Minecraft, then click INJECT.");
            return;
        }

        VirtualMachineDescriptor target = mcs.get(0);
        injectIntoInternal(selfJar, target.id(), friendlyLabel(target), true);
    }

    /** Called by the chooser after He explicitly selects a PID. */
    public static boolean injectInto(File selfJar, String pidStr, String label) {
        return injectIntoInternal(selfJar, pidStr, label, true);
    }

    private static boolean injectIntoInternal(File selfJar, String pidStr, String label, boolean manual) {
        long pid = parsePid(pidStr);
        if (pid <= 0) {
            return failInjection(0, "invalid PID: " + pidStr);
        }
        String niceLabel = label == null ? "Minecraft"
                : (label.length() > 60 ? label.substring(0, 57) + "..." : label);

        if (ATTACHED.contains(pid)) {
            if (manual) InjectState.success(niceLabel, pid);
            return true;
        }
        // Atomic reservation: only one thread/scan/click can own this PID.
        if (!IN_FLIGHT.add(pid)) return false;

        try {
            RETRY_AFTER.remove(pid);
            InjectState.injecting(niceLabel, pid);

            String via;
            String detail;
            if (NativeInjector.isAvailable()) {
                NativeInjector.Result r = NativeInjector.inject(pid);
                if (!r.ok) {
                    return failInjection(pid, "DLL injection failed: " + r.message);
                }
                via = "DLL";
                detail = r.message;
            } else {
                // Development / non-Windows fallback only. Windows installs
                // always ship vanilla-injector.exe + vanilla.dll.
                try {
                    VirtualMachine vm = VirtualMachine.attach(pidStr);
                    try { vm.loadAgent(selfJar.getAbsolutePath(), "injected=attach"); }
                    finally { vm.detach(); }
                } catch (Throwable t) {
                    return failInjection(pid, "attach injection failed: " + shortError(t));
                }
                via = "attach API";
                detail = "agent loaded";
            }

            ATTACHED.add(pid);
            RETRY_AFTER.remove(pid);
            InjectState.success(niceLabel, pid);
            Toast.info("Vanilla - hooked", "pid " + pid + " via " + via);
            Log.info("inject success pid=" + pid + " method=" + via + " :: " + detail);
            return true;
        } finally {
            IN_FLIGHT.remove(pid);
        }
    }

    private static boolean failInjection(long pid, String why) {
        Log.warn("inject failed pid=" + pid + " :: " + why);
        InjectState.failed(why);
        Toast.error("Vanilla - inject failed", why);
        return false;
    }

    private static String shortError(Throwable t) {
        return t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage());
    }

    private static long parsePid(String value) {
        try { return Long.parseLong(value); } catch (Exception e) { return -1L; }
    }

    private static String friendlyLabel(VirtualMachineDescriptor d) {
        String name = d.displayName();
        if (name == null || name.isBlank() || name.startsWith("pid-scan:")) return "Minecraft";
        return name.length() > 60 ? name.substring(0, 57) + "..." : name;
    }

    private static boolean isAlive(long pid) {
        return ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false);
    }

    private static void cleanupDeadTargets() {
        ATTACHED.removeIf(pid -> !isAlive(pid));
        RETRY_AFTER.keySet().removeIf(pid -> !isAlive(pid));
    }

    private static void installTray(File selfJar) {
        if (!SystemTray.isSupported()) {
            Log.warn("system tray unsupported - daemon headless");
            return;
        }
        try {
            SystemTray tray = SystemTray.getSystemTray();
            Image icon = buildIcon();
            PopupMenu menu = new PopupMenu();

            MenuItem status = new MenuItem("Vanilla - idle");
            status.setEnabled(false);
            menu.add(status);
            menu.addSeparator();

            CheckboxMenuItem onOff = new CheckboxMenuItem("Auto-inject", true);
            onOff.addItemListener(e -> enabled = onOff.getState());
            menu.add(onOff);

            MenuItem now = new MenuItem("Inject now");
            now.addActionListener(e -> new Thread(() -> injectOnce(selfJar), "vanilla-tray-inject").start());
            menu.add(now);

            MenuItem showWindow = new MenuItem("Show window");
            showWindow.addActionListener(e -> { if (panel != null) panel.show(); });
            menu.add(showWindow);

            MenuItem openLog = new MenuItem("Open log");
            openLog.addActionListener(e -> {
                try { Desktop.getDesktop().open(new File(Log.path())); } catch (Exception ignored) {}
            });
            menu.add(openLog);

            menu.addSeparator();

            MenuItem checkUpd = new MenuItem("Check for updates");
            checkUpd.addActionListener(e -> Updater.check());
            menu.add(checkUpd);

            MenuItem applyUpd = new MenuItem("Update now");
            applyUpd.addActionListener(e -> {
                if (Updater.pending() == null) {
                    Toast.info("Vanilla", "No pending update. Hit 'Check for updates' first.");
                } else Updater.applyPending();
            });
            menu.add(applyUpd);

            MenuItem keyItem = new MenuItem("Enter key... (coming soon)");
            keyItem.setEnabled(false);
            menu.add(keyItem);

            MenuItem about = new MenuItem("About");
            about.addActionListener(e ->
                    JOptionPane.showMessageDialog(null,
                            "Vanilla Client\nTarget: Minecraft Java 26.x (Deep Freeze)\nIn-game: Right Shift opens menu, End kills.\nLog: " + Log.path(),
                            "Vanilla", JOptionPane.INFORMATION_MESSAGE));
            menu.add(about);

            menu.addSeparator();
            MenuItem quit = new MenuItem("Quit");
            quit.addActionListener(e -> System.exit(0));
            menu.add(quit);

            TrayIcon ti = new TrayIcon(icon, "Vanilla - idle", menu);
            ti.setImageAutoSize(true);
            tray.add(ti);
            Toast.bind(ti);

            new Thread(() -> {
                while (true) {
                    int count = ATTACHED.size();
                    String s = count == 0 ? "idle" : "hooked (" + count + ")";
                    status.setLabel("Vanilla - " + s);
                    ti.setToolTip("Vanilla - " + s);
                    try { Thread.sleep(1500); } catch (InterruptedException ignored) { return; }
                }
            }, "vanilla-tray-status").start();
            Log.info("tray icon installed");
        } catch (AWTException e) {
            Log.error("tray install failed", e);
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
