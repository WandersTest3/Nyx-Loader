package dev.nyx.loader.launch;

import dev.nyx.loader.NyxRuntime;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

final class GamePatcher {

    private static final String MINECRAFT = "net/minecraft/class_1600";
    private static final String RENDERER = "net/minecraft/class_524";
    private static final String RENDER_METHOD = "method_1331";
    private static final String MOUSE_INPUT = "method_1035";
    private static final String SCREEN = "net/minecraft/class_388";
    private static final String BRAND = "net/minecraft/client/ClientBrandRetriever";
    private static final String HOOKS = "dev/nyx/loader/Hooks";
    private static final String FRAME = "dev/nyx/mc171/NyxFrame";
    private static final String MENU = "dev/nyx/mc171/NyxMenuHook";
    private static final String PACKS = "net/minecraft/class_617";
    private static final String PACK_HOOK = "dev/nyx/mc171/NyxPackHook";

    private static final String INIT = "method_2921";
    private static final String INIT_MARKER = "Pre startup";
    private static final String LWJGL_MARKER = "LWJGL Version: ";
    private static final String TICK = "method_2954";
    private static final String TICK_MARKER = "Ticking screen";
    private static final String FRAME_METHOD = "method_6648";
    private static final String REFRESH = "method_5576";
    private static final String RUN = "method_5580";
    private static final String GAME_LOOP = "method_2916";
    private static final String HAS_CRASHED = "field_3776";
    private static final String CRASH = "dev/nyx/mc171/NyxCrash";
    private static final String DRAW = "method_1025";
    private static final String CLICK = "method_1026";
    private static final String API = "net/legacyfabric/fabric/impl/nyx/NyxApiHooks";
    private static final String SERVER = "net/minecraft/server/MinecraftServer";
    private static final String SERVER_WORLD = "net/minecraft/class_795";
    private static final String CLIENT_WORLD = "net/minecraft/class_478";
    private static final String PLAYER_MANAGER = "net/minecraft/class_743";
    private static final String PLAY_HANDLER = "net/minecraft/class_2107";
    private static final String PLAYER = "net/minecraft/class_798";
    private static final String PERMISSIBLE = "net/legacyfabric/fabric/api/permission/v1/PermissibleCommandSource";
    private static final String CLIENT_HANDLER = "net/minecraft/class_1845";
    private static final String OBJECT_HOOK = "(Ljava/lang/Object;)V";

    private GamePatcher() {
    }

    static byte[] transform(String name, byte[] bytes) {
        if (bytes == null) {
            return null;
        }
        try {
            if (!GameVersion.hasNativeAdapter()) {
                if (name.equals(BRAND)) {
                    return patchBrand(bytes);
                }
                return EntryPatch.isMinecraft(name) ? EntryPatch.patch(bytes) : bytes;
            }
            RuntimeNames names = NyxLaunch.names();
            if (name.equals(names.map(MINECRAFT))) {
                return patchMinecraft(bytes);
            }
            if (name.equals(names.map(RENDERER))) {
                return patchRenderer(bytes);
            }
            if (name.equals(names.map(SCREEN))) {
                return patchScreen(bytes);
            }
            if (name.equals(names.map(PACKS))) {
                return patchMainMenu(bytes, PACK_HOOK);
            }
            if (name.equals(BRAND)) {
                return patchBrand(bytes);
            }
            if (name.equals(names.map(SERVER))) {
                return patchServer(bytes);
            }
            if (name.equals(names.map(SERVER_WORLD))) {
                return patchWorldTick(bytes, "serverWorldTickStart", "serverWorldTickEnd");
            }
            if (name.equals(names.map(CLIENT_WORLD))) {
                return patchWorldTick(bytes, "clientWorldTickStart", "clientWorldTickEnd");
            }
            if (name.equals(names.map(PLAYER_MANAGER))) {
                return patchPlayerManager(bytes);
            }
            if (name.equals(names.map(PLAY_HANDLER))) {
                return patchPlayHandler(bytes);
            }
            if (name.equals(names.map(PLAYER))) {
                return patchPlayer(bytes);
            }
            if (name.equals(names.map(CLIENT_HANDLER))) {
                return patchClientHandler(bytes);
            }
            return bytes;
        } catch (RuntimeException error) {
            NyxRuntime.log("Failed to patch " + name + ": " + error);
            return bytes;
        }
    }

    private static ClassNode read(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    private static byte[] write(ClassNode node) {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static byte[] patchMinecraft(byte[] bytes) {
        ClassNode node = read(bytes);
        RuntimeNames names = NyxLaunch.names();
        String initName = names.method(INIT);
        String tickName = names.method(TICK);
        String frameName = names.method(FRAME_METHOD);
        String refreshName = names.method(REFRESH);
        String runName = names.method(RUN);
        String loopName = names.method(GAME_LOOP);
        String crashedName = names.field(HAS_CRASHED);
        String self = node.name;
        boolean loopPatched = false;
        boolean crashedPatched = false;
        boolean init = false;
        boolean fabric = false;
        boolean tick = false;
        boolean frame = false;
        for (MethodNode method : node.methods) {
            if (!"()V".equals(method.desc)) {
                continue;
            }
            if (initName.equals(method.name) && constant(method, INIT_MARKER) != null) {
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (insn.getOpcode() == Opcodes.RETURN) {
                        method.instructions.insertBefore(insn, call(HOOKS, "onGameStart", "()V"));
                    }
                }
                init = true;
                AbstractInsnNode lwjgl = constant(method, LWJGL_MARKER);
                if (lwjgl != null) {
                    AbstractInsnNode target = lwjgl;
                    while (target != null && !(target instanceof FieldInsnNode && target.getOpcode() == Opcodes.GETSTATIC)) {
                        target = target.getPrevious();
                    }
                    if (target == null) {
                        target = lwjgl;
                    }
                    InsnList list = new InsnList();
                    list.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    list.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "startFabricClient", "(Ljava/lang/Object;)V", false));
                    method.instructions.insertBefore(target, list);
                    fabric = true;
                }
            } else if (tickName.equals(method.name) && constant(method, TICK_MARKER) != null) {
                InsnList head = new InsnList();
                head.add(call(HOOKS, "onClientTick", "()V"));
                head.add(new VarInsnNode(Opcodes.ALOAD, 0));
                head.add(call(API, "clientTickStart", OBJECT_HOOK));
                method.instructions.insert(head);
                atReturns(method, API, "clientTickEnd");
                tick = true;
            } else if (refreshName.equals(method.name) && (method.access & Opcodes.ACC_STATIC) == 0) {
                LabelNode run = new LabelNode();
                InsnList guard = new InsnList();
                guard.add(call(HOOKS, "offRenderThread", "()Z"));
                guard.add(new JumpInsnNode(Opcodes.IFEQ, run));
                guard.add(new VarInsnNode(Opcodes.ALOAD, 0));
                guard.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "deferRefresh", "(Ljava/lang/Object;)V", false));
                guard.add(new InsnNode(Opcodes.RETURN));
                guard.add(run);
                method.instructions.insert(guard);
            } else if (runName.equals(method.name)) {
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (insn instanceof MethodInsnNode) {
                        MethodInsnNode call = (MethodInsnNode) insn;
                        if (self.equals(call.owner) && loopName.equals(call.name) && "()V".equals(call.desc)
                                && call.getOpcode() != Opcodes.INVOKESTATIC) {
                            method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, CRASH, "runLoop",
                                    "(Ljava/lang/Object;)V", false));
                            loopPatched = true;
                        }
                    } else if (insn instanceof FieldInsnNode && insn.getOpcode() == Opcodes.GETFIELD) {
                        FieldInsnNode field = (FieldInsnNode) insn;
                        if (self.equals(field.owner) && crashedName.equals(field.name) && "Z".equals(field.desc)) {
                            method.instructions.set(field, new MethodInsnNode(Opcodes.INVOKESTATIC, CRASH, "hasCrashed",
                                    "(Ljava/lang/Object;)Z", false));
                            crashedPatched = true;
                        }
                    }
                }
            } else if (frameName.equals(method.name) && startsWithDisplayUpdate(method)) {
                method.instructions.insert(call(FRAME, "onFrame", "()V"));
                frame = true;
            }
        }
        if (!loopPatched || !crashedPatched) {
            NyxRuntime.log("Crash recovery hooks: loop=" + loopPatched + " crashed=" + crashedPatched);
        }
        if (!init || !fabric || !tick || !frame) {
            NyxRuntime.log("Minecraft hooks: init=" + init + " fabric=" + fabric + " tick=" + tick + " frame=" + frame);
        }
        return write(node);
    }

    private static byte[] patchMainMenu(byte[] bytes, String hook) {
        ClassNode node = read(bytes);
        RuntimeNames names = NyxLaunch.names();
        String drawName = names.method(DRAW);
        String clickName = names.method(CLICK);
        String screen = names.map(SCREEN);
        boolean draw = false;
        boolean click = false;
        for (MethodNode method : node.methods) {
            if (drawName.equals(method.name) && "(IIF)V".equals(method.desc)) {
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (insn.getOpcode() == Opcodes.RETURN) {
                        InsnList list = new InsnList();
                        list.add(new VarInsnNode(Opcodes.ALOAD, 0));
                        list.add(new VarInsnNode(Opcodes.ILOAD, 1));
                        list.add(new VarInsnNode(Opcodes.ILOAD, 2));
                        list.add(new VarInsnNode(Opcodes.FLOAD, 3));
                        list.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hook, "draw", "(L" + screen + ";IIF)V", false));
                        method.instructions.insertBefore(insn, list);
                    }
                }
                draw = true;
            } else if (clickName.equals(method.name) && "(III)V".equals(method.desc)) {
                InsnList list = new InsnList();
                LabelNode proceed = new LabelNode();
                list.add(new VarInsnNode(Opcodes.ALOAD, 0));
                list.add(new VarInsnNode(Opcodes.ILOAD, 1));
                list.add(new VarInsnNode(Opcodes.ILOAD, 2));
                list.add(new VarInsnNode(Opcodes.ILOAD, 3));
                list.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hook, "click", "(L" + screen + ";III)Z", false));
                list.add(new JumpInsnNode(Opcodes.IFEQ, proceed));
                list.add(new InsnNode(Opcodes.RETURN));
                list.add(proceed);
                method.instructions.insert(list);
                click = true;
            }
        }
        if (!draw || !click) {
            NyxRuntime.log("Mod menu button not installed: draw=" + draw + " click=" + click);
        }
        return write(node);
    }

    private static byte[] patchRenderer(byte[] bytes) {
        ClassNode node = read(bytes);
        String methodName = NyxLaunch.names().method(RENDER_METHOD);
        boolean patched = false;
        for (MethodNode method : node.methods) {
            if (methodName.equals(method.name) && "(F)V".equals(method.desc)) {
                atReturns(method, MENU, "overlay");
                patched = true;
            }
        }
        if (!patched) {
            NyxRuntime.log("Mod menu button not installed: renderer hook missing");
        }
        return write(node);
    }

    private static byte[] patchScreen(byte[] bytes) {
        ClassNode node = read(bytes);
        String methodName = NyxLaunch.names().method(MOUSE_INPUT);
        boolean patched = false;
        for (MethodNode method : node.methods) {
            if (methodName.equals(method.name) && "()V".equals(method.desc)) {
                InsnList list = new InsnList();
                LabelNode proceed = new LabelNode();
                list.add(new VarInsnNode(Opcodes.ALOAD, 0));
                list.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MENU, "mouse", "(Ljava/lang/Object;)Z", false));
                list.add(new JumpInsnNode(Opcodes.IFEQ, proceed));
                list.add(new InsnNode(Opcodes.RETURN));
                list.add(proceed);
                method.instructions.insert(list);
                patched = true;
            }
        }
        if (!patched) {
            NyxRuntime.log("Mod menu button not installed: screen hook missing");
        }
        return write(node);
    }

    private static byte[] patchBrand(byte[] bytes) {
        ClassNode node = read(bytes);
        for (MethodNode method : node.methods) {
            if ("()Ljava/lang/String;".equals(method.desc) && (method.access & Opcodes.ACC_STATIC) != 0) {
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (insn.getOpcode() == Opcodes.ARETURN) {
                        method.instructions.insertBefore(insn,
                                call(HOOKS, "insertBranding", "(Ljava/lang/String;)Ljava/lang/String;"));
                    }
                }
            }
        }
        return write(node);
    }

    private static void atReturns(MethodNode method, String owner, String hook) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn.getOpcode() == Opcodes.RETURN) {
                InsnList list = new InsnList();
                list.add(new VarInsnNode(Opcodes.ALOAD, 0));
                list.add(call(owner, hook, OBJECT_HOOK));
                method.instructions.insertBefore(insn, list);
            }
        }
    }

    private static void atHead(MethodNode method, String hook, int local) {
        InsnList list = new InsnList();
        list.add(new VarInsnNode(Opcodes.ALOAD, local));
        list.add(call(API, hook, OBJECT_HOOK));
        method.instructions.insert(list);
    }

    private static byte[] patchServer(byte[] bytes) {
        ClassNode node = read(bytes);
        RuntimeNames names = NyxLaunch.names();
        String tick = names.method("method_3044");
        String stop = names.method("method_3034");
        String start = names.method("method_3011");
        int done = 0;
        for (MethodNode method : node.methods) {
            if (!"()V".equals(method.desc)) {
                continue;
            }
            if (tick.equals(method.name)) {
                atHead(method, "serverTickStart", 0);
                atReturns(method, API, "serverTickEnd");
                done++;
            } else if (stop.equals(method.name)) {
                atHead(method, "serverStopping", 0);
                atReturns(method, API, "serverStopped");
                done++;
            } else if ("run".equals(method.name)) {
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (insn instanceof MethodInsnNode && start.equals(((MethodInsnNode) insn).name)
                            && "()Z".equals(((MethodInsnNode) insn).desc) && insn.getOpcode() != Opcodes.INVOKESTATIC) {
                        InsnList before = new InsnList();
                        before.add(new VarInsnNode(Opcodes.ALOAD, 0));
                        before.add(call(API, "serverStarting", OBJECT_HOOK));
                        method.instructions.insertBefore(insn, before);
                        InsnList after = new InsnList();
                        after.add(new VarInsnNode(Opcodes.ALOAD, 0));
                        after.add(call(API, "serverStarted", "(ZLjava/lang/Object;)Z"));
                        method.instructions.insert(insn, after);
                        done++;
                    }
                }
            }
        }
        if (done < 3) {
            NyxRuntime.log("Server lifecycle hooks incomplete: " + done);
        }
        return write(node);
    }

    private static byte[] patchWorldTick(byte[] bytes, String start, String end) {
        ClassNode node = read(bytes);
        String tick = NyxLaunch.names().method("method_3646");
        for (MethodNode method : node.methods) {
            if (tick.equals(method.name) && "()V".equals(method.desc)) {
                atHead(method, start, 0);
                atReturns(method, API, end);
            }
        }
        return write(node);
    }

    private static byte[] patchPlayerManager(byte[] bytes) {
        ClassNode node = read(bytes);
        RuntimeNames names = NyxLaunch.names();
        String join = names.method("method_1980");
        String leave = names.method("method_2006");
        String player = "L" + names.map("net/minecraft/class_798") + ";";
        String connection = "L" + names.map("net/minecraft/class_1957") + ";";
        for (MethodNode method : node.methods) {
            if (join.equals(method.name) && ("(" + connection + player + ")V").equals(method.desc)) {
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (insn.getOpcode() == Opcodes.RETURN) {
                        InsnList list = new InsnList();
                        list.add(new VarInsnNode(Opcodes.ALOAD, 2));
                        list.add(call(API, "playerJoined", OBJECT_HOOK));
                        method.instructions.insertBefore(insn, list);
                    }
                }
            } else if (leave.equals(method.name) && ("(" + player + ")V").equals(method.desc)) {
                atHead(method, "playerLeft", 1);
            }
        }
        return write(node);
    }

    private static byte[] patchPlayHandler(byte[] bytes) {
        ClassNode node = read(bytes);
        RuntimeNames names = NyxLaunch.names();
        String payload = names.method("method_7936");
        String desc = "(L" + names.map("net/minecraft/class_663") + ";)V";
        for (MethodNode method : node.methods) {
            if (payload.equals(method.name) && desc.equals(method.desc)) {
                InsnList list = new InsnList();
                LabelNode proceed = new LabelNode();
                list.add(new VarInsnNode(Opcodes.ALOAD, 0));
                list.add(new VarInsnNode(Opcodes.ALOAD, 1));
                list.add(call(API, "customPayload", "(Ljava/lang/Object;Ljava/lang/Object;)Z"));
                list.add(new JumpInsnNode(Opcodes.IFEQ, proceed));
                list.add(new InsnNode(Opcodes.RETURN));
                list.add(proceed);
                method.instructions.insert(list);
            }
        }
        return write(node);
    }

    private static byte[] patchPlayer(byte[] bytes) {
        ClassNode node = read(bytes);
        if (!node.interfaces.contains(PERMISSIBLE)) {
            node.interfaces.add(PERMISSIBLE);
        }
        MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, "hasPermission", "(Ljava/lang/String;)Z", null, null);
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
        method.instructions.add(call(API, "hasPermission", "(Ljava/lang/Object;Ljava/lang/String;)Z"));
        method.instructions.add(new InsnNode(Opcodes.IRETURN));
        node.methods.add(method);
        return write(node);
    }

    private static byte[] patchClientHandler(byte[] bytes) {
        ClassNode node = read(bytes);
        RuntimeNames names = NyxLaunch.names();
        String payload = names.method("method_7569");
        String join = names.method("method_7580");
        String disconnect = names.method("method_7456");
        String cleanup = names.method("method_6842");
        String payloadDesc = "(L" + names.map("net/minecraft/class_2015") + ";)V";
        for (MethodNode method : node.methods) {
            if (payload.equals(method.name) && payloadDesc.equals(method.desc)) {
                InsnList list = new InsnList();
                LabelNode proceed = new LabelNode();
                list.add(new VarInsnNode(Opcodes.ALOAD, 0));
                list.add(new VarInsnNode(Opcodes.ALOAD, 1));
                list.add(call(API, "clientCustomPayload", "(Ljava/lang/Object;Ljava/lang/Object;)Z"));
                list.add(new JumpInsnNode(Opcodes.IFEQ, proceed));
                list.add(new InsnNode(Opcodes.RETURN));
                list.add(proceed);
                method.instructions.insert(list);
            } else if (join.equals(method.name) && method.desc.endsWith(")V") && method.desc.startsWith("(L")) {
                atReturns(method, API, "clientJoined");
            } else if (disconnect.equals(method.name) && method.desc.endsWith(")V") && method.desc.startsWith("(L")) {
                atHead(method, "clientDisconnected", 0);
            } else if (cleanup.equals(method.name) && "()V".equals(method.desc)) {
                atHead(method, "clientDisconnected", 0);
            }
        }
        return write(node);
    }

    private static InsnList call(String owner, String name, String desc) {
        InsnList list = new InsnList();
        list.add(new MethodInsnNode(Opcodes.INVOKESTATIC, owner, name, desc, false));
        return list;
    }

    private static AbstractInsnNode constant(MethodNode method, String value) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof LdcInsnNode && value.equals(((LdcInsnNode) insn).cst)) {
                return insn;
            }
        }
        return null;
    }

    private static boolean startsWithDisplayUpdate(MethodNode method) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn.getOpcode() < 0) {
                continue;
            }
            return insn instanceof MethodInsnNode && insn.getOpcode() == Opcodes.INVOKESTATIC
                    && "org/lwjgl/opengl/Display".equals(((MethodInsnNode) insn).owner)
                    && "update".equals(((MethodInsnNode) insn).name);
        }
        return false;
    }
}
