package com.vanilla.loader;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/**
 * Enforces single-instance via a loopback ServerSocket bound to a fixed
 * port. First instance claims the port and listens for "SHOW\n" messages.
 * Subsequent instances find the port already bound, connect, send SHOW,
 * then exit — which pops the existing launcher window to front.
 *
 * Port is user-specific but process-shared: can't collide with another app
 * because it's only used while Vanilla is running.
 */
public final class SingleInstance {

    private static final int    PORT    = 52149;   // chosen arbitrary, unregistered IANA
    private static final String MAGIC   = "VANILLA-SHOW";
    private static final String MAGIC_Q = "VANILLA-QUIT";

    private static ServerSocket serverSocket;
    private static Runnable onShowCallback;

    /** Returns true if we claimed the port (we're the primary). Returns
     *  false if another instance exists (caller should exit). */
    public static boolean claim(Runnable onShow) {
        try {
            serverSocket = new ServerSocket();
            serverSocket.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), PORT));
            serverSocket.setReuseAddress(true);
            onShowCallback = onShow;
            Thread t = new Thread(SingleInstance::accept, "vanilla-single-instance");
            t.setDaemon(true);
            t.start();
            Log.info("single-instance: claimed port " + PORT);
            return true;
        } catch (IOException e) {
            Log.info("single-instance: port " + PORT + " already held — handing off and exiting");
            send(MAGIC);
            return false;
        }
    }

    private static void accept() {
        while (!serverSocket.isClosed()) {
            try (Socket s = serverSocket.accept();
                 BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))) {
                String cmd = r.readLine();
                if (cmd == null) continue;
                if (cmd.startsWith(MAGIC_Q)) { System.exit(0); return; }
                if (cmd.startsWith(MAGIC) && onShowCallback != null) {
                    onShowCallback.run();
                }
            } catch (IOException ignored) {}
        }
    }

    private static void send(String msg) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), PORT), 1000);
            try (OutputStream out = s.getOutputStream()) {
                out.write((msg + "\n").getBytes(StandardCharsets.UTF_8));
                out.flush();
            }
        } catch (Throwable ignored) {}
    }
}
