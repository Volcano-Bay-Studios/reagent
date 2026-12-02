package xyz.volcanobay.reagent.mixin.client;

import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.volcanobay.reagent.client.DialSession;
import xyz.volcanobay.reagent.client.PlacementTurnSession;
import xyz.volcanobay.reagent.client.PourSession;
import xyz.volcanobay.reagent.client.StirSession;

@Mixin(MouseHandler.class)
public class MouseHandlerMixin {

    @Redirect(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void reagent$turn(LocalPlayer player, double yaw, double pitch) {
        if (DialSession.turn(yaw, pitch)) {
            return;
        }
        double turnYaw = PourSession.locked() ? 0 : StirSession.steer(yaw);
        player.turn(turnYaw, StirSession.steerPitch(PourSession.steer(pitch)));
    }

    @Redirect(method = "onScroll", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;swapPaint(D)V"))
    private void reagent$scroll(Inventory inventory, double direction) {
        if (!PlacementTurnSession.scroll((int) Math.signum(direction))) {
            inventory.swapPaint(direction);
        }
    }
}
