package net.legacyfabric.fabric.api.networking.v1;

import java.util.Set;
import net.legacyfabric.fabric.api.util.Identifier;
import net.legacyfabric.fabric.impl.networking.NyxServerNetworking;
import net.minecraft.class_1967;
import net.minecraft.class_2107;
import net.minecraft.class_700;
import net.minecraft.class_798;
import net.minecraft.server.MinecraftServer;

public final class ServerPlayNetworking {

    private ServerPlayNetworking() {
    }

    public static boolean registerGlobalReceiver(String channel, PlayChannelHandler handler) {
        return NyxServerNetworking.registerGlobal(channel, handler);
    }

    public static boolean registerGlobalReceiver(Identifier channel, PlayChannelHandler handler) {
        return registerGlobalReceiver(channel.toString(), handler);
    }

    public static PlayChannelHandler unregisterGlobalReceiver(String channel) {
        return NyxServerNetworking.unregisterGlobal(channel);
    }

    public static PlayChannelHandler unregisterGlobalReceiver(Identifier channel) {
        return unregisterGlobalReceiver(channel.toString());
    }

    public static Set<String> getGlobalReceivers() {
        return NyxServerNetworking.globalChannels();
    }

    public static boolean registerReceiver(class_2107 handler, String channel, PlayChannelHandler channelHandler) {
        return NyxServerNetworking.register(handler, channel, channelHandler);
    }

    public static boolean registerReceiver(class_2107 handler, Identifier channel, PlayChannelHandler channelHandler) {
        return registerReceiver(handler, channel.toString(), channelHandler);
    }

    public static PlayChannelHandler unregisterReceiver(class_2107 handler, String channel) {
        return NyxServerNetworking.unregister(handler, channel);
    }

    public static PlayChannelHandler unregisterReceiver(class_2107 handler, Identifier channel) {
        return unregisterReceiver(handler, channel.toString());
    }

    public static Set<String> getReceived(class_798 player) {
        return getReceived(player.field_2823);
    }

    public static Set<String> getReceived(class_2107 handler) {
        return NyxServerNetworking.received(handler);
    }

    public static Set<String> getSendable(class_798 player) {
        return getSendable(player.field_2823);
    }

    public static Set<String> getSendable(class_2107 handler) {
        return NyxServerNetworking.sendable(handler);
    }

    public static boolean canSend(class_798 player, String channel) {
        return canSend(player.field_2823, channel);
    }

    public static boolean canSend(class_2107 handler, String channel) {
        return handler != null;
    }

    public static class_700 createS2CPacket(String channel, class_1967 buf) {
        return NyxServerNetworking.createPacket(channel, buf);
    }

    public static class_700 createS2CPacket(Identifier channel, class_1967 buf) {
        return createS2CPacket(channel.toString(), buf);
    }

    public static PacketSender getSender(class_798 player) {
        return getSender(player.field_2823);
    }

    public static PacketSender getSender(class_2107 handler) {
        return NyxServerNetworking.sender(handler);
    }

    public static void send(class_798 player, String channel, class_1967 buf) {
        player.field_2823.method_8166(createS2CPacket(channel, buf));
    }

    public static void send(class_798 player, Identifier channel, class_1967 buf) {
        send(player, channel.toString(), buf);
    }

    public static MinecraftServer getServer(class_2107 handler) {
        return NyxServerNetworking.server(handler);
    }

    @FunctionalInterface
    public interface PlayChannelHandler {

        void receive(MinecraftServer server, class_798 player, class_2107 handler, class_1967 buf, PacketSender responseSender);
    }
}
