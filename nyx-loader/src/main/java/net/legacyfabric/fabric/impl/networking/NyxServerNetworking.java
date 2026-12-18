package net.legacyfabric.fabric.impl.networking;

import io.netty.buffer.Unpooled;
import io.netty.util.concurrent.Future;
import io.netty.util.concurrent.GenericFutureListener;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.legacyfabric.fabric.api.networking.v1.PacketSender;
import net.legacyfabric.fabric.api.networking.v1.ServerPlayNetworking.PlayChannelHandler;
import net.minecraft.class_1967;
import net.minecraft.class_2015;
import net.minecraft.class_2107;
import net.minecraft.class_663;
import net.minecraft.class_700;
import net.minecraft.class_798;
import net.minecraft.server.MinecraftServer;

public final class NyxServerNetworking {

    private static final Map<String, PlayChannelHandler> GLOBAL = new HashMap<String, PlayChannelHandler>();
    private static final Map<class_2107, Map<String, PlayChannelHandler>> LOCAL = new WeakHashMap<class_2107, Map<String, PlayChannelHandler>>();
    private static final Map<class_2107, Set<String>> ANNOUNCED = new WeakHashMap<class_2107, Set<String>>();

    private NyxServerNetworking() {
    }

    public static synchronized boolean registerGlobal(String channel, PlayChannelHandler handler) {
        if (GLOBAL.containsKey(channel)) {
            return false;
        }
        GLOBAL.put(channel, handler);
        return true;
    }

    public static synchronized PlayChannelHandler unregisterGlobal(String channel) {
        return GLOBAL.remove(channel);
    }

    public static synchronized Set<String> globalChannels() {
        return new HashSet<String>(GLOBAL.keySet());
    }

    public static synchronized boolean register(class_2107 handler, String channel, PlayChannelHandler channelHandler) {
        Map<String, PlayChannelHandler> map = LOCAL.computeIfAbsent(handler, key -> new HashMap<String, PlayChannelHandler>());
        if (map.containsKey(channel)) {
            return false;
        }
        map.put(channel, channelHandler);
        return true;
    }

    public static synchronized PlayChannelHandler unregister(class_2107 handler, String channel) {
        Map<String, PlayChannelHandler> map = LOCAL.get(handler);
        return map == null ? null : map.remove(channel);
    }

    public static synchronized Set<String> received(class_2107 handler) {
        Set<String> channels = new LinkedHashSet<String>(GLOBAL.keySet());
        Map<String, PlayChannelHandler> map = LOCAL.get(handler);
        if (map != null) {
            channels.addAll(map.keySet());
        }
        return channels;
    }

    public static synchronized Set<String> sendable(class_2107 handler) {
        Set<String> channels = ANNOUNCED.get(handler);
        return channels == null ? Collections.<String>emptySet() : new HashSet<String>(channels);
    }

    public static class_700 createPacket(String channel, class_1967 buf) {
        return new class_2015(channel, buf);
    }

    public static MinecraftServer server(class_2107 handler) {
        class_798 player = handler.field_8928;
        return player != null ? player.field_2824 : MinecraftServer.method_2970();
    }

    public static PacketSender sender(class_2107 handler) {
        return new PacketSender() {
            @Override
            public class_700 createPacket(String channel, class_1967 buf) {
                return NyxServerNetworking.createPacket(channel, buf);
            }

            @Override
            public void sendPacket(class_700 packet) {
                handler.method_8166(packet);
            }

            @Override
            public void sendPacket(class_700 packet, GenericFutureListener<? extends Future<? super Void>> callback) {
                handler.method_8166(packet);
            }
        };
    }

    public static boolean receive(class_2107 handler, class_663 packet) {
        String channel = packet.method_7980();
        byte[] data = packet.method_7981();
        if (channel == null) {
            return false;
        }
        if ("REGISTER".equals(channel) || "UNREGISTER".equals(channel)) {
            announce(handler, data, "REGISTER".equals(channel));
            return false;
        }
        PlayChannelHandler target;
        synchronized (NyxServerNetworking.class) {
            Map<String, PlayChannelHandler> map = LOCAL.get(handler);
            target = map != null ? map.get(channel) : null;
            if (target == null) {
                target = GLOBAL.get(channel);
            }
        }
        if (target == null) {
            return false;
        }
        class_1967 buf = new class_1967(Unpooled.wrappedBuffer(data == null ? new byte[0] : data));
        target.receive(server(handler), handler.field_8928, handler, buf, sender(handler));
        return true;
    }

    private static synchronized void announce(class_2107 handler, byte[] data, boolean add) {
        if (data == null) {
            return;
        }
        Set<String> channels = ANNOUNCED.computeIfAbsent(handler, key -> new HashSet<String>());
        for (String name : new String(data, StandardCharsets.UTF_8).split("\u0000")) {
            if (name.isEmpty()) {
                continue;
            }
            if (add) {
                channels.add(name);
            } else {
                channels.remove(name);
            }
        }
    }

    public static synchronized void forget(class_2107 handler) {
        LOCAL.remove(handler);
        ANNOUNCED.remove(handler);
    }
}
