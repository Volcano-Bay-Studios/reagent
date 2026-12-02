package xyz.volcanobay.reagent.networking;

import foundry.veil.api.network.VeilPacketManager;
import xyz.volcanobay.reagent.core.Constants;
import xyz.volcanobay.reagent.networking.handler.ReagentServerPacketHandler;
import xyz.volcanobay.reagent.networking.packet.PourC2SPacket;
import xyz.volcanobay.reagent.networking.packet.SetpointC2SPacket;
import xyz.volcanobay.reagent.networking.packet.StirC2SPacket;
import xyz.volcanobay.reagent.networking.packet.TurnC2SPacket;

public final class ReagentMessages {

    private static final String VERSION = "1";

    private ReagentMessages() {
    }

    public static void init() {
        VeilPacketManager manager = VeilPacketManager.create(Constants.MOD_ID, VERSION);
        manager.registerServerbound(PourC2SPacket.TYPE, PourC2SPacket.CODEC, ReagentServerPacketHandler::handlePour);
        manager.registerServerbound(StirC2SPacket.TYPE, StirC2SPacket.CODEC, ReagentServerPacketHandler::handleStir);
        manager.registerServerbound(SetpointC2SPacket.TYPE, SetpointC2SPacket.CODEC, ReagentServerPacketHandler::handleSetpoint);
        manager.registerServerbound(TurnC2SPacket.TYPE, TurnC2SPacket.CODEC, ReagentServerPacketHandler::handleTurn);
    }
}
