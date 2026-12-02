package xyz.volcanobay.reagent.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import xyz.volcanobay.empiric.api.model.EmpiricModel;
import xyz.volcanobay.empiric.api.model.RenderOrder;
import xyz.volcanobay.empiric.api.part.PartTraits;
import xyz.volcanobay.empiric.api.part.PartType;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.empiric.api.part.client.PartRendering;
import xyz.volcanobay.empiric.api.part.client.PieceRenderer;
import xyz.volcanobay.empiric.api.registry.PieceRendererFor;
import xyz.volcanobay.reagent.client.LiquidLevels;
import xyz.volcanobay.reagent.client.StirSession;
import xyz.volcanobay.reagent.system.glass.ClosureType;
import xyz.volcanobay.reagent.system.glass.Closures;
import xyz.volcanobay.reagent.system.glass.Liquids;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;
import xyz.volcanobay.reagent.system.glass.render.InteriorProfile;
import xyz.volcanobay.reagent.system.glass.render.ModelBoxes;

import java.util.HashMap;
import java.util.Map;

@PieceRendererFor("reagent:vessel")
public class GlasswareRenderer implements PieceRenderer {

    private static final float CLOSURE_OVERHANG = 0.12f;
    private static final Map<EmpiricModel, Vector3f> SIZES = new HashMap<>();

    @Override
    public void render(Piece piece, PoseStack pose, int light, int overlay, boolean placed) {
        double actual = Liquids.liquidMl(piece.stack);
        if (!placed) {
            render(piece.type, actual, Liquids.color(piece.stack), Closures.get(piece.stack), pose, light, overlay, LiquidRenderer.UPRIGHT, EmpiricModel.NO_TINT,
                    LiquidLevels.motion(piece.id, 0));
            return;
        }
        double ml = LiquidLevels.shown(piece.id, actual);
        int color = LiquidLevels.color(piece.id, piece.stack, actual);
        StirSession.render(piece, pose, light);
        ClosureType closure = Closures.get(piece.stack);
        render(piece.type, ml, color, closure, pose, light, overlay, LiquidRenderer.UPRIGHT, EmpiricModel.NO_TINT,
                LiquidLevels.motion(piece.id, StirSession.strength(piece)));
        if (closure != null && closure.outlet) {
            TubeRenderer.render(piece, pose, light);
        }
    }

    public static void render(PartType type, double ml, int color, @Nullable ClosureType closure, PoseStack pose, int light, int overlay,
                              Quaternionfc worldToVessel, int tint, LiquidRenderer.Motion motion) {
        EmpiricModel model = type.model();
        if (model == null) {
            return;
        }
        pose.pushPose();
        PartRendering.shrink(pose, type);
        if (closure != null && closure.model() != null) {
            closure(type, closure.model(), pose, light, overlay, tint, false);
        }
        if (type.has(PartTraits.OPAQUE)) {
            PartRendering.toModel(pose, type);
            model.render(pose, light, overlay, tint);
        } else {
            Vector3f centre = PartRendering.centre(type, pose);
            if (Vessel.holds(type) && ml > 0.01) {
                LiquidRenderer.queue(type, ml, color, pose.last().pose(), worldToVessel, light, centre, motion);
            }
            PartRendering.toModel(pose, type);
            model.render(pose, light, overlay, tint, new RenderOrder(centre, PartRendering.LAYER_BACK, RenderOrder.Cull.BACK_FACES_ONLY));
            model.render(pose, light, overlay, tint, new RenderOrder(centre, PartRendering.LAYER_FRONT, RenderOrder.Cull.FRONT_FACES_ONLY));
        }
        pose.popPose();
    }

    /**
     * @param pose At the vessel's minimum corner
     */
    public static void closure(PartType type, EmpiricModel closure, PoseStack pose, int light, int overlay, int tint, boolean now) {
        InteriorProfile profile = Vessel.profile(type);
        if (profile == null) {
            return;
        }
        Vector3f size = size(closure);
        float across = profile.mouthHalf() * 2 + CLOSURE_OVERHANG;
        pose.pushPose();
        pose.translate((type.width() - across) / 32f, (profile.top() - size.y / 2) / 16f, (type.depth() - across) / 32f);
        pose.scale(across / size.x, 1, across / size.z);
        if (now) {
            closure.renderNow(pose, light, overlay, tint);
        } else {
            closure.render(pose, light, overlay, tint);
        }
        pose.popPose();
    }

    /**
     * @return Width, height and depth in pixels
     */
    public static Vector3f size(EmpiricModel model) {
        return SIZES.computeIfAbsent(model, key -> {
            String path = key.file().getPath();
            AABB size = ModelBoxes.bounds(path.substring(path.lastIndexOf('/') + 1));
            return size != null && size.getXsize() > 0 && size.getYsize() > 0 && size.getZsize() > 0
                    ? new Vector3f((float) size.getXsize(), (float) size.getYsize(), (float) size.getZsize()) : new Vector3f(2, 1, 2);
        });
    }
}
