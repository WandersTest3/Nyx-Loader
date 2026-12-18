package net.legacyfabric.fabric.api.networking.v1;

import io.netty.util.concurrent.Future;
import io.netty.util.concurrent.GenericFutureListener;
import net.legacyfabric.fabric.api.util.Identifier;
import net.minecraft.class_1967;
import net.minecraft.class_700;

public interface PacketSender {

    class_700 createPacket(String channel, class_1967 buf);

    default class_700 createPacket(Identifier channel, class_1967 buf) {
        return createPacket(channel.toString(), buf);
    }

    void sendPacket(class_700 packet);

    void sendPacket(class_700 packet, GenericFutureListener<? extends Future<? super Void>> callback);

    default void sendPacket(String channel, class_1967 buf) {
        sendPacket(createPacket(channel, buf));
    }

    default void sendPacket(Identifier channel, class_1967 buf) {
        sendPacket(createPacket(channel, buf));
    }

    default void sendPacket(String channel, class_1967 buf, GenericFutureListener<? extends Future<? super Void>> callback) {
        sendPacket(createPacket(channel, buf), callback);
    }

    default void sendPacket(Identifier channel, class_1967 buf, GenericFutureListener<? extends Future<? super Void>> callback) {
        sendPacket(createPacket(channel, buf), callback);
    }
}
