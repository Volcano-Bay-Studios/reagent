package xyz.volcanobay.reagent;

import xyz.volcanobay.reagent.core.Constants;
import xyz.volcanobay.reagent.networking.ReagentMessages;
import xyz.volcanobay.reagent.system.glass.VesselState;

public final class ReagentCommon {

    private ReagentCommon() {
    }

    public static void init() {
        Constants.LOG.info("Reagent is initializing.");
        VesselState.bootstrap();
        ReagentMessages.init();
    }
}
