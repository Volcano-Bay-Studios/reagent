package xyz.volcanobay.reagent.networking.packet;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import xyz.volcanobay.reagent.core.Constants;

public record TurnC2SPacket(float degrees) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<TurnC2SPacket> TYPE = new CustomPacketPayload.Type<>(Constants.id("turn"));
    public static final StreamCodec<ByteBuf, TurnC2SPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, TurnC2SPacket::degrees,
            TurnC2SPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
