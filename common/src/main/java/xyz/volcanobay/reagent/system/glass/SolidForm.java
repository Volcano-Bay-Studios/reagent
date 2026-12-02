package xyz.volcanobay.reagent.system.glass;

import net.minecraft.resources.ResourceLocation;

public final class SolidForm {

    public final ResourceLocation id;
    public final double scoopMoles;

    public SolidForm(ResourceLocation id, double scoopMoles) {
        this.id = id;
        this.scoopMoles = scoopMoles;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof SolidForm form && form.id.equals(id);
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
