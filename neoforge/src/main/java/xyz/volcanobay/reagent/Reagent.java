package xyz.volcanobay.reagent;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import xyz.volcanobay.reagent.client.ReagentClient;
import xyz.volcanobay.reagent.core.Constants;
import xyz.volcanobay.reagent.gametest.ReagentTests;

@Mod(Constants.MOD_ID)
public class Reagent {

    public Reagent(IEventBus modEventBus) {
        ReagentCommon.init();
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ReagentClient.init();
            ReagentNeoForgeClient.init(modEventBus);
        }
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(ReagentTests.class));
    }
}
