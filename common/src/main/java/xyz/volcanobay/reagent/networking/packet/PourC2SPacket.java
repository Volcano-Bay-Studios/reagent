package xyz.volcanobay.reagent.networking.packet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import io.netty.buffer.ByteBuf;
import xyz.volcanobay.reagent.core.Constants;

import java.util.UUID;

/** @param ml In mL, negative draws from the placed vessel */
public record PourC2SPacket(BlockPos host, UUID piece, boolean offHand, double ml) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<PourC2SPacket> TYPE = new CustomPacketPayload.Type<>(Constants.id("pour"));
    public static final StreamCodec<ByteBuf, PourC2SPacket> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, PourC2SPacket::host,
            UUIDUtil.STREAM_CODEC, PourC2SPacket::piece,
            ByteBufCodecs.BOOL, PourC2SPacket::offHand,
            ByteBufCodecs.DOUBLE, PourC2SPacket::ml,
            PourC2SPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
