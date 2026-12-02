package xyz.volcanobay.reagent.system.glass.traits;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import xyz.volcanobay.empiric.api.part.HitLayer;
import xyz.volcanobay.empiric.api.part.PartContext;
import xyz.volcanobay.empiric.api.part.Parts;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.reagent.system.glass.Contents;
import xyz.volcanobay.reagent.system.glass.ItemSize;
import xyz.volcanobay.reagent.system.glass.ItemSizes;
import xyz.volcanobay.reagent.system.glass.ReagentTraits;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ItemHolder implements HitLayer {

    /** In {@link ItemSize#units} */
    public final int units;
    public final Set<ResourceLocation> sizes;
    public final boolean onTop;

    public ItemHolder(int units, Set<ResourceLocation> sizes, boolean onTop) {
        this.units = units;
        this.sizes = Set.copyOf(sizes);
        this.onTop = onTop;
    }

    public static final class ItemSpot {
        public final int index;
        public final ItemStack item;
        public final ItemSize size;
        /** In block pixels */
        public final AABB box;

        public ItemSpot(int index, ItemStack item, ItemSize size, AABB box) {
            this.index = index;
            this.item = item;
            this.size = size;
            this.box = box;
        }
    }

    public static List<ItemSpot> spots(Piece piece) {
        ItemHolder holder = piece.type.get(ReagentTraits.ITEM_HOLDER);
        if (holder == null || !holder.onTop) {
            return List.of();
        }
        List<ItemSpot> spots = new ArrayList<>();
        List<ItemStack> items = Contents.items(piece.stack);
        Map<ItemSize, Integer> counts = new HashMap<>();
        for (int i = 0; i < items.size(); i++) {
            ItemSize size = ItemSizes.classify(items.get(i));
            if (size == null) {
                continue;
            }
            int index = counts.merge(size, 1, Integer::sum) - 1;
            spots.add(new ItemSpot(i, items.get(i), size, piece.toBlock(slotBox(piece, size, index))));
        }
        return spots;
    }

    /** @return In piece pixels */
    public static AABB slotBox(Piece piece, ItemSize size, int index) {
        return size.slot.box(piece.type.width(), piece.type.height(), piece.type.depth(), index);
    }

    @Override
    public List<AABB> boxes(Piece piece) {
        if (!onTop) {
            return List.of();
        }
        List<AABB> boxes = new ArrayList<>();
        for (ItemSpot spot : spots(piece)) {
            boxes.add(spot.box);
        }
        return boxes;
    }

    @Override
    public double bias() {
        return 0.02;
    }

    @Override
    public boolean occupies() {
        return true;
    }

    @Override
    public InteractionResult use(PartContext context) {
        List<ItemSpot> spots = spots(context.piece());
        int index = context.selection().index();
        if (index < 0 || index >= spots.size()) {
            return InteractionResult.PASS;
        }
        if (!context.isClientSide()) {
            Piece piece = context.piece();
            ItemStack item = Contents.remove(piece.stack, spots.get(index).index);
            context.workspace().changed(piece);
            Parts.reconcile(context.level(), context.pos(), piece.box().expandTowards(0, 16, 0));
            context.player().setItemInHand(context.hand(), item);
            context.level().playSound(null, context.pos(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.3f, 1.4f);
        }
        return InteractionResult.sidedSuccess(context.isClientSide());
    }
}
