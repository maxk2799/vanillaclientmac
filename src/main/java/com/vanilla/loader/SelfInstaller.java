package com.vanilla.loader;

import com.vanilla.gui.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Comparator;
import java.util.stream.Stream;

/**
 * Self-installer. When Vanilla.exe launches from a non-install location
 * (download folder, unzip dir, desktop, etc), we offer to copy ourselves
 * into %LOCALAPPDATA%\Vanilla\, register an Add/Remove-Programs uninstall
 * entry, drop a login-startup shortcut, and relaunch from the installed
 * path.
 *
 * Replaces the stock jpackage Inno-Setup wizard with a clean two-button
 * dialog that matches the launcher theme.
 */
public final class SelfInstaller {

    public static final boolean IS_MAC = System.getProperty("os.name", "").toLowerCase().contains("mac");
    public static final boolean IS_WIN = System.getProperty("os.name", "").toLowerCase().contains("win");

    public static final String INSTALL_DIR = IS_WIN
            ? System.getenv("LOCALAPPDATA") + "\\Vanilla"
            : System.getProperty("user.home") + "/Library/Application Support/Vanilla";

    private SelfInstaller() {}

    /** Called from Loader.main before everything else. Returns true if the
     *  caller should exit immediately (we've relaunched from the install
     *  path and this instance is done).
     *
     *  On macOS the DMG installs into /Applications/Vanilla.app natively —
     *  no self-install prompt. Only Windows portable-zip runs trigger the
     *  self-install dialog. */
    public static boolean maybeInstall() {
        if (!IS_WIN) return false;      // mac/linux: jpackage dmg/deb do their own install
        try {
            File self = selfExe();
            if (self == null) return false; // running from gradle/.jar — skip
            File installExe = new File(INSTALL_DIR, "Vanilla.exe");
            if (self.getAbsolutePath().equalsIgnoreCase(installExe.getAbsolutePath())) {
                // The jpackage EXE installer creates the Start Menu shortcut
                // but has no login-startup option. Ensure the user-level
                // Startup shortcut exists when launched from the installed
                // GUI launcher. (Login passes --daemon and skips maybeInstall.)
                File startup = new File(System.getenv("APPDATA")
                        + "\\Microsoft\\Windows\\Start Menu\\Programs\\Startup\\Vanilla.lnk");
                if (!startup.exists()) createStartupShortcut(self);
                return false; // already running from install
            }
            if (installExe.exists()) {
                Runtime.getRuntime().exec(new String[]{ installExe.getAbsolutePath() });
                return true;
            }
            int choice = prompt(self);
            switch (choice) {
                case 0 -> { installAndRelaunch(self); return true; }
                case 1 -> { return false; } // portable — keep running where we are
                default -> System.exit(0);
            }
        } catch (Throwable t) {
            Log.error("self-install", t);
        }
        return false;
    }

    // -------- dialog --------

    private static int prompt(File self) {
        final int[] out = { -1 };
        try {
            SwingUtilities.invokeAndWait(() -> out[0] = buildDialog(self));
        } catch (Exception e) { return -1; }
        return out[0];
    }

    private static int buildDialog(File self) {
        JDialog d = new JDialog((Frame) null, "Vanilla", true);
        d.setSize(460, 300);
        d.setLocationRelativeTo(null);
        d.setResizable(false);
        d.getContentPane().setBackground(Theme.BG);

        JPanel root = new JPanel();
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBackground(Theme.BG);
        root.setBorder(new EmptyBorder(26, 32, 20, 32));

        JLabel brand = new JLabel("VANILLA");
        brand.setForeground(Theme.ACCENT);
        brand.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 22));
        brand.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel sub = new JLabel("install for this user?", SwingConstants.CENTER);
        sub.setForeground(Theme.TEXT_DIM);
        sub.setFont(Theme.BODY);
        sub.setAlignmentX(Component.CENTER_ALIGNMENT);
        sub.setBorder(new EmptyBorder(6, 0, 18, 0));

        JLabel body = new JLabel("<html><div style='color:#c8cad0; text-align:center; width:380px'>"
                + "Vanilla will copy itself into <b>%LOCALAPPDATA%\\Vanilla</b>, add a Start Menu "
                + "entry, launch automatically on login, and register an Add/Remove-Programs "
                + "uninstaller. No admin prompt. You can skip install and run portable instead."
                + "</div></html>", SwingConstants.CENTER);
        body.setFont(Theme.SMALL);
        body.setAlignmentX(Component.CENTER_ALIGNMENT);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        buttons.setOpaque(false);
        buttons.setAlignmentX(Component.CENTER_ALIGNMENT);
        buttons.setBorder(new EmptyBorder(22, 0, 0, 0));

        JButton install = pretty("Install", true);
        JButton portable = pretty("Run portable", false);
        JButton cancel = pretty("Cancel", false);

        final int[] out = { -1 };
        install.addActionListener(e -> { out[0] = 0; d.dispose(); });
        portable.addActionListener(e -> { out[0] = 1; d.dispose(); });
        cancel .addActionListener(e -> { out[0] = -1; d.dispose(); });
        buttons.add(install); buttons.add(portable); buttons.add(cancel);

        root.add(brand);
        root.add(sub);
        root.add(body);
        root.add(buttons);
        d.setContentPane(root);
        d.setVisible(true);
        return out[0];
    }

    private static JButton pretty(String text, boolean primary) {
        JButton b = new JButton(text) {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color bg = primary
                        ? (getModel().isPressed() ? Theme.ACCENT_DIM
                            : getModel().isRollover() ? Theme.ACCENT.brighter() : Theme.ACCENT)
                        : (getModel().isRollover() ? Theme.BG_SELECTED : Theme.BG_PANEL);
                g.setColor(bg);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g.setColor(primary ? Theme.BG : Theme.TEXT);
                g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
                FontMetrics fm = g.getFontMetrics();
                int x = (getWidth() - fm.stringWidth(getText())) / 2;
                int y = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
                g.drawString(getText(), x, y);
                g.dispose();
            }
        };
        b.setBorderPainted(false);
        b.setContentAreaFilled(false);
        b.setFocusPainted(false);
        b.setOpaque(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setPreferredSize(new Dimension(primary ? 110 : 110, 34));
        return b;
    }

    // -------- install --------

    private static void installAndRelaunch(File self) throws IOException {
        // We're actually running from app-image: self = <unzipped>\Vanilla\Vanilla.exe
        // Copy the WHOLE folder (contains Vanilla.exe, runtime/, app/) to INSTALL_DIR.
        File srcRoot = self.getParentFile();
        Path dest = Path.of(INSTALL_DIR);
        if (Files.exists(dest)) deleteTree(dest);
        Files.createDirectories(dest);
        copyTree(srcRoot.toPath(), dest);

        File installedExe = new File(INSTALL_DIR, "Vanilla.exe");

        createStartMenuShortcut(installedExe);
        createStartupShortcut(installedExe);
        registerUninstallEntry(installedExe);

        // relaunch from install dir, exit self
        new ProcessBuilder(installedExe.getAbsolutePath()).start();
    }

    private static File selfExe() {
        try {
            File jar = new File(SelfInstaller.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            // when packaged by jpackage, we're inside <install>/app/*.jar and the exe
            // is in the parent of 'app'.
            File app = jar.getParentFile();
            if (app == null) return null;
            File root = app.getParentFile();
            if (root == null) return null;
            File exe = new File(root, "Vanilla.exe");
            return exe.exists() ? exe : null;
        } catch (URISyntaxException e) { return null; }
    }

    private static void copyTree(Path src, Path dst) throws IOException {
        try (Stream<Path> walk = Files.walk(src)) {
            walk.forEach(p -> {
                try {
                    Path target = dst.resolve(src.relativize(p));
                    if (Files.isDirectory(p)) Files.createDirectories(target);
                    else Files.copy(p, target, StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException ignored) {}
            });
        }
    }

    private static void deleteTree(Path p) throws IOException {
        try (Stream<Path> walk = Files.walk(p)) {
            walk.sorted(Comparator.reverseOrder()).forEach(f -> { try { Files.delete(f); } catch (Exception ignored) {} });
        }
    }

    private static void createStartMenuShortcut(File exe) {
        String startMenu = System.getenv("APPDATA") + "\\Microsoft\\Windows\\Start Menu\\Programs\\Vanilla";
        new File(startMenu).mkdirs();
        runPs("$w = New-Object -ComObject WScript.Shell; "
            + "$s = $w.CreateShortcut('" + startMenu + "\\Vanilla.lnk'); "
            + "$s.TargetPath = '" + exe.getAbsolutePath() + "'; "
            + "$s.WorkingDirectory = '" + exe.getParent() + "'; "
            + "$s.IconLocation = '" + exe.getAbsolutePath() + "'; "
            + "$s.Save()");
    }

    private static void createStartupShortcut(File exe) {
        String startup = System.getenv("APPDATA") + "\\Microsoft\\Windows\\Start Menu\\Programs\\Startup";
        new File(startup).mkdirs();
        runPs("$w = New-Object -ComObject WScript.Shell; "
            + "$s = $w.CreateShortcut('" + startup + "\\Vanilla.lnk'); "
            + "$s.TargetPath = '" + exe.getAbsolutePath() + "'; "
            + "$s.Arguments = '--daemon'; "
            + "$s.WorkingDirectory = '" + exe.getParent() + "'; "
            + "$s.Save()");
    }

    private static void registerUninstallEntry(File exe) {
        // HKCU uninstall entry so Vanilla appears under Settings > Apps.
        String key = "HKCU:\\Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\Vanilla";
        String[] cmds = {
            "New-Item -Path '" + key + "' -Force | Out-Null",
            "Set-ItemProperty -Path '" + key + "' -Name DisplayName       -Value 'Vanilla'",
            "Set-ItemProperty -Path '" + key + "' -Name DisplayVersion    -Value '" + Updater.VERSION + "'",
            "Set-ItemProperty -Path '" + key + "' -Name Publisher         -Value 'Vanilla'",
            "Set-ItemProperty -Path '" + key + "' -Name InstallLocation   -Value '" + INSTALL_DIR + "'",
            "Set-ItemProperty -Path '" + key + "' -Name UninstallString   -Value ('\"' + '" + exe.getAbsolutePath() + "' + '\" --uninstall')",
            "Set-ItemProperty -Path '" + key + "' -Name DisplayIcon       -Value '" + exe.getAbsolutePath() + "'",
            "Set-ItemProperty -Path '" + key + "' -Name NoModify -Value 1 -Type DWord",
            "Set-ItemProperty -Path '" + key + "' -Name NoRepair -Value 1 -Type DWord"
        };
        runPs(String.join("; ", cmds));
    }

    private static void runPs(String script) {
        try {
            new ProcessBuilder("powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-Command", script)
                    .redirectErrorStream(true).start();
        } catch (IOException ignored) {}
    }

    // -------- mac --------

    private static void macUninstallAndExit() {
        try {
            String plist = System.getProperty("user.home") + "/Library/LaunchAgents/com.vanilla.daemon.plist";
            // stop + unload the login item
            new ProcessBuilder("launchctl", "unload", plist).redirectErrorStream(true).start().waitFor();
            new File(plist).delete();
            // trash the install dir + app bundle (best-effort)
            deleteTreeQuiet(new File(INSTALL_DIR).toPath());
            deleteTreeQuiet(new File("/Applications/Vanilla.app").toPath());
        } catch (Exception ignored) {}
        System.exit(0);
    }

    private static void deleteTreeQuiet(Path p) {
        try {
            if (!Files.exists(p)) return;
            try (Stream<Path> walk = Files.walk(p)) {
                walk.sorted(Comparator.reverseOrder()).forEach(f -> { try { Files.delete(f); } catch (Exception ignored) {} });
            }
        } catch (Exception ignored) {}
    }

    /** Called from Loader on mac to set up login-startup via launchd. */
    public static void macInstallLaunchAgent() {
        if (!IS_MAC) return;
        try {
            File self = selfExeMac();
            if (self == null) return;
            String dir = System.getProperty("user.home") + "/Library/LaunchAgents";
            new File(dir).mkdirs();
            File plist = new File(dir, "com.vanilla.daemon.plist");
            Files.writeString(plist.toPath(), """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
                <plist version="1.0">
                <dict>
                    <key>Label</key><string>com.vanilla.daemon</string>
                    <key>ProgramArguments</key>
                    <array>
                        <string>%s</string>
                        <string>--daemon</string>
                    </array>
                    <key>RunAtLoad</key><true/>
                    <key>KeepAlive</key><false/>
                </dict>
                </plist>
                """.formatted(self.getAbsolutePath()));
            new ProcessBuilder("launchctl", "unload", plist.getAbsolutePath()).start().waitFor();
            new ProcessBuilder("launchctl", "load",   plist.getAbsolutePath()).start().waitFor();
        } catch (Exception e) {
            Log.error("macInstallLaunchAgent", e);
        }
    }

    private static File selfExeMac() {
        try {
            File jar = new File(SelfInstaller.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            // jpackage mac layout: /Applications/Vanilla.app/Contents/app/vanilla-all-*.jar
            // and the launcher is /Applications/Vanilla.app/Contents/MacOS/Vanilla
            File contents = jar.getParentFile().getParentFile();
            if (contents == null) return null;
            File exe = new File(contents, "MacOS/Vanilla");
            return exe.exists() ? exe : null;
        } catch (URISyntaxException e) { return null; }
    }

    /** --uninstall flag path. On windows runs the registry-cleanup flow;
     *  on mac tears down the LaunchAgent + trashes the app bundle. */
    public static void uninstallAndExit() {
        if (IS_MAC) { macUninstallAndExit(); return; }
        try {
            long self = ProcessHandle.current().pid();
            // kill every OTHER Vanilla.exe (the launcher window + background
            // tray process we spawned from) — leave this uninstall process
            // alive so it can finish.
            runPs("Get-CimInstance Win32_Process -Filter \"Name='Vanilla.exe'\" | " +
                  "Where-Object { $_.ProcessId -ne " + self + " } | " +
                  "ForEach-Object { try { Stop-Process -Id $_.ProcessId -Force } catch {} }");
            // and any java.exe/javaw.exe currently running our jar
            runPs("Get-CimInstance Win32_Process -Filter \"Name='javaw.exe' or Name='java.exe'\" | " +
                  "Where-Object { $_.CommandLine -match 'vanilla' } | " +
                  "ForEach-Object { try { Stop-Process -Id $_.ProcessId -Force } catch {} }");
            Thread.sleep(400);

            // shortcuts
            new File(System.getenv("APPDATA") + "\\Microsoft\\Windows\\Start Menu\\Programs\\Startup\\Vanilla.lnk").delete();
            File sm = new File(System.getenv("APPDATA") + "\\Microsoft\\Windows\\Start Menu\\Programs\\Vanilla");
            if (sm.exists()) { File[] cs = sm.listFiles(); if (cs != null) for (File c : cs) c.delete(); sm.delete(); }
            new File(System.getProperty("user.home") + "\\Desktop\\Vanilla.lnk").delete();

            // registry
            runPs("Remove-Item 'HKCU:\\Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\Vanilla' -Recurse -Force -ErrorAction SilentlyContinue");

            // schedule a .bat to delete the install dir AFTER we exit
            // (can't self-delete a running exe)
            File bat = File.createTempFile("vanilla-remove-", ".bat");
            java.nio.file.Files.writeString(bat.toPath(),
                "@echo off\r\n" +
                ":wait\r\n" +
                "timeout /t 1 /nobreak >nul\r\n" +
                "rmdir /s /q \"" + INSTALL_DIR + "\" 2>nul\r\n" +
                "if exist \"" + INSTALL_DIR + "\" goto wait\r\n" +
                "(goto) 2>nul & del \"%~f0\"\r\n");
            new ProcessBuilder("cmd.exe", "/c", "start", "", "/b", bat.getAbsolutePath())
                    .inheritIO().start();
        } catch (Exception ignored) {}
        System.exit(0);
    }
}
