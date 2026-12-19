package net.legacyfabric.fabric.api.client.networking.v1;

import java.util.Set;
import net.legacyfabric.fabric.api.networking.v1.PacketSender;
import net.legacyfabric.fabric.api.util.Identifier;
import net.legacyfabric.fabric.impl.networking.NyxClientNetworking;
import net.minecraft.class_1600;
import net.minecraft.class_1845;
import net.minecraft.class_1967;
import net.minecraft.class_700;

public final class ClientPlayNetworking {

    private ClientPlayNetworking() {
    }

    public static boolean registerGlobalReceiver(String channel, PlayChannelHandler handler) {
        return NyxClientNetworking.registerGlobal(channel, handler);
    }

    public static boolean registerGlobalReceiver(Identifier channel, PlayChannelHandler handler) {
        return registerGlobalReceiver(channel.toString(), handler);
    }

    public static PlayChannelHandler unregisterGlobalReceiver(String channel) {
        return NyxClientNetworking.unregisterGlobal(channel);
    }

    public static PlayChannelHandler unregisterGlobalReceiver(Identifier channel) {
        return unregisterGlobalReceiver(channel.toString());
    }

    public static Set<String> getGlobalReceivers() {
        return NyxClientNetworking.globalChannels();
    }

    public static boolean registerReceiver(String channel, PlayChannelHandler handler) {
        return NyxClientNetworking.register(channel, handler);
    }

    public static boolean registerReceiver(Identifier channel, PlayChannelHandler handler) {
        return registerReceiver(channel.toString(), handler);
    }

    public static PlayChannelHandler unregisterReceiver(String channel) throws IllegalStateException {
        return NyxClientNetworking.unregister(channel);
    }

    public static PlayChannelHandler unregisterReceiver(Identifier channel) throws IllegalStateException {
        return unregisterReceiver(channel.toString());
    }

    public static Set<String> getReceived() throws IllegalStateException {
        return NyxClientNetworking.received();
    }

    public static Set<String> getSendable() throws IllegalStateException {
        return NyxClientNetworking.sendable();
    }

    public static boolean canSend(String channel) throws IllegalArgumentException {
        return NyxClientNetworking.currentHandler() != null;
    }

    public static boolean canSend(Identifier channel) throws IllegalArgumentException {
        return canSend(channel.toString());
    }

    public static class_700 createC2SPacket(String channel, class_1967 buf) {
        return NyxClientNetworking.createPacket(channel, buf);
    }

    public static class_700 createC2SPacket(Identifier channel, class_1967 buf) {
        return createC2SPacket(channel.toString(), buf);
    }

    public static PacketSender getSender() throws IllegalStateException {
        class_1845 handler = NyxClientNetworking.currentHandler();
        if (handler == null) {
            throw new IllegalStateException("Cannot get sender when not in a world");
        }
        return NyxClientNetworking.sender(handler);
    }

    public static void send(String channel, class_1967 buf) throws IllegalStateException {
        class_1845 handler = NyxClientNetworking.currentHandler();
        if (handler == null) {
            throw new IllegalStateException("Cannot send packets when not in a world");
        }
        handler.method_6840(createC2SPacket(channel, buf));
    }

    public static void send(Identifier channel, class_1967 buf) throws IllegalStateException {
        send(channel.toString(), buf);
    }

    @FunctionalInterface
    public interface PlayChannelHandler {

        void receive(class_1600 client, class_1845 handler, class_1967 buf, PacketSender responseSender);
    }
}
