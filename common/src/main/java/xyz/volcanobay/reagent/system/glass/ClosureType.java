package xyz.volcanobay.reagent.system.glass;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.empiric.api.model.EmpiricModel;

import java.util.function.Supplier;

public final class ClosureType {

    public final ResourceLocation id;
    /** Gauge kPa */
    public final double maxKpa;
    /** Gauge kPa, negative infinity if a vacuum never pulls it in */
    public final double minKpa;
    public final double maxC;
    public final @Nullable Supplier<? extends Item> item;
    public final SoundEvent place;
    public final SoundEvent remove;
    public final SoundEvent giveWay;
    public final boolean outlet;
    private final @Nullable Supplier<EmpiricModel> model;

    public ClosureType(ResourceLocation id, double maxKpa, double minKpa, double maxC, @Nullable Supplier<? extends Item> item,
                       @Nullable Supplier<EmpiricModel> model, SoundEvent place, SoundEvent remove, SoundEvent giveWay, boolean outlet) {
        this.id = id;
        this.maxKpa = maxKpa;
        this.minKpa = minKpa;
        this.maxC = maxC;
        this.item = item;
        this.model = model;
        this.place = place;
        this.remove = remove;
        this.giveWay = giveWay;
        this.outlet = outlet;
    }

    public @Nullable EmpiricModel model() {
        return model == null ? null : model.get();
    }

    public boolean fails(double gaugeKpa, double celsius) {
        return gaugeKpa > maxKpa || gaugeKpa < minKpa || celsius > maxC;
    }

    public double strain(double gaugeKpa, double celsius) {
        double vacuum = Double.isInfinite(minKpa) ? 0 : gaugeKpa / minKpa;
        return Math.max(Math.max(gaugeKpa / maxKpa, vacuum), celsius / maxC);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ClosureType closure && closure.id.equals(id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return id.toString();
    }
}
