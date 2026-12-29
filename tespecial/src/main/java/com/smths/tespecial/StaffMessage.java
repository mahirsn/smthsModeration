package com.smths.tespecial;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import java.nio.charset.StandardCharsets;

record StaffMessage(String data) implements CustomPacketPayload {
    static final Type<StaffMessage> ID = new Type<>(Identifier.fromNamespaceAndPath("tesmp","staff"));
    static final StreamCodec<FriendlyByteBuf, StaffMessage> CODEC = CustomPacketPayload.codec(
        (packet,buf) -> buf.writeBytes(packet.data.getBytes(StandardCharsets.UTF_8)),
        buf -> {
            int size = buf.readableBytes();
            if (size > 1024) {
                buf.skipBytes(size);
                return new StaffMessage("");
            }
            return new StaffMessage(buf.readCharSequence(size, StandardCharsets.UTF_8).toString());
        });

    @Override public Type<StaffMessage> type() { return ID; }
    @Override public String toString() { return "TeSMP staff message"; }
}
