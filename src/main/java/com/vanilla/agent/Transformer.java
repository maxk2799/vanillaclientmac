package com.vanilla.agent;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.HashMap;
import java.util.Map;

/**
 * ASM-based class transformer. We identify Minecraft classes by their shape,
 * not by their obfuscated name, so this survives across remappings.
 *
 * Current hooks:
 *   - MinecraftClient.tick()   → dispatch update event
 *   - KeyboardInput.tick()     → movement event
 *   - ClientPlayerEntity.tick()→ player pre/post tick
 *   - GameRenderer.render()    → render event
 *
 * Classes we don't recognise pass through untouched. Original bytes for
 * transformed classes are cached so the kill module can revert them via
 * Instrumentation.retransformClasses.
 */
public final class Transformer implements ClassFileTransformer {

    public static final Map<String, byte[]> ORIGINALS = new HashMap<>();

    // Per-hook patch counters — surfaced in the boot summary so you can tell
    // whether each hook actually landed on any MC class.
    public static int TICK_HITS, NETTY_READ_HITS, NETTY_SEND_HITS, RENDER_HITS, KEY_HITS;

    @Override
    public byte[] transform(ClassLoader loader,
                            String className,
                            Class<?> classBeingRedefined,
                            ProtectionDomain protectionDomain,
                            byte[] classfileBuffer) {

        if (className == null || classfileBuffer == null) return null;
        // We only ever want to touch Minecraft / mod-loader classes. Anything
        // from java.*, jdk.*, our own package, Netty, LWJGL etc. passes.
        if (className.startsWith("java/") || className.startsWith("jdk/")
                || className.startsWith("sun/") || className.startsWith("com/vanilla/")
                || className.startsWith("io/netty/") || className.startsWith("org/lwjgl/")
                || className.startsWith("com/mojang/")) return null;

        try {
            ClassReader cr = new ClassReader(classfileBuffer);
            ClassNode cn = new ClassNode();
            cr.accept(cn, 0);

            boolean modified = false;

            if (looksLikeMinecraftClient(cn)) {
                modified |= patchTick(cn, "com/vanilla/Vanilla", "onClientTick");
            }
            if (looksLikeClientConnection(cn)) {
                modified |= patchChannelRead(cn);
                modified |= patchSendPacket(cn);
            }
            if (looksLikeGameRenderer(cn)) {
                modified |= patchRender(cn);
            }
            if (looksLikeKeyboard(cn)) {
                modified |= patchKeyCallback(cn);
            }

            if (!modified) return null;

            ORIGINALS.putIfAbsent(className, classfileBuffer);

            ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
            cn.accept(cw);
            System.out.println("[vanilla] transformed " + className);
            return cw.toByteArray();
        } catch (Throwable t) {
            System.err.println("[vanilla] transform failed for " + className + ": " + t);
            return null;
        }
    }

    // ------- shape heuristics -------

    private static boolean looksLikeMinecraftClient(ClassNode cn) {
        // Mojmap (modern Fabric/Forge runtime): net/minecraft/client/Minecraft
        // Yarn (legacy obf):                      net/minecraft/client/MinecraftClient
        if (cn.name.equals("net/minecraft/client/Minecraft")
         || cn.name.equals("net/minecraft/client/MinecraftClient")) return true;

        // Fallback shape — any class with ANY tick method AND a Level/World/Player field.
        boolean hasTick = false;
        for (MethodNode m : cn.methods) {
            if (m.name.equals("tick") && m.desc.startsWith("(") && m.desc.endsWith(")V")) { hasTick = true; break; }
        }
        if (!hasTick) return false;
        int refs = 0;
        for (FieldNode f : cn.fields) {
            String d = f.desc;
            if (d.contains("Level") || d.contains("World")) refs++;      // mojmap uses Level
            if (d.contains("Player"))                        refs++;
            if (d.contains("GameRenderer"))                  refs++;
        }
        return refs >= 2;
    }

    private static boolean looksLikeClientConnection(ClassNode cn) {
        // ClientConnection extends SimpleChannelInboundHandler<Packet<?>> and
        // has a sendPacket(Packet) / send(Packet) method.
        if (cn.superName == null) return false;
        boolean ext = cn.superName.contains("SimpleChannelInboundHandler")
                   || cn.superName.contains("ChannelInboundHandler");
        boolean hasSend = hasMethodMatching(cn, m -> m.name.startsWith("send") && m.desc.startsWith("(L") && m.desc.endsWith(")V"));
        return ext && hasSend;
    }

    private static boolean looksLikeGameRenderer(ClassNode cn) {
        if (cn.name.equals("net/minecraft/client/renderer/GameRenderer")
         || cn.name.equals("net/minecraft/client/render/GameRenderer")
         || cn.name.endsWith("GameRenderer")) return true;
        for (MethodNode m : cn.methods) {
            if (m.name.equals("render") && m.desc.endsWith(")V")) return true;
        }
        return false;
    }

    private static boolean looksLikeKeyboard(ClassNode cn) {
        // Mojmap: net.minecraft.client.KeyboardHandler.keyPress(long, int, int, int, int)
        // Yarn:   net.minecraft.client.Keyboard.onKey(long, int, int, int, int)
        if (cn.name.equals("net/minecraft/client/KeyboardHandler")
         || cn.name.equals("net/minecraft/client/Keyboard")) return true;
        for (MethodNode m : cn.methods) {
            if ((m.name.equals("onKey") || m.name.equals("keyPress"))
                    && m.desc.equals("(JIIII)V")) return true;
        }
        return false;
    }

    private static boolean hasMethod(ClassNode cn, String name, String desc) {
        for (MethodNode m : cn.methods) {
            if (m.name.equals(name) && m.desc.equals(desc)) return true;
        }
        return false;
    }

    private static boolean hasMethodMatching(ClassNode cn, java.util.function.Predicate<MethodNode> p) {
        for (MethodNode m : cn.methods) if (p.test(m)) return true;
        return false;
    }

    // ------- patches -------

    private static boolean patchTick(ClassNode cn, String dispatcherOwner, String dispatcherMethod) {
        for (MethodNode m : cn.methods) {
            if (!m.name.equals("tick") || !m.desc.endsWith(")V")) continue;
            InsnList pre = new InsnList();
            pre.add(new MethodInsnNode(Opcodes.INVOKESTATIC, dispatcherOwner, dispatcherMethod, "()V", false));
            m.instructions.insert(pre);
            TICK_HITS++;
            System.out.println("[vanilla][asm] tick hook -> " + cn.name + "." + m.name + m.desc);
            return true;
        }
        return false;
    }

    private static boolean patchChannelRead(ClassNode cn) {
        for (MethodNode m : cn.methods) {
            if (!m.name.equals("channelRead0") && !m.name.equals("channelRead")) continue;
            if (!m.desc.contains("L")) continue;
            InsnList pre = new InsnList();
            pre.add(new VarInsnNode(Opcodes.ALOAD, 2)); // the packet
            pre.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                    "com/vanilla/hook/PacketHook", "onReceive", "(Ljava/lang/Object;)Z", false));
            LabelNode cont = new LabelNode();
            pre.add(new JumpInsnNode(Opcodes.IFEQ, cont));
            pre.add(new InsnNode(Opcodes.RETURN));
            pre.add(cont);
            m.instructions.insert(pre);
            NETTY_READ_HITS++;
            System.out.println("[vanilla][asm] netty-read hook -> " + cn.name);
            return true;
        }
        return false;
    }

    private static boolean patchSendPacket(ClassNode cn) {
        boolean any = false;
        for (MethodNode m : cn.methods) {
            if (!m.name.startsWith("send") && !m.name.startsWith("sendPacket")) continue;
            if (!m.desc.startsWith("(L")) continue;
            InsnList pre = new InsnList();
            pre.add(new VarInsnNode(Opcodes.ALOAD, 1));
            pre.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                    "com/vanilla/hook/PacketHook", "onSend", "(Ljava/lang/Object;)Z", false));
            LabelNode cont = new LabelNode();
            pre.add(new JumpInsnNode(Opcodes.IFEQ, cont));
            pre.add(new InsnNode(Opcodes.RETURN));
            pre.add(cont);
            m.instructions.insert(pre);
            NETTY_SEND_HITS++;
            System.out.println("[vanilla][asm] netty-send hook -> " + cn.name + "." + m.name + m.desc);
            any = true;
        }
        return any;
    }

    private static boolean patchRender(ClassNode cn) {
        for (MethodNode m : cn.methods) {
            if (!m.name.equals("render")) continue;
            InsnList pre = new InsnList();
            pre.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                    "com/vanilla/Vanilla", "onRender", "()V", false));
            m.instructions.insert(pre);
            RENDER_HITS++;
            System.out.println("[vanilla][asm] render hook -> " + cn.name + "." + m.name + m.desc);
            return true;
        }
        return false;
    }

    private static boolean patchKeyCallback(ClassNode cn) {
        // Call KeyBridge.onKey(key, action) at method entry.
        // Signature (JIIII)V: (window, key[arg2=iload 3], scancode, action[arg4=iload 5], mods)
        for (MethodNode m : cn.methods) {
            if ((!m.name.equals("onKey") && !m.name.equals("keyPress"))
                    || !m.desc.equals("(JIIII)V")) continue;
            InsnList pre = new InsnList();
            // args on an instance method: this=0, window=1(long,2 slots), key=3, scancode=4, action=5, mods=6
            pre.add(new VarInsnNode(Opcodes.ILOAD, 3));
            pre.add(new VarInsnNode(Opcodes.ILOAD, 5));
            pre.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                    "com/vanilla/hook/KeyBridge", "onKey", "(II)V", false));
            m.instructions.insert(pre);
            KEY_HITS++;
            System.out.println("[vanilla][asm] key hook -> " + cn.name + "." + m.name + m.desc);
            return true;
        }
        return false;
    }
}
