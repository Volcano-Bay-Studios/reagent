package xyz.volcanobay.reagent.item;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.empiric.api.oct.OctGetter;
import xyz.volcanobay.empiric.api.oct.OctLevel;
import xyz.volcanobay.empiric.api.part.Workspace;
import xyz.volcanobay.empiric.api.part.PartTool;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.empiric.api.part.Selection;
import xyz.volcanobay.reagent.system.glass.Closures;
import xyz.volcanobay.reagent.system.glass.Liquids;
import xyz.volcanobay.reagent.system.glass.Pouring;
import xyz.volcanobay.reagent.system.glass.VesselState;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;

import java.util.UUID;

public class StirStickItem extends Item implements PartTool {

    private static final double REACH_SQR = 8 * 8;

    public StirStickItem(Properties properties) {
        super(properties);
    }

    public static boolean stirrable(Piece piece) {
        return Vessel.holds(piece.type) && !Closures.sealed(piece.stack) && Liquids.liquidMl(piece.stack) > 0.01;
    }

    public static @Nullable Piece target(OctGetter oct, BlockPos pos, Player player, BlockHitResult hit) {
        Selection selection = Selection.of(oct, pos, player, hit);
        if (selection == null || !selection.isBody() && !selection.layer().takesItems()) {
            return null;
        }
        Piece vessel = Pouring.receiver(Workspace.of(oct, pos), selection.piece());
        return vessel != null && stirrable(vessel) ? vessel : null;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockHitResult hit = new BlockHitResult(context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), context.isInside());
        return target(OctLevel.get(level), context.getClickedPos(), player, hit) != null ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    /** @param strength 0 to 1 */
    public static void stir(ServerPlayer player, BlockPos host, UUID pieceId, float strength) {
        Level level = player.level();
        if (!Float.isFinite(strength) || !(player.getMainHandItem().getItem() instanceof StirStickItem) || !level.isLoaded(host)
                || player.distanceToSqr(Vec3.atCenterOf(host)) > REACH_SQR) {
            return;
        }
        Piece piece = Workspace.of(OctLevel.get(level), host).find(pieceId);
        if (piece == null || !stirrable(piece)) {
            return;
        }
        float amount = Mth.clamp(strength, 0, 1);
        VesselState.of(piece).stir = amount;
        if (level.random.nextFloat() < amount * 0.6f) {
            level.playSound(null, host, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.08f + 0.15f * amount, 1.3f + level.random.nextFloat() * 0.4f);
        }
    }
}
