package xyz.volcanobay.reagent.system.glass;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.function.Predicate;

public final class ItemSize {

    public final ResourceLocation id;
    public final int units;
    public final TagKey<Item> tag;
    public final Predicate<ItemStack> fallback;
    public final Slot slot;

    public ItemSize(ResourceLocation id, int units, TagKey<Item> tag, Predicate<ItemStack> fallback, Slot slot) {
        this.id = id;
        this.units = units;
        this.tag = tag;
        this.fallback = fallback;
        this.slot = slot;
    }

    public ItemSize(ResourceLocation id, int units, Predicate<ItemStack> fallback, Slot slot) {
        this(id, units, TagKey.create(Registries.ITEM, id.withSuffix("_items")), fallback, slot);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ItemSize size && size.id.equals(id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return id.toString();
    }

    @FunctionalInterface
    public interface Slot {
        /** In the holder's own pixels */
        AABB box(double width, double top, double depth, int index);
    }
}
