package xyz.volcanobay.reagent;

import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import xyz.volcanobay.reagent.client.PlacementTurnSession;
import xyz.volcanobay.reagent.client.ShiftedTextures;

final class ReagentNeoForgeClient {

    private ReagentNeoForgeClient() {
    }

    static void init(IEventBus modEventBus) {
        modEventBus.addListener((RegisterClientReloadListenersEvent event) ->
                event.registerReloadListener((ResourceManagerReloadListener) manager -> ShiftedTextures.clear()));
        modEventBus.addListener((RegisterKeyMappingsEvent event) -> event.register(PlacementTurnSession.KEY));
    }
}
