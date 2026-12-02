package xyz.volcanobay.reagent.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.volcanobay.reagent.client.renderer.ChemicalSolidRenderer;
import xyz.volcanobay.reagent.client.renderer.GlasswareItemRenderer;
import xyz.volcanobay.reagent.client.renderer.GlasswareRenderer;
import xyz.volcanobay.reagent.client.StirSession;
import xyz.volcanobay.reagent.item.ChemicalSolidItem;
import xyz.volcanobay.reagent.item.ClosureItem;
import xyz.volcanobay.reagent.item.StirStickItem;
import xyz.volcanobay.reagent.core.ReagentModels;
import xyz.volcanobay.reagent.item.GlasswareItem;

@Mixin(ItemRenderer.class)
public class ItemRendererMixin {

    @Inject(method = "render(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/client/resources/model/BakedModel;)V",
            at = @At("HEAD"), cancellable = true)
    private void reagent$renderGlassware(ItemStack stack, ItemDisplayContext context, boolean leftHand, PoseStack pose, MultiBufferSource buffers,
                                         int light, int overlay, BakedModel model, CallbackInfo ci) {
        if (stack.getItem() instanceof GlasswareItem item) {
            GlasswareItemRenderer.render(stack, item.type(), context, leftHand, pose, light, overlay);
            ci.cancel();
        } else if (stack.getItem() instanceof ClosureItem closure && closure.closure().model() != null) {
            GlasswareItemRenderer.renderModel(closure.closure().model(), GlasswareRenderer.size(closure.closure().model()), context, leftHand, pose, light, overlay);
            ci.cancel();
        } else if (stack.getItem() instanceof ChemicalSolidItem && ChemicalSolidRenderer.render(stack, context, leftHand, pose, buffers, light, overlay, model)) {
            ci.cancel();
        } else if (stack.getItem() instanceof StirStickItem) {
            GlasswareItemRenderer.renderModel(ReagentModels.STIR_STICK.get(), StirSession.rodSize(), context, leftHand, pose, light, overlay);
            ci.cancel();
        }
    }
}
