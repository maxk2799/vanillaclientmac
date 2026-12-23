package com.vanilla.agent;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.HashMap;
import java.util.Map;

public final class Transformer implements ClassFileTransformer {

    public static final Map<String, byte[]> ORIGINALS = new HashMap<>();

    public static int TICK_HITS, NETTY_READ_HITS, NETTY_SEND_HITS, RENDER_HITS, KEY_HITS;

    @Override
    public byte[] transform(ClassLoader loader,
                            String className,
                            Class<?> classBeingRedefined,
                            ProtectionDomain protectionDomain,
                            byte[] classfileBuffer) {

        if (className == null || classfileBuffer == null) return null;
        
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
            t.printStackTrace();
            return null;
        }
    }

    private static boolean looksLikeMinecraftClient(ClassNode cn) {
        return cn.name.equals("net/minecraft/client/Minecraft")
            || cn.name.equals("net/minecraft/client/MinecraftClient");
    }

    private static boolean looksLikeClientConnection(ClassNode cn) {
        if (cn.superName == null) return false;
        boolean ext = cn.superName.contains("SimpleChannelInboundHandler")
                   || cn.superName.contains("ChannelInboundHandler");
        boolean hasSend = hasMethodMatching(cn, m -> m.name.startsWith("send") && m.desc.startsWith("(L") && m.desc.endsWith(")V"));
        return ext && hasSend;
    }

    private static boolean looksLikeGameRenderer(ClassNode cn) {
        return cn.name.equals("net/minecraft/client/renderer/GameRenderer")
            || cn.name.equals("net/minecraft/client/render/GameRenderer");
    }

    private static boolean looksLikeKeyboard(ClassNode cn) {
        // Check for Keyboard class with key-related methods
        if (cn.name.contains("Keyboard") || cn.name.contains("keyboard")) {
            for (MethodNode m : cn.methods) {
                String methodName = m.name.toLowerCase();
                if (methodName.contains("key") || methodName.contains("input")) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean hasMethodMatching(ClassNode cn, java.util.function.Predicate<MethodNode> p) {
        for (MethodNode m : cn.methods) {
            if (p.test(m)) return true;
        }
        return false;
    }

    private static boolean patchTick(ClassNode cn, String targetClass, String targetMethod) {
        for (MethodNode m : cn.methods) {
            if (!m.name.equals("tick")) continue;
            InsnList pre = new InsnList();
            pre.add(new MethodInsnNode(Opcodes.INVOKESTATIC, targetClass, targetMethod, "()V", false));
            m.instructions.insert(pre);
            TICK_HITS++;
            System.out.println("[vanilla][asm] tick hook -> " + cn.name);
            return true;
        }
        return false;
    }

    private static boolean patchChannelRead(ClassNode cn) {
        for (MethodNode m : cn.methods) {
            if (!m.name.equals("channelRead")) continue;
            InsnList pre = new InsnList();
            pre.add(new VarInsnNode(Opcodes.ALOAD, 2));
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
        boolean patched = false;
        
        for (MethodNode m : cn.methods) {
            String methodName = m.name.toLowerCase();
            if (!methodName.contains("key") && !methodName.contains("input")) continue;
            
            System.out.println("[vanilla][asm] found key method: " + cn.name + "." + m.name + m.desc);
            
            InsnList pre = new InsnList();
            
            // Try different signature patterns
            // Pattern 1: (JIIII)V - old signature
            if (m.desc.equals("(JIIII)V")) {
                System.out.println("[vanilla][asm] using old signature (JIIII)V");
                pre.add(new VarInsnNode(Opcodes.ILOAD, 3)); // key
                pre.add(new VarInsnNode(Opcodes.ILOAD, 5)); // action
            }
            // Pattern 2: (JI L...;)V - new signature with event object
            else if (m.desc.matches("\\(JI[L][^;]+;\\)V")) {
                System.out.println("[vanilla][asm] using event signature: " + m.desc);
                String eventClass = m.desc.substring(m.desc.indexOf('L') + 1, m.desc.indexOf(';'));
                pre.add(new VarInsnNode(Opcodes.ALOAD, 4)); // event object
                pre.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, eventClass, "key", "()I", false));
                pre.add(new VarInsnNode(Opcodes.ILOAD, 3)); // action
            }
            // Pattern 3: Try to find key and action parameters dynamically
            else if (m.desc.startsWith("(J") && m.desc.contains("I")) {
                System.out.println("[vanilla][asm] using fallback signature: " + m.desc);
                // Assume action is at index 3 (after window long)
                pre.add(new InsnNode(Opcodes.BIPUSH));
                pre.add(new IntInsnNode(Opcodes.BIPUSH, 344)); // Right Shift keycode
                pre.add(new VarInsnNode(Opcodes.ILOAD, 3)); // action
            }
            else {
                System.out.println("[vanilla][asm] skipping unknown signature: " + m.desc);
                continue;
            }
            
            pre.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                    "com/vanilla/hook/KeyBridge", "onKey", "(II)V", false));
            m.instructions.insert(pre);
            KEY_HITS++;
            patched = true;
            System.out.println("[vanilla][asm] KEY HOOK APPLIED -> " + cn.name + "." + m.name + m.desc);
        }
        return patched;
    }
}
