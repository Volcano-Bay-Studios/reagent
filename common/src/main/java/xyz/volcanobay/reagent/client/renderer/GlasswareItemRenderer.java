package xyz.volcanobay.reagent.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3fc;
import xyz.volcanobay.empiric.api.model.RenderOrder;
import xyz.volcanobay.empiric.api.model.EmpiricModel;
import xyz.volcanobay.empiric.api.part.PartTraits;
import xyz.volcanobay.empiric.api.part.PartType;
import xyz.volcanobay.empiric.api.part.client.PartRendering;
import xyz.volcanobay.reagent.system.glass.ClosureType;
import xyz.volcanobay.reagent.system.glass.Closures;
import xyz.volcanobay.reagent.system.glass.Liquids;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;

public final class GlasswareItemRenderer {

    private static final float BRIGHTNESS = 0.78f;

    private GlasswareItemRenderer() {
    }

    public static void render(ItemStack stack, PartType type, ItemDisplayContext context, boolean leftHand, PoseStack pose, int light, int overlay) {
        EmpiricModel model = type.model();
        if (model == null) {
            return;
        }
        pose.pushPose();
        place(context, leftHand, pose, type.width(), type.height(), type.depth());
        int tint = tint();
        ClosureType closure = Closures.get(stack);
        if (closure != null && closure.model() != null) {
            GlasswareRenderer.closure(type, closure.model(), pose, light, overlay, tint, true);
        }
        if (type.has(PartTraits.OPAQUE)) {
            PartRendering.toModel(pose, type);
            model.renderNow(pose, light, overlay, tint);
        } else {
            pose.pushPose();
            PartRendering.toModel(pose, type);
            model.renderNow(pose, light, overlay, tint, RenderOrder.Cull.BACK_FACES_ONLY);
            pose.popPose();
            if (Vessel.holds(type)) {
                LiquidRenderer.drawNow(type, Liquids.liquidMl(stack), dim(Liquids.color(stack)), pose.last().pose(), light);
            }
            PartRendering.toModel(pose, type);
            model.renderNow(pose, light, overlay, tint, RenderOrder.Cull.FRONT_FACES_ONLY);
        }
        pose.popPose();
    }

    /**
     * @param size Width, height and depth in pixels
     */
    public static void renderModel(EmpiricModel model, Vector3fc size, ItemDisplayContext context, boolean leftHand, PoseStack pose, int light, int overlay) {
        pose.pushPose();
        place(context, leftHand, pose, size.x(), size.y(), size.z());
        model.renderNow(pose, light, overlay, tint());
        pose.popPose();
    }

    private static int tint() {
        int grey = (int) (255 * BRIGHTNESS);
        return 0xFF000000 | grey << 16 | grey << 8 | grey;
    }

    private static void place(ItemDisplayContext context, boolean leftHand, PoseStack pose, float sizeX, float sizeY, float sizeZ) {
        float width = sizeX / 16f;
        float height = sizeY / 16f;
        float depth = sizeZ / 16f;
        float largest = Math.max(width, Math.max(height, depth));
        float side = leftHand ? -1 : 1;
        switch (context) {
            case GUI -> {
                pose.mulPose(Axis.XP.rotationDegrees(30));
                pose.mulPose(Axis.YP.rotationDegrees(225));
                scale(pose, fit(largest, 0.7f));
            }
            case GROUND -> scale(pose, fit(largest, 0.45f));
            case FIXED -> {
                pose.mulPose(Axis.YP.rotationDegrees(180));
                scale(pose, fit(largest, 0.7f));
            }
            case THIRD_PERSON_LEFT_HAND, THIRD_PERSON_RIGHT_HAND -> scale(pose, held(largest));
            case FIRST_PERSON_LEFT_HAND, FIRST_PERSON_RIGHT_HAND -> {
                pose.mulPose(Axis.YP.rotationDegrees(30 * side));
                scale(pose, held(largest));
            }
            default -> scale(pose, fit(largest, 0.9f));
        }
        pose.translate(-width / 2, -height / 2, -depth / 2);
    }

    private static float fit(float largest, float size) {
        return Math.min(3f, size / largest);
    }

    private static float held(float largest) {
        return Mth.clamp(0.45f / largest, 0.6f, 1.6f);
    }

    private static int dim(int color) {
        int red = (int) ((color >> 16 & 0xff) * BRIGHTNESS);
        int green = (int) ((color >> 8 & 0xff) * BRIGHTNESS);
        int blue = (int) ((color & 0xff) * BRIGHTNESS);
        return color & 0xff000000 | red << 16 | green << 8 | blue;
    }

    private static void scale(PoseStack pose, float scale) {
        pose.scale(scale, scale, scale);
    }
}
