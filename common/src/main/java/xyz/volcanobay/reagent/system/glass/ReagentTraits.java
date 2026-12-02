package xyz.volcanobay.reagent.system.glass;

import xyz.volcanobay.empiric.api.part.TraitKey;
import xyz.volcanobay.empiric.core.registry.Register;
import xyz.volcanobay.reagent.core.Constants;
import xyz.volcanobay.reagent.system.glass.traits.EquipmentTooltip;
import xyz.volcanobay.reagent.system.glass.traits.Filter;
import xyz.volcanobay.reagent.system.glass.traits.Funnel;
import xyz.volcanobay.reagent.system.glass.traits.HeaterSpec;
import xyz.volcanobay.reagent.system.glass.traits.ItemHolder;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;

public final class ReagentTraits {

    @Register("vessel")
    public static final TraitKey<Vessel> VESSEL = new TraitKey<>(Constants.id("vessel"), Vessel.class);
    @Register("funnel")
    public static final TraitKey<Funnel> FUNNEL = new TraitKey<>(Constants.id("funnel"), Funnel.class);
    @Register("filter")
    public static final TraitKey<Filter> FILTER = new TraitKey<>(Constants.id("filter"), Filter.class);
    @Register("item_holder")
    public static final TraitKey<ItemHolder> ITEM_HOLDER = new TraitKey<>(Constants.id("item_holder"), ItemHolder.class);
    @Register("heater")
    public static final TraitKey<HeaterSpec> HEATER = new TraitKey<>(Constants.id("heater"), HeaterSpec.class);
    @Register("tooltip")
    public static final TraitKey<EquipmentTooltip> TOOLTIP = new TraitKey<>(Constants.id("tooltip"), EquipmentTooltip.class);

    private ReagentTraits() {
    }
}
