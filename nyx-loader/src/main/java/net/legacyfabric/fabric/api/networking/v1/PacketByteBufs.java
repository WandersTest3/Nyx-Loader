package net.legacyfabric.fabric.api.networking.v1;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.class_1967;

public final class PacketByteBufs {

    private PacketByteBufs() {
    }

    public static class_1967 empty() {
        return new class_1967(Unpooled.EMPTY_BUFFER);
    }

    public static class_1967 create() {
        return new class_1967(Unpooled.buffer());
    }

    public static class_1967 readBytes(ByteBuf buf, int length) {
        return new class_1967(buf.readBytes(length));
    }

    public static class_1967 readSlice(ByteBuf buf, int length) {
        return new class_1967(buf.readSlice(length));
    }

    public static class_1967 copy(ByteBuf buf) {
        return new class_1967(buf.copy());
    }

    public static class_1967 copy(ByteBuf buf, int index, int length) {
        return new class_1967(buf.copy(index, length));
    }

    public static class_1967 slice(ByteBuf buf) {
        return new class_1967(buf.slice());
    }

    public static class_1967 slice(ByteBuf buf, int index, int length) {
        return new class_1967(buf.slice(index, length));
    }

    public static class_1967 duplicate(ByteBuf buf) {
        return new class_1967(buf.duplicate());
    }
}
