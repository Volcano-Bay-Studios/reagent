package xyz.volcanobay.reagent.system.glass;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.empiric.api.part.PartContext;
import xyz.volcanobay.empiric.api.part.PartInteraction;
import xyz.volcanobay.empiric.api.part.PartItem;
import xyz.volcanobay.empiric.api.part.Parts;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.empiric.api.registry.InteractionPriority;
import xyz.volcanobay.empiric.core.registry.Register;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;

public final class ReagentInteractions {

    @Register("pour")
    @InteractionPriority(200)
    public static final PartInteraction POUR = new PartInteraction() {
        @Override
        public @Nullable ItemInteractionResult useItemOn(PartContext context) {
            return pour(context);
        }
    };

    @Register("insert")
    @InteractionPriority(100)
    public static final PartInteraction INSERT = new PartInteraction() {
        @Override
        public @Nullable ItemInteractionResult useItemOn(PartContext context) {
            return insert(context);
        }

        @Override
        public @Nullable InteractionResult useWithoutItem(PartContext context) {
            InteractionResult result = takeOff(context);
            return result != null ? result : scoop(context);
        }
    };

    private ReagentInteractions() {
    }

    private static @Nullable ItemInteractionResult pour(PartContext context) {
        if (!(context.stack().getItem() instanceof PartItem held)) {
            return null;
        }
        Piece vessel = Pouring.receiver(context.workspace(), context.piece());
        if (context.hand() != InteractionHand.MAIN_HAND || vessel == null || !Pouring.canPourWith(held.type(), vessel)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!context.isClientSide() && (Closures.sealed(context.stack()) || Closures.sealed(vessel.stack))) {
            context.player().displayClientMessage(Component.translatable("message.reagent.sealed"), true);
        } else if (!context.isClientSide() && Pouring.needsFunnel(held.type(), context.workspace(), vessel)) {
            context.player().displayClientMessage(Component.translatable("message.reagent.needs_funnel"), true);
        }
        return ItemInteractionResult.CONSUME;
    }

    private static @Nullable ItemInteractionResult insert(PartContext context) {
        Piece piece = context.piece();
        ItemStack stack = context.stack();
        if (Solids.isChemical(stack)) {
            return Vessel.holds(piece.type) && !Closures.sealed(piece.stack) ? addChemicals(context) : null;
        }
        if (!Contents.canInsert(context.level(), context.pos(), piece, stack)) {
            return null;
        }
        if (!context.isClientSide()) {
            Contents.insert(piece.stack, piece.type, stack);
            if (!context.player().isCreative()) {
                stack.shrink(1);
            }
            context.workspace().changed(piece);
            Parts.reconcile(context.level(), context.pos(), piece.bodyBox());
            context.level().playSound(null, context.pos(), piece.type.cell().defaultBlockState().getSoundType().getHitSound(), SoundSource.BLOCKS, 0.5f, 1.4f);
        }
        return ItemInteractionResult.sidedSuccess(context.isClientSide());
    }

    private static @Nullable ItemInteractionResult addChemicals(PartContext context) {
        Piece piece = context.piece();
        ItemStack stack = context.stack();
        if (context.isClientSide()) {
            return ItemInteractionResult.SUCCESS;
        }
        if (!Solids.insert(piece.stack, piece.type, stack)) {
            context.player().displayClientMessage(Component.translatable("message.reagent.no_room"), true);
            return ItemInteractionResult.CONSUME;
        }
        if (!context.player().isCreative()) {
            stack.shrink(1);
        }
        context.workspace().changed(piece);
        context.level().playSound(null, context.pos(), piece.type.cell().defaultBlockState().getSoundType().getHitSound(), SoundSource.BLOCKS, 0.5f, 1.2f);
        return ItemInteractionResult.CONSUME;
    }

    private static @Nullable InteractionResult scoop(PartContext context) {
        Piece piece = context.piece();
        if (context.player().isShiftKeyDown() || context.hand() != InteractionHand.MAIN_HAND || !Vessel.holds(piece.type) && !piece.type.has(ReagentTraits.FILTER)
                || Closures.sealed(piece.stack) || !Solids.hasSolid(piece.stack)) {
            return null;
        }
        if (!context.isClientSide()) {
            ItemStack scooped = Solids.scoop(piece.stack, piece.type);
            if (scooped.isEmpty()) {
                context.player().displayClientMessage(Component.translatable("message.reagent.nothing_to_scoop"), true);
                return InteractionResult.CONSUME;
            }
            context.player().setItemInHand(InteractionHand.MAIN_HAND, scooped);
            context.workspace().changed(piece);
            context.level().playSound(null, context.pos(), piece.type.cell().defaultBlockState().getSoundType().getHitSound(), SoundSource.PLAYERS, 0.5f, 1.5f);
        }
        return InteractionResult.sidedSuccess(context.isClientSide());
    }

    private static @Nullable InteractionResult takeOff(PartContext context) {
        if (!context.player().isShiftKeyDown()) {
            return null;
        }
        Piece piece = context.piece();
        ClosureType closure = Closures.get(piece.stack);
        if (closure != null) {
            if (!context.isClientSide()) {
                Closures.remove(piece.stack);
                context.workspace().changed(piece);
                if (closure.item != null) {
                    context.player().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(closure.item.get()));
                }
                context.level().playSound(null, context.pos(), closure.remove, SoundSource.PLAYERS, 0.6f, 1.6f);
            }
            return InteractionResult.sidedSuccess(context.isClientSide());
        }
        if (!Contents.items(piece.stack).isEmpty()) {
            if (!context.isClientSide()) {
                context.player().setItemInHand(InteractionHand.MAIN_HAND, Contents.removeLast(piece.stack));
                context.workspace().changed(piece);
                Parts.reconcile(context.level(), context.pos(), piece.box().expandTowards(0, 16, 0));
            }
            return InteractionResult.sidedSuccess(context.isClientSide());
        }
        return null;
    }
}
