package xyz.volcanobay.reagent.client;

import foundry.veil.api.event.VeilRenderLevelStageEvent;
import foundry.veil.platform.VeilEventPlatform;
import xyz.volcanobay.reagent.system.glass.sim.HeaterBehavior;

public final class ReagentClient {

    private ReagentClient() {
    }

    public static void init() {
        HeaterBehavior.clientDial = DialSession::grab;
        VeilEventPlatform.INSTANCE.onVeilRenderLevelStage((stage, levelRenderer, bufferSource, matrixStack, frustumMatrix, projectionMatrix, renderTick, deltaTracker, camera, frustum) -> {
            if (stage == VeilRenderLevelStageEvent.Stage.AFTER_ENTITIES) {
                PourSession.frame(camera.getPosition());
                StirSession.frame();
                DialSession.frame();
            }
        });
    }
}
