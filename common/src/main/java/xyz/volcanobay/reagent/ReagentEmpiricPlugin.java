package xyz.volcanobay.reagent;

import xyz.volcanobay.empiric.api.EmpiricEntrypoint;
import xyz.volcanobay.empiric.core.module.ModuleSystem;
import xyz.volcanobay.empiric.core.plugin.EmpiricPlugin;
import xyz.volcanobay.empiric.system.AtmosphereSystem;
import xyz.volcanobay.empiric.system.TemperatureSystem;
import xyz.volcanobay.reagent.core.Constants;

@EmpiricEntrypoint
public final class ReagentEmpiricPlugin implements EmpiricPlugin {

    @Override
    public void registerModules(ModuleSystem modules) {
        AtmosphereSystem.subscribe(Constants.MOD_ID);
        TemperatureSystem.subscribe(Constants.MOD_ID);
    }
}
