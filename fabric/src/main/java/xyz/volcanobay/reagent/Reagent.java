package xyz.volcanobay.reagent;

import net.fabricmc.api.ModInitializer;

public class Reagent implements ModInitializer {

    @Override
    public void onInitialize() {
        ReagentCommon.init();
    }
}
