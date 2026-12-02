package xyz.volcanobay.reagent.system.glass.sim;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.empiric.api.oct.OctLevel;
import xyz.volcanobay.empiric.api.oct.OctPos;
import xyz.volcanobay.empiric.api.part.Workspace;
import xyz.volcanobay.empiric.api.part.PartContext;
import xyz.volcanobay.empiric.api.part.Parts;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.empiric.api.part.trait.Controls;
import xyz.volcanobay.empiric.system.TemperatureSystem;
import xyz.volcanobay.reagent.system.glass.traits.HeaterSpec;
import xyz.volcanobay.reagent.system.glass.ReagentTraits;
import xyz.volcanobay.reagent.core.ReagentComponents;
import xyz.volcanobay.reagent.core.ReagentComponents.Heater;

import java.util.UUID;

public final class HeaterBehavior {

    private static final double REACH_SQR = 8 * 8;

    public static Grab clientDial = (context, control, toggles) -> {
    };

    private HeaterBehavior() {
    }

    public static Heater settings(ItemStack stack) {
        return stack.getOrDefault(ReagentComponents.HEATER, Heater.DEFAULT);
    }

    public static void tick(Level level, BlockPos pos, Piece piece) {
        HeaterSpec spec = piece.type.get(ReagentTraits.HEATER);
        Heater heater = settings(piece.stack);
        if (spec == null || !heater.on()) {
            return;
        }
        int target = heater.setpointC() * 10;
        AABB top = new AABB(piece.x, piece.maxY() - 1, piece.z, piece.maxX(), piece.maxY(), piece.maxZ());
        for (BlockPos block : Parts.blocksOf(pos, top)) {
            for (int cell : Parts.cells(Parts.local(pos, block, top))) {
                OctPos oct = new OctPos(block, cell);
                int now = TemperatureSystem.get(level, oct);
                if (now < target) {
                    TemperatureSystem.set(level, oct, Math.min(target, now + spec.tenthsPerTick));
                }
            }
        }
    }

    public static InteractionResult toggle(PartContext context, Controls.Control control) {
        if (context.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        flip(context.player(), context.level(), context.pos(), context.piece());
        return InteractionResult.CONSUME;
    }

    public static InteractionResult dial(PartContext context, Controls.Control control) {
        return grab(context, control, false);
    }

    public static InteractionResult knob(PartContext context, Controls.Control control) {
        return grab(context, control, true);
    }

    private static InteractionResult grab(PartContext context, Controls.Control control, boolean toggles) {
        if (context.isClientSide()) {
            clientDial.grab(context, control, toggles);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.CONSUME;
    }

    /**
     * @param along 0 to 1 along the dial's range
     */
    public static int setpointAt(HeaterSpec spec, double along) {
        double c = Mth.clamp(along, 0, 1) * spec.maxC;
        return Mth.clamp((int) Math.round(c / spec.stepC) * spec.stepC, 0, spec.maxC);
    }

    private static @Nullable Piece reachable(ServerPlayer player, BlockPos host, UUID pieceId) {
        Level level = player.level();
        if (!level.isLoaded(host) || player.distanceToSqr(Vec3.atCenterOf(host)) > REACH_SQR) {
            return null;
        }
        Piece piece = Workspace.of(OctLevel.get(level), host).find(pieceId);
        return piece != null && piece.type.get(ReagentTraits.HEATER) != null ? piece : null;
    }

    public static void toggleAt(ServerPlayer player, BlockPos host, UUID pieceId) {
        Piece piece = reachable(player, host, pieceId);
        if (piece != null) {
            flip(player, player.level(), host, piece);
        }
    }

    private static void flip(Player player, Level level, BlockPos pos, Piece piece) {
        Heater heater = settings(piece.stack);
        Heater changed = new Heater(!heater.on(), heater.setpointC());
        set(level, pos, piece, changed);
        level.playSound(null, pos, changed.on() ? SoundEvents.STONE_BUTTON_CLICK_ON : SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 0.4f, 1.4f);
        player.displayClientMessage(describe(changed), true);
    }

    public static void setSetpoint(ServerPlayer player, BlockPos host, UUID pieceId, int setpointC) {
        Piece piece = reachable(player, host, pieceId);
        if (piece == null) {
            return;
        }
        Level level = player.level();
        HeaterSpec spec = piece.type.get(ReagentTraits.HEATER);
        Heater heater = settings(piece.stack);
        int setpoint = setpointAt(spec, setpointC / (double) spec.maxC);
        if (setpoint == heater.setpointC()) {
            return;
        }
        Heater changed = new Heater(heater.on(), setpoint);
        set(level, host, piece, changed);
        level.playSound(null, host, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.1f, 1.8f);
    }

    public static void set(Level level, BlockPos pos, Piece piece, Heater heater) {
        piece.stack.set(ReagentComponents.HEATER, heater);
        Workspace.of(OctLevel.get(level), pos).changed(piece);
    }

    @FunctionalInterface
    public interface Grab {
        void grab(PartContext context, Controls.Control control, boolean toggles);
    }

    public static Component describe(Heater heater) {
        return Component.translatable(heater.on() ? "message.reagent.hot_plate.on" : "message.reagent.hot_plate.off", heater.setpointC());
    }
}
