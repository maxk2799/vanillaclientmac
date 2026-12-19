package com.vanilla.hook;

import com.vanilla.Vanilla;
import com.vanilla.event.impl.PacketEvent;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * Entry point for the two packet directions.
 *
 * Our ASM transformer inserts a call to onReceive/onSend at the top of
 * ClientConnection.channelRead0 / send respectively. Returning true from
 * these cancels the packet (the transformer emits a RETURN past the rest
 * of the method body).
 *
 * installChannelInterceptor() is a belt-and-braces fallback — if the ASM
 * transform didn't take (e.g. ClientConnection was loaded before our
 * transformer registered), we still get a Netty handler shoved onto the
 * live pipeline via reflection + a dynamic proxy. Netty is loaded by MC;
 * we never reference it at compile time, so this jar builds without a
 * Netty dependency.
 */
public final class PacketHook {

    public static final String HANDLER_NAME = "vanilla-intercept";

    private static volatile Object channel;         // io.netty.channel.Channel
    private static volatile Object pipeline;        // io.netty.channel.ChannelPipeline
    private static volatile Object interceptHandler; // dynamic proxy of ChannelDuplexHandler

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
        try {
            Object netHandler = MinecraftAccess.networkHandler();
            if (netHandler == null) return;
            Object connection = findConnection(netHandler);
            if (connection == null) return;

            Object ch = findChannel(connection);
            if (ch == null) return;

            channel = ch;

            Class<?> channelCls  = Class.forName("io.netty.channel.Channel", true, ch.getClass().getClassLoader());
            Class<?> pipelineCls = Class.forName("io.netty.channel.ChannelPipeline", true, ch.getClass().getClassLoader());
            Class<?> dupCls      = Class.forName("io.netty.channel.ChannelDuplexHandler", true, ch.getClass().getClassLoader());
            Class<?> handlerCls  = Class.forName("io.netty.channel.ChannelHandler", true, ch.getClass().getClassLoader());

            Object pipe = channelCls.getMethod("pipeline").invoke(ch);
            pipeline = pipe;

            Object existing = pipelineCls.getMethod("get", String.class).invoke(pipe, HANDLER_NAME);
            if (existing != null) return;

            // Build a dynamic subclass of ChannelDuplexHandler. Can't use
            // java.lang.reflect.Proxy on a concrete class, so we subclass it
            // with ASM at runtime.
            interceptHandler = buildHandler(dupCls);

            pipelineCls.getMethod("addBefore", String.class, String.class, handlerCls)
                    .invoke(pipe, "packet_handler", HANDLER_NAME, interceptHandler);
            System.out.println("[vanilla] netty pipeline hooked");
        } catch (Throwable t) {
            System.err.println("[vanilla] netty hook failed: " + t);
        }
    }

    public static void uninstall() {
        try {
            if (pipeline != null && interceptHandler != null) {
                Class<?> pipelineCls = pipeline.getClass().getInterfaces().length > 0
                        ? Class.forName("io.netty.channel.ChannelPipeline", true, pipeline.getClass().getClassLoader())
                        : pipeline.getClass();
                try {
                    Object existing = pipelineCls.getMethod("get", String.class).invoke(pipeline, HANDLER_NAME);
                    if (existing != null) pipelineCls.getMethod("remove", String.class).invoke(pipeline, HANDLER_NAME);
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
        channel = null;
        pipeline = null;
        interceptHandler = null;
    }

    public static Object channel() { return channel; }

    /** Bypass our own send hook so a module can send packets that would
     *  otherwise be cancelled by itself (e.g. Velocity's cancelled knockback
     *  packets). */
    public static void sendRaw(Object packet) {
        if (channel == null) return;
        try {
            Class<?> channelCls = Class.forName("io.netty.channel.Channel", true, channel.getClass().getClassLoader());
            channelCls.getMethod("writeAndFlush", Object.class).invoke(channel, packet);
        } catch (Throwable ignored) {}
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

    private static Object findChannel(Object connection) throws Exception {
        for (Field f : connection.getClass().getDeclaredFields()) {
            if (f.getType().getName().equals("io.netty.channel.Channel")
                    || f.getType().getSimpleName().equals("Channel")) {
                f.setAccessible(true);
                return f.get(connection);
            }
        }
        return null;
    }

    /**
     * Build a runtime subclass of ChannelDuplexHandler via ASM:
     *   class VanillaInterceptor extends ChannelDuplexHandler {
     *       public void channelRead(ChannelHandlerContext, Object) {
     *           if (!PacketHook.onReceive(msg)) super.channelRead(ctx, msg);
     *       }
     *       public void write(ChannelHandlerContext, Object, ChannelPromise) {
     *           if (!PacketHook.onSend(msg)) super.write(ctx, msg, promise);
     *           else promise.setSuccess();
     *       }
     *   }
     */
    private static Object buildHandler(Class<?> parentCls) throws Exception {
        ClassLoader nettyCl = parentCls.getClassLoader();

        String name       = "com/vanilla/hook/_VanillaIntercept";
        String parentName = parentCls.getName().replace('.', '/');

        org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(
                org.objectweb.asm.ClassWriter.COMPUTE_FRAMES | org.objectweb.asm.ClassWriter.COMPUTE_MAXS);
        cw.visit(52, org.objectweb.asm.Opcodes.ACC_PUBLIC,
                name, null, parentName, null);

        // default ctor
        org.objectweb.asm.MethodVisitor mv = cw.visitMethod(
                org.objectweb.asm.Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        mv.visitCode();
        mv.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 0);
        mv.visitMethodInsn(org.objectweb.asm.Opcodes.INVOKESPECIAL, parentName, "<init>", "()V", false);
        mv.visitInsn(org.objectweb.asm.Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();

        // channelRead(ChannelHandlerContext ctx, Object msg)
        mv = cw.visitMethod(org.objectweb.asm.Opcodes.ACC_PUBLIC, "channelRead",
                "(Lio/netty/channel/ChannelHandlerContext;Ljava/lang/Object;)V",
                null, new String[]{"java/lang/Exception"});
        mv.visitCode();
        mv.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 2);
        mv.visitMethodInsn(org.objectweb.asm.Opcodes.INVOKESTATIC,
                "com/vanilla/hook/PacketHook", "onReceive", "(Ljava/lang/Object;)Z", false);
        org.objectweb.asm.Label cancel = new org.objectweb.asm.Label();
        mv.visitJumpInsn(org.objectweb.asm.Opcodes.IFNE, cancel);
        mv.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 0);
        mv.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 1);
        mv.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 2);
        mv.visitMethodInsn(org.objectweb.asm.Opcodes.INVOKESPECIAL, parentName,
                "channelRead", "(Lio/netty/channel/ChannelHandlerContext;Ljava/lang/Object;)V", false);
        mv.visitLabel(cancel);
        mv.visitInsn(org.objectweb.asm.Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();

        // write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise)
        mv = cw.visitMethod(org.objectweb.asm.Opcodes.ACC_PUBLIC, "write",
                "(Lio/netty/channel/ChannelHandlerContext;Ljava/lang/Object;Lio/netty/channel/ChannelPromise;)V",
                null, new String[]{"java/lang/Exception"});
        mv.visitCode();
        mv.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 2);
        mv.visitMethodInsn(org.objectweb.asm.Opcodes.INVOKESTATIC,
                "com/vanilla/hook/PacketHook", "onSend", "(Ljava/lang/Object;)Z", false);
        org.objectweb.asm.Label sendCancel = new org.objectweb.asm.Label();
        org.objectweb.asm.Label done = new org.objectweb.asm.Label();
        mv.visitJumpInsn(org.objectweb.asm.Opcodes.IFNE, sendCancel);
        mv.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 0);
        mv.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 1);
        mv.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 2);
        mv.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 3);
        mv.visitMethodInsn(org.objectweb.asm.Opcodes.INVOKESPECIAL, parentName,
                "write", "(Lio/netty/channel/ChannelHandlerContext;Ljava/lang/Object;Lio/netty/channel/ChannelPromise;)V", false);
        mv.visitJumpInsn(org.objectweb.asm.Opcodes.GOTO, done);
        mv.visitLabel(sendCancel);
        mv.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 3);
        mv.visitMethodInsn(org.objectweb.asm.Opcodes.INVOKEINTERFACE,
                "io/netty/channel/ChannelPromise", "setSuccess",
                "()Lio/netty/channel/ChannelPromise;", true);
        mv.visitInsn(org.objectweb.asm.Opcodes.POP);
        mv.visitLabel(done);
        mv.visitInsn(org.objectweb.asm.Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();

        cw.visitEnd();
        byte[] bytes = cw.toByteArray();

        // Define on netty's loader so it can see ChannelDuplexHandler at link time.
        Method defineClass = ClassLoader.class.getDeclaredMethod("defineClass",
                String.class, byte[].class, int.class, int.class);
        defineClass.setAccessible(true);
        Class<?> cls = (Class<?>) defineClass.invoke(nettyCl,
                "com.vanilla.hook._VanillaIntercept", bytes, 0, bytes.length);
        return cls.getConstructor().newInstance();
    }
}
