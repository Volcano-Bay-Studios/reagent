package xyz.volcanobay.reagent.item;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import xyz.volcanobay.empiric.api.oct.OctLevel;
import xyz.volcanobay.empiric.api.part.Workspace;
import xyz.volcanobay.empiric.api.part.PartTool;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.empiric.api.part.Selection;
import xyz.volcanobay.reagent.system.glass.ClosureType;
import xyz.volcanobay.reagent.system.glass.Closures;

import java.util.function.Supplier;
import xyz.volcanobay.reagent.system.glass.sim.VesselBehavior;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;

public class ClosureItem extends Item implements PartTool {

    private final Supplier<ClosureType> closure;

    public ClosureItem(Supplier<ClosureType> closure, Properties properties) {
        super(properties);
        this.closure = closure;
    }

    public ClosureType closure() {
        return closure.get();
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        OctLevel oct = OctLevel.get(level);
        BlockHitResult hit = new BlockHitResult(context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), context.isInside());
        Selection selection = Selection.of(oct, context.getClickedPos(), player, hit);
        if (selection == null || !selection.isBody() && !selection.layer().takesItems() || !Vessel.holds(selection.piece().type)) {
            return InteractionResult.PASS;
        }
        Piece piece = selection.piece();
        if (Closures.sealed(piece.stack)) {
            return InteractionResult.PASS;
        }
        ClosureType closure = closure();
        if (!Closures.fits(piece.type, closure)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.reagent.neck_too_wide"), true);
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            Closures.apply(piece.stack, piece.type, closure);
            VesselBehavior.sealed(level, context.getClickedPos(), piece);
            Workspace.of(oct, context.getClickedPos()).changed(piece);
            level.playSound(null, context.getClickedPos(), closure.place, SoundSource.BLOCKS, 0.6f, 1.4f);
            context.getItemInHand().shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
