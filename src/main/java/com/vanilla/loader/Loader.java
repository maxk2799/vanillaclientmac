package com.vanilla.loader;

import com.sun.tools.attach.VirtualMachine;
import com.sun.tools.attach.VirtualMachineDescriptor;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.net.URISyntaxException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Daemon entry. Lives in the tray, scans for Minecraft JVMs every 1.5s,
 * attaches our agent to any it finds. Also surfaces visible toasts for every
 * meaningful event (started, hooked, attach failed, no MC found after N
 * scans) so when something goes wrong you know what and can look at the log.
 *
 * Log lives at %APPDATA%\Vanilla\vanilla.log.
 */
public final class Loader {

    private static final Set<String> ATTACHED = new HashSet<>();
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

        // single-instance lock — a second launch raises the existing window
        if (!SingleInstance.claim(() -> { if (panel != null) panel.show(); })) {
            Log.info("another Vanilla is already running — handing off and exiting");
            return;
        }

        boolean once = args.length > 0 && args[0].equals("--once");
        File selfJar = currentJar();
        Log.info("daemon starting — jar=" + selfJar.getAbsolutePath());

        if (once) {
            int n = attachNow(selfJar);
            Log.info("one-shot attach — hooked " + n + " JVMs");
            return;
        }

        installTray(selfJar);

        // Launch the control panel window unless user asked for silent-daemon mode
        boolean silent = false;
        for (String a : args) if ("--daemon".equals(a) || "--silent".equals(a)) silent = true;
        if (!silent) {
            panel = new ControlPanel(
                    () -> !ATTACHED.isEmpty(),
                    () -> injectOnce(selfJar));
            panel.show();
        }

        Updater.checkInBackground();

        // one-shot attempt on startup — if MC is already open, you don't have
        // to click INJECT manually. If not, state becomes NO_MC_FOUND which
        // the launcher surfaces as a prompt to start Minecraft.
        new Thread(() -> injectOnce(selfJar), "vanilla-startup-inject").start();

        //noinspection InfiniteLoopStatement
        while (true) {
            if (enabled) scanAndAttach(selfJar);
            try { Thread.sleep(1500L); } catch (InterruptedException ignored) {}
        }
    }

    private static void scanAndAttach(File selfJar) {
        // Log every visible JVM once per scan cycle so we can tell the
        // difference between "attach API doesn't see the JVM at all" and
        // "attach API sees it but it doesn't match our needles".
        List<VirtualMachineDescriptor> visible = VirtualMachine.list();
        if (emptyScans % 8 == 0) { // every ~12s
            StringBuilder sb = new StringBuilder("visible JVMs via attach-api (" + visible.size() + "): ");
            for (VirtualMachineDescriptor d : visible) {
                sb.append("\n  pid=").append(d.id()).append(" name=").append(d.displayName());
            }
            Log.info(sb.toString());

            // Also list every process whose name suggests Java/Minecraft —
            // these are what our strategy-B scanner probes.
            StringBuilder sb2 = new StringBuilder("process-table candidates: ");
            long self = ProcessHandle.current().pid();
            ProcessHandle.allProcesses().forEach(ph -> {
                if (ph.pid() == self) return;
                String exe = ph.info().command().orElse("");
                String cmd = ph.info().commandLine().orElse("");
                String hay = (exe + " " + cmd).toLowerCase();
                for (String n : new String[]{"java","jre","jdk","zulu","temurin","minecraft","modrinth","prism","tlauncher","lunar","fabric"}) {
                    if (hay.contains(n)) {
                        sb2.append("\n  pid=").append(ph.pid()).append(" exe=").append(exe);
                        if (!cmd.isEmpty() && !cmd.equals(exe)) {
                            sb2.append("\n    cmd=").append(cmd.length() > 160 ? cmd.substring(0, 160) + "…" : cmd);
                        }
                        break;
                    }
                }
            });
            Log.info(sb2.toString());
        }

        List<VirtualMachineDescriptor> mcs = ProcessFinder.findMinecraft();
        if (mcs.isEmpty()) {
            emptyScans++;
            if (emptyScans == 20 && !warnedNoMc) {   // ~30s of nothing
                Toast.warn("Vanilla",
                        "30s of scanning: " + visible.size() + " JVMs visible, none matched Minecraft. " +
                        "Open log for full list.");
                warnedNoMc = true;
            }
        } else {
            emptyScans = 0;
        }

        for (VirtualMachineDescriptor d : mcs) {
            if (ATTACHED.contains(d.id())) continue;
            Log.info("found candidate pid=" + d.id() + " name=" + d.displayName());
            try {
                // attach by PID string — works for both hsperfdata-discovered
                // descriptors AND the PidDescriptor shim we emit from the
                // process-table scan path
                VirtualMachine vm = VirtualMachine.attach(d.id());
                try {
                    vm.loadAgent(selfJar.getAbsolutePath(), "injected=true");
                    ATTACHED.add(d.id());
                    Log.info("attached pid=" + d.id());
                    Toast.info("Vanilla", "Hooked into Minecraft (pid " + d.id() + "). Press Right Shift in-game for the menu.");
                } finally { vm.detach(); }
            } catch (Throwable t) {
                Log.error("attach failed pid=" + d.id(), t);
                Toast.error("Vanilla — attach failed",
                        "Couldn't attach to Minecraft pid " + d.id() + ". " + t.getClass().getSimpleName() + ": " +
                        (t.getMessage() == null ? "" : t.getMessage()) +
                        "  — see " + Log.path());
            }
        }

        // Drop entries for JVMs that have actually exited. We check via
        // ProcessHandle.of(pid), which works regardless of whether the target
        // JVM writes hsperfdata — unlike VirtualMachine.list() which was the
        // bug: it returned empty on no-perfdata JVMs and caused a re-inject
        // spam loop.
        ATTACHED.removeIf(id -> {
            try { return ProcessHandle.of(Long.parseLong(id)).isEmpty(); }
            catch (NumberFormatException e) { return true; }
        });
    }

    private static int attachNow(File selfJar) throws Exception {
        int n = 0;
        for (VirtualMachineDescriptor d : ProcessFinder.findMinecraft()) {
            VirtualMachine vm = VirtualMachine.attach(d.id());
            try { vm.loadAgent(selfJar.getAbsolutePath(), "injected=true"); n++; }
            finally { vm.detach(); }
        }
        return n;
    }

    /** User-triggered (or startup) inject. Updates InjectState so the launcher
     *  UI can show success / specific failure. Prefers native DLL injection
     *  (when vanilla-injector.exe + vanilla.dll ship alongside us) and falls
     *  back to the JDK attach API otherwise. */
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

        injectInto(selfJar, mcs.get(0).id(),
                   mcs.get(0).displayName() == null ? "Minecraft" : mcs.get(0).displayName());
    }

    /** Inject into a specific PID (chosen by the MinecraftChooser dialog). */
    public static boolean injectInto(File selfJar, String pidStr, String label) {
        long pid;
        try { pid = Long.parseLong(pidStr); } catch (NumberFormatException e) { pid = 0; }
        String niceLabel = label == null ? "Minecraft" : (label.length() > 50 ? label.substring(0, 50) + "..." : label);

        if (ATTACHED.contains(pidStr)) { InjectState.success(niceLabel, pid); return true; }
        InjectState.injecting(niceLabel, pid);

        // Prefer native DLL injection — Vape-style, bypasses the Attach API.
        if (NativeInjector.isAvailable()) {
            NativeInjector.Result r = NativeInjector.inject(pid);
            if (r.ok) {
                ATTACHED.add(pidStr);
                InjectState.success(niceLabel, pid);
                Toast.info("Vanilla", "Injected (DLL) into pid " + pid);
                Log.info("dll inject success pid=" + pid + " :: " + r.message);
                return true;
            }
            Log.warn("dll inject failed pid=" + pid + " :: " + r.message + " — falling back to attach api");
        }

        // Fallback: JDK Attach API.
        try {
            VirtualMachine vm = VirtualMachine.attach(pidStr);
            try { vm.loadAgent(selfJar.getAbsolutePath(), "injected=attach"); }
            finally { vm.detach(); }
            ATTACHED.add(pidStr);
            InjectState.success(niceLabel, pid);
            Toast.info("Vanilla", "Injected (attach) into pid " + pid);
            Log.info("attach inject success pid=" + pid);
            return true;
        } catch (Throwable t) {
            String why = t.getClass().getSimpleName()
                    + (t.getMessage() == null ? "" : ": " + t.getMessage());
            InjectState.failed(why);
            Toast.error("Vanilla — inject failed", why);
            Log.error("attach inject failed pid=" + pid, t);
            return false;
        }
    }

    private static void installTray(File selfJar) {
        if (!SystemTray.isSupported()) {
            Log.warn("system tray unsupported — daemon headless");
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

            TrayIcon ti = new TrayIcon(icon, "Vanilla — idle", menu);
            ti.setImageAutoSize(true);
            tray.add(ti);
            Toast.bind(ti);

            new Thread(() -> {
                while (true) {
                    String s = ATTACHED.isEmpty() ? "idle" : "hooked (" + ATTACHED.size() + ")";
                    status.setLabel("Vanilla — " + s);
                    ti.setToolTip("Vanilla — " + s);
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
