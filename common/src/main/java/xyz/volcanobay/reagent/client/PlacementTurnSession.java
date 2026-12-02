package xyz.volcanobay.reagent.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import xyz.volcanobay.empiric.api.network.PacketTarget;
import xyz.volcanobay.empiric.api.part.PartTraits;
import xyz.volcanobay.reagent.item.GlasswareItem;
import xyz.volcanobay.reagent.networking.packet.TurnC2SPacket;
import xyz.volcanobay.reagent.system.glass.PlacementTurns;

public final class PlacementTurnSession {

    public static final KeyMapping KEY = new KeyMapping("key.reagent.turn", InputConstants.KEY_LALT, "key.categories.reagent");

    private PlacementTurnSession() {
    }

    /**
     * @return Whether the scroll turned the held part
     */
    public static boolean scroll(int steps) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || steps == 0 || !KEY.isDown()) {
            return false;
        }
        if (!(player.getMainHandItem().getItem() instanceof GlasswareItem item) || !item.type().has(PartTraits.ROTATABLE)) {
            return false;
        }
        PlacementTurns.clientTurn = PlacementTurns.snap(PlacementTurns.clientTurn + steps * PlacementTurns.STEP_DEGREES);
        PacketTarget.server().send(new TurnC2SPacket(PlacementTurns.clientTurn));
        return true;
    }
}
