package xyz.volcanobay.reagent.networking.packet;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import xyz.volcanobay.reagent.core.Constants;

import java.util.UUID;

/** @param setpointC In °C, or {@link #TOGGLE} to turn the heater on or off */
public record SetpointC2SPacket(BlockPos host, UUID piece, int setpointC) implements CustomPacketPayload {

    public static final int TOGGLE = -1;
    public static final CustomPacketPayload.Type<SetpointC2SPacket> TYPE = new CustomPacketPayload.Type<>(Constants.id("setpoint"));
    public static final StreamCodec<ByteBuf, SetpointC2SPacket> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SetpointC2SPacket::host,
            UUIDUtil.STREAM_CODEC, SetpointC2SPacket::piece,
            ByteBufCodecs.VAR_INT, SetpointC2SPacket::setpointC,
            SetpointC2SPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
