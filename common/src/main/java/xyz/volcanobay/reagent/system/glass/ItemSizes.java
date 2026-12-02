package xyz.volcanobay.reagent.system.glass;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.empiric.api.part.PartItem;
import xyz.volcanobay.reagent.core.Constants;
import xyz.volcanobay.reagent.system.glass.traits.ItemHolder;

import java.util.ArrayList;
import java.util.List;

public final class ItemSizes {

    private static final List<ItemSize> SIZES = new ArrayList<>();

    public static final TagKey<Item> TOO_LARGE = TagKey.create(Registries.ITEM, Constants.id("too_large"));

    public static final ItemSize LARGE = register(new ItemSize(Constants.id("large"), 4, stack -> stack.getItem() instanceof BlockItem,
            (width, top, depth, index) -> new AABB(width / 2 - 3, top, depth / 2 - 3, width / 2 + 3, top + 6, depth / 2 + 3)));
    public static final ItemSize SMALL = register(new ItemSize(Constants.id("small"), 1, stack -> true, (width, top, depth, index) -> {
        double cx = ((index % 2) + 0.5) * width / 2;
        double cz = ((index / 2 % 2) + 0.5) * depth / 2;
        return new AABB(cx - 2, top, cz - 2, cx + 2, top + 1, cz + 2);
    }));

    private ItemSizes() {
    }

    public static synchronized ItemSize register(ItemSize size) {
        SIZES.add(size);
        return size;
    }

    public static synchronized @Nullable ItemSize get(ResourceLocation id) {
        for (ItemSize size : SIZES) {
            if (size.id.equals(id)) {
                return size;
            }
        }
        return null;
    }

    public static synchronized @Nullable ItemSize classify(ItemStack stack) {
        if (stack.isEmpty() || stack.is(TOO_LARGE) || stack.getItem() instanceof PartItem || stack.getItem() instanceof SpawnEggItem) {
            return null;
        }
        for (ItemSize size : SIZES) {
            if (stack.is(size.tag)) {
                return size;
            }
        }
        for (ItemSize size : SIZES) {
            if (size.fallback.test(stack)) {
                return size;
            }
        }
        return null;
    }

    public static int used(List<ItemStack> items) {
        int units = 0;
        for (ItemStack item : items) {
            ItemSize size = classify(item);
            units += size == null ? 1 : Math.max(1, size.units);
        }
        return units;
    }

    public static boolean fits(ItemHolder holder, List<ItemStack> items, ItemStack item) {
        ItemSize size = classify(item);
        if (size == null || !holder.sizes.contains(size.id)) {
            return false;
        }
        return used(items) + size.units <= holder.units;
    }
}
