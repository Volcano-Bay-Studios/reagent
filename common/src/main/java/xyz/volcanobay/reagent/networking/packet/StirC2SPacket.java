package xyz.volcanobay.reagent.networking.packet;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import xyz.volcanobay.reagent.core.Constants;

import java.util.UUID;

/** @param strength 0 to 1 */
public record StirC2SPacket(BlockPos host, UUID piece, float strength) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<StirC2SPacket> TYPE = new CustomPacketPayload.Type<>(Constants.id("stir"));
    public static final StreamCodec<ByteBuf, StirC2SPacket> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, StirC2SPacket::host,
            UUIDUtil.STREAM_CODEC, StirC2SPacket::piece,
            ByteBufCodecs.FLOAT, StirC2SPacket::strength,
            StirC2SPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
