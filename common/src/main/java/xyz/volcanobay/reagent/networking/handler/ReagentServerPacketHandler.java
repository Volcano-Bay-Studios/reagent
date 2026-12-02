package xyz.volcanobay.reagent.networking.handler;

import foundry.veil.api.network.handler.ServerPacketContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import xyz.volcanobay.reagent.item.StirStickItem;
import xyz.volcanobay.reagent.networking.packet.PourC2SPacket;
import xyz.volcanobay.reagent.networking.packet.SetpointC2SPacket;
import xyz.volcanobay.reagent.networking.packet.StirC2SPacket;
import xyz.volcanobay.reagent.networking.packet.TurnC2SPacket;
import xyz.volcanobay.reagent.system.glass.PlacementTurns;
import xyz.volcanobay.reagent.system.glass.Pouring;
import xyz.volcanobay.reagent.system.glass.sim.HeaterBehavior;

public final class ReagentServerPacketHandler {

    private ReagentServerPacketHandler() {
    }

    public static void handlePour(PourC2SPacket packet, ServerPacketContext context) {
        ServerPlayer player = context.player();
        if (player == null) {
            return;
        }
        InteractionHand hand = packet.offHand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        onServer(player, () -> Pouring.transfer(player, packet.host(), packet.piece(), hand, packet.ml(), false));
    }

    public static void handleStir(StirC2SPacket packet, ServerPacketContext context) {
        ServerPlayer player = context.player();
        if (player == null) {
            return;
        }
        onServer(player, () -> StirStickItem.stir(player, packet.host(), packet.piece(), packet.strength()));
    }

    public static void handleSetpoint(SetpointC2SPacket packet, ServerPacketContext context) {
        ServerPlayer player = context.player();
        if (player == null) {
            return;
        }
        onServer(player, () -> {
            if (packet.setpointC() == SetpointC2SPacket.TOGGLE) {
                HeaterBehavior.toggleAt(player, packet.host(), packet.piece());
            } else {
                HeaterBehavior.setSetpoint(player, packet.host(), packet.piece(), packet.setpointC());
            }
        });
    }

    public static void handleTurn(TurnC2SPacket packet, ServerPacketContext context) {
        ServerPlayer player = context.player();
        if (player == null) {
            return;
        }
        PlacementTurns.set(player, packet.degrees());
    }

    private static void onServer(ServerPlayer player, Runnable task) {
        if (player.server.isSameThread()) {
            task.run();
        } else {
            player.server.execute(task);
        }
    }
}
