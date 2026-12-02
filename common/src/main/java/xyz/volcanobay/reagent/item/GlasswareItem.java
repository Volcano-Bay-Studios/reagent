package xyz.volcanobay.reagent.item;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import xyz.volcanobay.empiric.api.chemistry.Chemical;
import xyz.volcanobay.empiric.api.oct.OctLevel;
import xyz.volcanobay.empiric.api.part.PartItem;
import xyz.volcanobay.empiric.api.part.PartType;
import xyz.volcanobay.reagent.system.glass.Closures;
import xyz.volcanobay.reagent.system.glass.Liquids;
import xyz.volcanobay.reagent.system.glass.PlacementTurns;
import xyz.volcanobay.reagent.system.glass.Pouring;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;

import java.util.function.Supplier;

public class GlasswareItem extends PartItem {

    private static final double CAULDRON_LEVEL_ML = 333;

    public GlasswareItem(Supplier<PartType> type, Properties properties) {
        super(type, properties);
    }

    @Override
    public float placementTurn(Player player, ItemStack stack) {
        return PlacementTurns.of(player);
    }

    @Override
    public boolean showsPlacement(Level level, Player player, BlockHitResult hit) {
        return super.showsPlacement(level, player, hit)
                && (player.isShiftKeyDown() || Pouring.target(OctLevel.get(level), hit.getBlockPos(), player, type(), hit) == null);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        BlockState clickedState = level.getBlockState(clicked);
        if (Vessel.holds(type()) && clickedState.is(Blocks.WATER_CAULDRON)) {
            return fillFromCauldron(level, clicked, clickedState, context.getItemInHand()) ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
        }
        return super.useOn(context);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!Vessel.holds(type()) || Closures.sealed(stack)) {
            return InteractionResultHolder.pass(stack);
        }
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() == HitResult.Type.BLOCK && level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)
                && fill(stack, Liquids.freeMlOf(stack, type())) > 0) {
            level.playSound(player, hit.getBlockPos(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 0.6f, 1.2f);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    private boolean fillFromCauldron(Level level, BlockPos pos, BlockState state, ItemStack stack) {
        if (Closures.sealed(stack) || fill(stack, Math.min(CAULDRON_LEVEL_ML, Liquids.freeMlOf(stack, type()))) <= 0) {
            return false;
        }
        if (!level.isClientSide) {
            LayeredCauldronBlock.lowerFillLevel(state, level, pos);
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.6f, 1.0f);
        }
        return true;
    }

    private double fill(ItemStack stack, double ml) {
        Chemical water = Liquids.water();
        if (water == null || ml <= 0.01) {
            return 0;
        }
        Liquids.modify(stack, type(), volume -> Liquids.addLiquid(volume, water, ml));
        return ml;
    }
}
