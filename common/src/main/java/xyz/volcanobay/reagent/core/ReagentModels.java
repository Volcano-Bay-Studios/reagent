package xyz.volcanobay.reagent.core;

import xyz.volcanobay.empiric.api.model.EmpiricModel;
import xyz.volcanobay.empiric.core.registry.Ref;
import xyz.volcanobay.empiric.core.registry.Register;

public final class ReagentModels {

    @Register("block/chemistry/liquid")
    public static final Ref<EmpiricModel> LIQUID = Ref.create();

    @Register("block/chemistry/cork")
    public static final Ref<EmpiricModel> CORK = Ref.create();

    @Register("block/chemistry/stir_stick")
    public static final Ref<EmpiricModel> STIR_STICK = Ref.create();

    private ReagentModels() {
    }
}
