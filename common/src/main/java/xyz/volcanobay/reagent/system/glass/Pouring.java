package xyz.volcanobay.reagent.system.glass;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.empiric.api.oct.OctGetter;
import xyz.volcanobay.empiric.api.oct.OctLevel;
import xyz.volcanobay.empiric.api.part.Workspace;
import xyz.volcanobay.empiric.api.part.PartItem;
import xyz.volcanobay.empiric.api.part.PartType;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.empiric.api.part.Selection;
import xyz.volcanobay.reagent.system.glass.traits.Filter;
import xyz.volcanobay.reagent.system.glass.traits.Funnel;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;

import java.util.UUID;

public final class Pouring {

    private static final double[] NICE_STEPS = {0.1, 0.2, 0.5, 1, 2, 5, 10, 20, 25, 50, 100};
    private static final double REACH_SQR = 8 * 8;

    private Pouring() {
    }

    public static boolean canPourWith(PartType held, Piece piece) {
        return Vessel.holds(held) && Vessel.holds(piece.type);
    }

    public static boolean open(ItemStack held, Piece piece) {
        return !Closures.sealed(held) && !Closures.sealed(piece.stack);
    }

    public static @Nullable Piece receiver(Workspace workspace, Piece piece) {
        return piece.type.has(ReagentTraits.FUNNEL) ? Funnel.host(workspace, piece) : piece;
    }

    public static boolean needsFunnel(PartType held, Workspace workspace, Piece piece) {
        Vessel vessel = Vessel.of(held);
        return vessel != null && vessel.pourThroughFunnel && Funnel.on(workspace, piece) == null;
    }

    public static @Nullable Piece target(OctGetter oct, BlockPos pos, Player player, PartType held, BlockHitResult hit) {
        Selection selection = Selection.of(oct, pos, player, hit);
        if (selection == null || !selection.isBody() && !selection.layer().takesItems()) {
            return null;
        }
        Workspace workspace = Workspace.of(oct, pos);
        Piece vessel = receiver(workspace, selection.piece());
        return vessel != null && canPourWith(held, vessel) && !needsFunnel(held, workspace, vessel) ? vessel : null;
    }

    public static double step(PartType type) {
        double wanted = Vessel.capacityMl(type) / 10;
        double best = NICE_STEPS[0];
        for (double step : NICE_STEPS) {
            if (Math.abs(Math.log(step / wanted)) < Math.abs(Math.log(best / wanted))) {
                best = step;
            }
        }
        return best;
    }

    /** @param ml Positive pours from the held vessel, negative draws from the placed one */
    public static double transfer(ServerPlayer player, BlockPos host, UUID pieceId, InteractionHand hand, double ml) {
        return transfer(player, host, pieceId, hand, ml, true);
    }

    public static double transfer(ServerPlayer player, BlockPos host, UUID pieceId, InteractionHand hand, double ml, boolean report) {
        if (!Double.isFinite(ml) || ml == 0) {
            return 0;
        }
        ItemStack held = player.getItemInHand(hand);
        Level level = player.level();
        if (!(held.getItem() instanceof PartItem item) || !Vessel.holds(item.type()) || !level.isLoaded(host)
                || player.distanceToSqr(Vec3.atCenterOf(host)) > REACH_SQR) {
            return 0;
        }
        PartType heldType = item.type();
        boolean draw = ml < 0;
        if (draw && !Vessel.of(heldType).canDraw) {
            return 0;
        }
        Workspace workspace = Workspace.of(OctLevel.get(level), host);
        Piece piece = workspace.find(pieceId);
        if (piece == null || !Vessel.holds(piece.type)) {
            return 0;
        }
        if (!open(held, piece)) {
            player.displayClientMessage(Component.translatable("message.reagent.sealed"), true);
            return 0;
        }
        if (!draw && needsFunnel(heldType, workspace, piece)) {
            player.displayClientMessage(Component.translatable("message.reagent.needs_funnel"), true);
            return 0;
        }
        ItemStack source = draw ? piece.stack : held;
        ItemStack target = draw ? held : piece.stack;
        PartType sourceType = draw ? piece.type : heldType;
        PartType targetType = draw ? heldType : piece.type;

        double[] moved = new double[1];
        double[] now = new double[1];
        Piece filter = draw ? null : Filter.catching(workspace, piece);
        Liquids.modify(target, targetType, to -> Liquids.modify(source, sourceType, from -> {
            double amount = Math.min(Math.abs(ml), Liquids.freeMl(to, targetType));
            if (filter != null) {
                Liquids.modify(filter.stack, filter.type, residue -> moved[0] = Liquids.pour(from, to, amount, residue));
            } else {
                moved[0] = draw ? Liquids.pour(from, to, amount) : Liquids.pour(from, to, amount, null);
            }
            now[0] = Liquids.liquidMl(to);
        }));
        if (moved[0] > 0) {
            workspace.changed(piece);
            if (filter != null) {
                workspace.changed(filter);
            }
        }
        if (!report) {
            return moved[0];
        }
        if (moved[0] > 0) {
            player.displayClientMessage(Component.translatable("message.reagent.moved", String.format("%.1f", moved[0]), Liquids.describe(now[0], targetType)), true);
        } else {
            player.displayClientMessage(Component.translatable(draw ? "message.reagent.nothing_to_draw" : "message.reagent.nothing_to_pour"), true);
        }
        return moved[0];
    }
}
