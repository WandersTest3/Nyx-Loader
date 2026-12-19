package net.legacyfabric.fabric.impl.networking;

import io.netty.buffer.Unpooled;
import io.netty.util.concurrent.Future;
import io.netty.util.concurrent.GenericFutureListener;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.legacyfabric.fabric.api.client.networking.v1.C2SPlayChannelEvents;
import net.legacyfabric.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.legacyfabric.fabric.api.client.networking.v1.ClientPlayNetworking.PlayChannelHandler;
import net.legacyfabric.fabric.api.networking.v1.PacketSender;
import net.minecraft.class_1600;
import net.minecraft.class_1845;
import net.minecraft.class_1967;
import net.minecraft.class_2015;
import net.minecraft.class_663;
import net.minecraft.class_700;

public final class NyxClientNetworking {

    private static final Map<String, PlayChannelHandler> GLOBAL = new HashMap<String, PlayChannelHandler>();
    private static final Map<String, PlayChannelHandler> LOCAL = new HashMap<String, PlayChannelHandler>();
    private static final Set<String> ANNOUNCED = new HashSet<String>();
    private static class_1845 active;

    private NyxClientNetworking() {
    }

    public static synchronized boolean registerGlobal(String channel, PlayChannelHandler handler) {
        if (GLOBAL.containsKey(channel)) {
            return false;
        }
        GLOBAL.put(channel, handler);
        if (active != null) {
            announce(active, Collections.singletonList(channel));
        }
        return true;
    }

    public static synchronized PlayChannelHandler unregisterGlobal(String channel) {
        return GLOBAL.remove(channel);
    }

    public static synchronized Set<String> globalChannels() {
        return new HashSet<String>(GLOBAL.keySet());
    }

    public static synchronized boolean register(String channel, PlayChannelHandler handler) {
        requireWorld();
        if (LOCAL.containsKey(channel)) {
            return false;
        }
        LOCAL.put(channel, handler);
        announce(active, Collections.singletonList(channel));
        return true;
    }

    public static synchronized PlayChannelHandler unregister(String channel) {
        requireWorld();
        return LOCAL.remove(channel);
    }

    public static synchronized Set<String> received() {
        requireWorld();
        Set<String> channels = new LinkedHashSet<String>(GLOBAL.keySet());
        channels.addAll(LOCAL.keySet());
        return channels;
    }

    public static synchronized Set<String> sendable() {
        requireWorld();
        return new HashSet<String>(ANNOUNCED);
    }

    private static void requireWorld() {
        if (active == null) {
            throw new IllegalStateException("Not connected to a server");
        }
    }

    public static synchronized class_1845 currentHandler() {
        return active;
    }

    public static class_700 createPacket(String channel, class_1967 buf) {
        return new class_663(channel, buf);
    }

    public static PacketSender sender(class_1845 handler) {
        return new PacketSender() {
            @Override
            public class_700 createPacket(String channel, class_1967 buf) {
                return NyxClientNetworking.createPacket(channel, buf);
            }

            @Override
            public void sendPacket(class_700 packet) {
                handler.method_6840(packet);
            }

            @Override
            public void sendPacket(class_700 packet, GenericFutureListener<? extends Future<? super Void>> callback) {
                handler.method_6840(packet);
            }
        };
    }

    private static void announce(class_1845 handler, List<String> channels) {
        if (channels.isEmpty()) {
            return;
        }
        StringBuilder joined = new StringBuilder();
        for (String channel : channels) {
            if (joined.length() > 0) {
                joined.append('\u0000');
            }
            joined.append(channel);
        }
        handler.method_6840(new class_663("REGISTER", joined.toString().getBytes(StandardCharsets.UTF_8)));
    }

    public static void joined(class_1845 handler) {
        class_1600 client = class_1600.method_2965();
        List<String> channels;
        synchronized (NyxClientNetworking.class) {
            active = handler;
            ANNOUNCED.clear();
            LOCAL.clear();
            channels = new ArrayList<String>(GLOBAL.keySet());
        }
        ClientPlayConnectionEvents.INIT.invoker().onPlayInit(handler, client);
        announce(handler, channels);
        ClientPlayConnectionEvents.JOIN.invoker().onPlayReady(handler, sender(handler), client);
    }

    public static void disconnected(class_1845 handler) {
        synchronized (NyxClientNetworking.class) {
            if (active != handler) {
                return;
            }
            active = null;
            LOCAL.clear();
            ANNOUNCED.clear();
        }
        ClientPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(handler, class_1600.method_2965());
    }

    public static boolean receive(class_1845 handler, class_2015 packet) {
        String channel = packet.method_7733();
        byte[] data = packet.method_7734();
        if (channel == null) {
            return false;
        }
        if ("REGISTER".equals(channel) || "UNREGISTER".equals(channel)) {
            boolean add = "REGISTER".equals(channel);
            List<String> names = new ArrayList<String>();
            if (data != null) {
                for (String name : new String(data, StandardCharsets.UTF_8).split("\u0000")) {
                    if (!name.isEmpty()) {
                        names.add(name);
                    }
                }
            }
            synchronized (NyxClientNetworking.class) {
                if (add) {
                    ANNOUNCED.addAll(names);
                } else {
                    ANNOUNCED.removeAll(names);
                }
            }
            if (add) {
                C2SPlayChannelEvents.REGISTER.invoker().onChannelRegister(handler, sender(handler), class_1600.method_2965(), names);
            } else {
                C2SPlayChannelEvents.UNREGISTER.invoker().onChannelUnregister(handler, sender(handler), class_1600.method_2965(), names);
            }
            return false;
        }
        PlayChannelHandler target;
        synchronized (NyxClientNetworking.class) {
            target = LOCAL.get(channel);
            if (target == null) {
                target = GLOBAL.get(channel);
            }
        }
        if (target == null) {
            return false;
        }
        class_1967 buf = new class_1967(Unpooled.wrappedBuffer(data == null ? new byte[0] : data));
        target.receive(class_1600.method_2965(), handler, buf, sender(handler));
        return true;
    }
}
