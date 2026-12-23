package dev.nyx.loader.launch;

import dev.nyx.loader.NyxRuntime;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

final class EntryPatch {

    private static final String MAIN = "net.minecraft.client.main.Main";
    private static final String HOOKS = "dev/nyx/loader/Hooks";

    private static volatile boolean searched;
    private static volatile String minecraftClass;

    private EntryPatch() {
    }

    static boolean isMinecraft(String internalName) {
        if (!internalName.startsWith("net/minecraft/")) {
            return false;
        }
        if (!searched) {
            search();
        }
        return internalName.equals(minecraftClass);
    }

    private static synchronized void search() {
        if (searched) {
            return;
        }
        try {
            minecraftClass = find(NyxLaunch.getClassBytes(MAIN, false));
        } catch (IOException error) {
            NyxRuntime.log("Could not read " + MAIN + ": " + error);
        }
        if (minecraftClass == null) {
            NyxRuntime.log("Could not find the Minecraft class: Fabric client entrypoints will not run");
        }
        searched = true;
    }

    private static String find(byte[] bytes) {
        if (bytes == null) {
            return null;
        }
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        for (MethodNode method : node.methods) {
            if (!method.desc.startsWith("([Ljava/lang/String;")) {
                continue;
            }
            Set<String> created = new HashSet<>();
            for (AbstractInsnNode insn : method.instructions) {
                if (insn.getOpcode() == Opcodes.NEW) {
                    created.add(((TypeInsnNode) insn).desc);
                }
            }
            for (AbstractInsnNode insn : method.instructions) {
                if (insn.getOpcode() != Opcodes.INVOKESPECIAL) {
                    continue;
                }
                MethodInsnNode call = (MethodInsnNode) insn;
                Type[] arguments = Type.getArgumentTypes(call.desc);
                if (call.name.equals("<init>") && call.owner.startsWith("net/minecraft/") && arguments.length == 1
                        && arguments[0].getSort() == Type.OBJECT && !arguments[0].getInternalName().equals(call.owner)
                        && arguments[0].getInternalName().startsWith("net/minecraft/")
                        && created.contains(arguments[0].getInternalName())) {
                    return call.owner;
                }
            }
            for (AbstractInsnNode insn : method.instructions) {
                if (insn.getOpcode() != Opcodes.INVOKESPECIAL) {
                    continue;
                }
                MethodInsnNode call = (MethodInsnNode) insn;
                if (call.name.equals("<init>") && call.owner.startsWith("net/minecraft/")
                        && Type.getArgumentTypes(call.desc).length > 4 && call.desc.contains("Ljava/io/File;")) {
                    return call.owner;
                }
            }
        }
        return null;
    }

    static byte[] patch(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        String optionsDescriptor = "(L" + node.name + ";Ljava/io/File;)V";
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode insn : method.instructions) {
                if (insn.getOpcode() == Opcodes.INVOKESPECIAL && ((MethodInsnNode) insn).name.equals("<init>")
                        && ((MethodInsnNode) insn).desc.equals(optionsDescriptor)) {
                    AbstractInsnNode start = insn;
                    while (start != null && !(start.getOpcode() == Opcodes.NEW
                            && ((TypeInsnNode) start).desc.equals(((MethodInsnNode) insn).owner))) {
                        start = start.getPrevious();
                    }
                    if (start != null) {
                        method.instructions.insertBefore(start, hook());
                        return write(node);
                    }
                }
            }
        }
        for (MethodNode method : node.methods) {
            if (!method.name.equals("<init>")) {
                continue;
            }
            for (AbstractInsnNode insn : method.instructions) {
                if (insn.getOpcode() == Opcodes.PUTFIELD && ((FieldInsnNode) insn).owner.equals(node.name)
                        && ((FieldInsnNode) insn).desc.equals("Ljava/io/File;")) {
                    method.instructions.insert(insn, hook());
                    return write(node);
                }
            }
        }
        NyxRuntime.log("Could not hook " + node.name + ": Fabric client entrypoints will not run");
        return bytes;
    }

    private static InsnList hook() {
        InsnList call = new InsnList();
        call.add(new VarInsnNode(Opcodes.ALOAD, 0));
        call.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "startFabricClient", "(Ljava/lang/Object;)V", false));
        return call;
    }

    private static byte[] write(ClassNode node) {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }
}
