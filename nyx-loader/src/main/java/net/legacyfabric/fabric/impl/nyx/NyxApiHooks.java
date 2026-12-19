package net.legacyfabric.fabric.impl.nyx;

import net.legacyfabric.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.legacyfabric.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.legacyfabric.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.legacyfabric.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.legacyfabric.fabric.impl.client.keybinding.KeyBindingRegistryImpl;
import net.legacyfabric.fabric.impl.command.CommandRegistryImpl;
import net.legacyfabric.fabric.impl.networking.NyxClientNetworking;
import net.legacyfabric.fabric.impl.networking.NyxServerNetworking;
import net.minecraft.class_1600;
import net.minecraft.class_1845;
import net.minecraft.class_2015;
import net.minecraft.class_2107;
import net.minecraft.class_478;
import net.minecraft.class_663;
import net.minecraft.class_795;
import net.minecraft.class_798;
import net.minecraft.server.MinecraftServer;

public final class NyxApiHooks {

    private NyxApiHooks() {
    }

    private static void report(String where, Throwable error) {
        dev.nyx.loader.NyxRuntime.log("Legacy Fabric API hook " + where + " failed: " + error);
        error.printStackTrace();
    }

    public static void beforeEntrypoints(Object client) {
        try {
            dev.nyx.mc171.NyxModResources.install(client);
        } catch (Throwable error) {
            report("resources", error);
        }
    }

    public static void afterEntrypoints(Object client) {
        KeyBindingRegistryImpl.attach();
    }

    public static void clientTickStart(Object client) {
        ClientTickEvents.START_CLIENT_TICK.invoker().onStartTick((class_1600) client);
    }

    public static void clientTickEnd(Object client) {
        ClientTickEvents.END_CLIENT_TICK.invoker().onEndTick((class_1600) client);
    }

    public static void clientWorldTickStart(Object world) {
        ClientTickEvents.START_WORLD_TICK.invoker().onStartTick((class_478) world);
    }

    public static void clientWorldTickEnd(Object world) {
        ClientTickEvents.END_WORLD_TICK.invoker().onEndTick((class_478) world);
    }

    public static void serverTickStart(Object server) {
        ServerTickEvents.START_SERVER_TICK.invoker().onStartTick((MinecraftServer) server);
    }

    public static void serverTickEnd(Object server) {
        ServerTickEvents.END_SERVER_TICK.invoker().onEndTick((MinecraftServer) server);
    }

    public static void serverWorldTickStart(Object world) {
        ServerTickEvents.START_WORLD_TICK.invoker().onStartTick((class_795) world);
    }

    public static void serverWorldTickEnd(Object world) {
        ServerTickEvents.END_WORLD_TICK.invoker().onEndTick((class_795) world);
    }

    public static void serverStarting(Object server) {
        MinecraftServer instance = (MinecraftServer) server;
        ServerLifecycleEvents.SERVER_STARTING.invoker().onServerStarting(instance);
        try {
            CommandRegistryImpl.registerAll(instance);
        } catch (Throwable error) {
            report("commands", error);
        }
    }

    public static boolean serverStarted(boolean started, Object server) {
        if (started) {
            ServerLifecycleEvents.SERVER_STARTED.invoker().onServerStarted((MinecraftServer) server);
        }
        return started;
    }

    public static void serverStopping(Object server) {
        ServerLifecycleEvents.SERVER_STOPPING.invoker().onServerStopping((MinecraftServer) server);
    }

    public static void serverStopped(Object server) {
        ServerLifecycleEvents.SERVER_STOPPED.invoker().onServerStopped((MinecraftServer) server);
    }

    public static void playerJoined(Object player) {
        class_798 entity = (class_798) player;
        class_2107 handler = entity.field_2823;
        if (handler == null) {
            return;
        }
        MinecraftServer server = NyxServerNetworking.server(handler);
        ServerPlayConnectionEvents.INIT.invoker().onPlayInit(handler, server);
        ServerPlayConnectionEvents.JOIN.invoker().onPlayReady(handler, NyxServerNetworking.sender(handler), server);
    }

    public static void playerLeft(Object player) {
        class_798 entity = (class_798) player;
        class_2107 handler = entity.field_2823;
        if (handler == null) {
            return;
        }
        ServerPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(handler, NyxServerNetworking.server(handler));
        NyxServerNetworking.forget(handler);
    }

    public static boolean customPayload(Object handler, Object packet) {
        try {
            return NyxServerNetworking.receive((class_2107) handler, (class_663) packet);
        } catch (Throwable error) {
            report("custom payload", error);
            return false;
        }
    }

    public static void clientJoined(Object handler) {
        try {
            NyxClientNetworking.joined((class_1845) handler);
        } catch (Throwable error) {
            report("client join", error);
        }
    }

    public static void clientDisconnected(Object handler) {
        try {
            NyxClientNetworking.disconnected((class_1845) handler);
        } catch (Throwable error) {
            report("client disconnect", error);
        }
    }

    public static boolean clientCustomPayload(Object handler, Object packet) {
        try {
            return NyxClientNetworking.receive((class_1845) handler, (class_2015) packet);
        } catch (Throwable error) {
            report("client custom payload", error);
            return false;
        }
    }

    public static boolean hasPermission(Object player, String permission) {
        return net.legacyfabric.fabric.api.permission.v1.PermissionsApiHolder.getPlayerPermissionsApi()
                .hasPermission((class_798) player, permission);
    }
}
