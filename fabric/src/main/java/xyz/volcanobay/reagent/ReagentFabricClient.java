package xyz.volcanobay.reagent;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import xyz.volcanobay.reagent.client.PlacementTurnSession;
import xyz.volcanobay.reagent.client.ReagentClient;
import xyz.volcanobay.reagent.client.ShiftedTextures;
import xyz.volcanobay.reagent.core.Constants;

public class ReagentFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ReagentClient.init();
        KeyBindingHelper.registerKeyBinding(PlacementTurnSession.KEY);
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public ResourceLocation getFabricId() {
                return Constants.id("shifted_textures");
            }

            @Override
            public void onResourceManagerReload(ResourceManager manager) {
                ShiftedTextures.clear();
            }
        });
    }
}
