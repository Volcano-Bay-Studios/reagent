package xyz.volcanobay.reagent.system.glass;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import xyz.volcanobay.empiric.api.oct.OctLevel;
import xyz.volcanobay.empiric.api.part.Workspace;
import xyz.volcanobay.empiric.api.part.PartType;
import xyz.volcanobay.empiric.api.part.Parts;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.reagent.system.glass.traits.ItemHolder;
import xyz.volcanobay.reagent.system.glass.traits.ItemHolder.ItemSpot;

import java.util.ArrayList;
import java.util.List;

public final class Contents {

    private Contents() {
    }

    public static List<ItemStack> items(ItemStack vessel) {
        List<ItemStack> items = new ArrayList<>();
        vessel.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItems().forEach(items::add);
        return items;
    }

    public static boolean fits(ItemStack vessel, PartType type, ItemStack held) {
        ItemHolder holder = type.get(ReagentTraits.ITEM_HOLDER);
        return holder != null && ItemSizes.fits(holder, items(vessel), held);
    }

    public static boolean canInsert(Level level, BlockPos pos, Piece piece, ItemStack item) {
        ItemHolder holder = piece.type.get(ReagentTraits.ITEM_HOLDER);
        if (holder == null || item.isEmpty() || Closures.sealed(piece.stack) || !fits(piece.stack, piece.type, item)) {
            return false;
        }
        if (!holder.onTop) {
            return true;
        }
        ItemSize size = ItemSizes.classify(item);
        int before = 0;
        for (ItemSpot spot : ItemHolder.spots(piece)) {
            if (spot.size == size) {
                before++;
            }
        }
        AABB box = piece.toBlock(ItemHolder.slotBox(piece, size, before));
        return Parts.roomFor(level, pos, box) && !Workspace.of(OctLevel.get(level), pos).blocked(box, piece.id);
    }

    public static boolean insert(ItemStack vessel, PartType type, ItemStack held) {
        if (!fits(vessel, type, held)) {
            return false;
        }
        List<ItemStack> items = items(vessel);
        items.add(held.copyWithCount(1));
        set(vessel, items);
        return true;
    }

    public static ItemStack remove(ItemStack vessel, int index) {
        List<ItemStack> items = items(vessel);
        if (index < 0 || index >= items.size()) {
            return ItemStack.EMPTY;
        }
        ItemStack removed = items.remove(index);
        set(vessel, items);
        return removed;
    }

    public static ItemStack removeLast(ItemStack vessel) {
        return remove(vessel, items(vessel).size() - 1);
    }

    public static void set(ItemStack vessel, List<ItemStack> items) {
        if (items.isEmpty()) {
            vessel.remove(DataComponents.CONTAINER);
        } else {
            vessel.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
        }
    }
}
