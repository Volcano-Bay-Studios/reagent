package xyz.volcanobay.reagent.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import xyz.volcanobay.empiric.api.chemistry.Chemical;
import xyz.volcanobay.reagent.client.ShiftedTextures;
import xyz.volcanobay.reagent.core.Constants;
import xyz.volcanobay.reagent.item.ChemicalSolidItem;
import xyz.volcanobay.reagent.core.ReagentComponents.Solid;

public final class ChemicalSolidRenderer {

    private static final float HALF_THICKNESS = 1 / 32f;

    private ChemicalSolidRenderer() {
    }

    public static boolean render(ItemStack stack, ItemDisplayContext context, boolean leftHand, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay, BakedModel model) {
        Solid solid = ChemicalSolidItem.solid(stack);
        Chemical chemical = solid == null ? null : ChemicalSolidItem.chemical(solid);
        if (chemical == null) {
            return false;
        }
        ResourceLocation texture = ShiftedTextures.get(Constants.id("item/chemical_solid_" + solid.form()), chemical.getColor());
        if (texture == null) {
            return false;
        }
        pose.pushPose();
        model.getTransforms().getTransform(context).apply(leftHand, pose);
        pose.translate(-0.5f, -0.5f, -0.5f);
        VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        PoseStack.Pose last = pose.last();
        face(consumer, last, 0.5f + HALF_THICKNESS, 1, light, overlay);
        face(consumer, last, 0.5f - HALF_THICKNESS, -1, light, overlay);
        pose.popPose();
        return true;
    }

    private static void face(VertexConsumer consumer, PoseStack.Pose pose, float z, float normal, int light, int overlay) {
        for (int corner = 0; corner < 4; corner++) {
            int index = normal > 0 ? corner : 3 - corner;
            float x = index == 1 || index == 2 ? 1 : 0;
            float y = index >= 2 ? 1 : 0;
            consumer.addVertex(pose, x, y, z).setColor(-1).setUv(x, 1 - y).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, normal);
        }
    }
}
