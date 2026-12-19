package com.vanilla.hook;

import com.vanilla.Vanilla;
import com.vanilla.event.impl.PacketEvent;
import io.netty.channel.*;

import java.lang.reflect.Field;

/**
 * Entry point for the two packet directions. Our ASM transformer inserts a
 * call to onReceive/onSend at the top of ClientConnection.channelRead0 / send
 * respectively. Returning true from these cancels the packet (we just skip
 * the rest of the method in bytecode).
 *
 * installChannelInterceptor() is a belt-and-braces fallback — if the ASM
 * transform somehow didn't take (e.g. a mod-loader loaded ClientConnection
 * before our transformer registered), we still get a netty handler injected
 * via reflection into the live pipeline.
 */
public final class PacketHook {

    public static final String HANDLER_NAME = "vanilla-intercept";
    private static volatile Channel channel;

    public static boolean onReceive(Object packet) {
        PacketEvent e = new PacketEvent(PacketEvent.Direction.INCOMING, packet);
        Vanilla.EVENTS.post(e);
        return e.isCancelled();
    }

    public static boolean onSend(Object packet) {
        PacketEvent e = new PacketEvent(PacketEvent.Direction.OUTGOING, packet);
        Vanilla.EVENTS.post(e);
        return e.isCancelled();
    }

    public static void installChannelInterceptor() {
        // Fallback path — we fish the Channel out of the running
        // ClientConnection and shove our handler on. Works whether the ASM
        // patch landed or not.
        try {
            Object netHandler = MinecraftAccess.networkHandler();
            if (netHandler == null) return;
            Object connection = findConnection(netHandler);
            if (connection == null) return;

            Channel ch = findChannel(connection);
            if (ch == null) return;

            channel = ch;
            ChannelPipeline pipe = ch.pipeline();
            if (pipe.get(HANDLER_NAME) != null) return;
            pipe.addBefore("packet_handler", HANDLER_NAME, new InterceptHandler());
            System.out.println("[vanilla] netty pipeline hooked");
        } catch (Throwable t) {
            System.err.println("[vanilla] netty hook failed: " + t);
        }
    }

    public static void uninstall() {
        try {
            if (channel != null && channel.pipeline().get(HANDLER_NAME) != null) {
                channel.pipeline().remove(HANDLER_NAME);
            }
        } catch (Throwable ignored) {}
        channel = null;
    }

    public static Channel channel() { return channel; }

    public static void sendRaw(Object packet) {
        // Bypass our own send hook so a module can send packets that would
        // otherwise be cancelled by itself (e.g. Velocity's cancelled
        // knockback packets).
        if (channel != null) channel.writeAndFlush(packet);
    }

    // -- helpers --

    private static Object findConnection(Object netHandler) throws Exception {
        for (Field f : netHandler.getClass().getDeclaredFields()) {
            String tn = f.getType().getSimpleName();
            if (tn.contains("ClientConnection") || tn.contains("Connection")) {
                f.setAccessible(true);
                return f.get(netHandler);
            }
        }
        return null;
    }

    private static Channel findChannel(Object connection) throws Exception {
        for (Field f : connection.getClass().getDeclaredFields()) {
            if (Channel.class.isAssignableFrom(f.getType())) {
                f.setAccessible(true);
                return (Channel) f.get(connection);
            }
        }
        return null;
    }

    private static final class InterceptHandler extends ChannelDuplexHandler {
        @Override public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
            if (!onReceive(msg)) super.channelRead(ctx, msg);
        }
        @Override public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
            if (!onSend(msg)) super.write(ctx, msg, promise);
            else promise.setSuccess();
        }
    }
}
