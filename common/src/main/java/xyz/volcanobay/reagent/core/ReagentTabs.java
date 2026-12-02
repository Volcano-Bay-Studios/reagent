package xyz.volcanobay.reagent.core;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import xyz.volcanobay.empiric.core.registry.Ref;
import xyz.volcanobay.empiric.core.registry.Register;
import xyz.volcanobay.reagent.system.glass.GlasswareTypes;

public final class ReagentTabs {

    @Register("tab")
    public static final Ref<CreativeModeTab> TAB = Ref.of(() -> CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
            .title(Component.translatable("creativemodetab." + Constants.MOD_ID))
            .icon(() -> new ItemStack(ReagentItems.of(GlasswareTypes.BEAKER)))
            .displayItems(ReagentItems::fillTab)
            .build());

    private ReagentTabs() {
    }
}
