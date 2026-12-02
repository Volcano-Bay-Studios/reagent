package xyz.volcanobay.reagent.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomModelData;
import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.empiric.api.chemistry.Chemical;
import xyz.volcanobay.empiric.api.chemistry.ChemicalRegistry;
import xyz.volcanobay.reagent.core.ReagentComponents;
import xyz.volcanobay.reagent.core.ReagentComponents.Solid;
import xyz.volcanobay.reagent.core.ReagentItems;
import xyz.volcanobay.reagent.system.glass.SolidForm;
import xyz.volcanobay.reagent.system.glass.SolidForms;

import java.util.List;
import java.util.Locale;

public class ChemicalSolidItem extends Item {

    public ChemicalSolidItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(Chemical chemical, double moles, SolidForm form) {
        ItemStack stack = new ItemStack(ReagentItems.CHEMICAL_SOLID.get());
        stack.set(ReagentComponents.SOLID, new Solid(chemical.getName(), moles, form.id.getPath()));
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(SolidForms.index(form)));
        return stack;
    }

    public static @Nullable Solid solid(ItemStack stack) {
        return stack.get(ReagentComponents.SOLID);
    }

    public static @Nullable Chemical chemical(Solid solid) {
        return ChemicalRegistry.getChemical(solid.chemical());
    }

    private static Component chemicalName(String id) {
        String path = id.substring(id.indexOf(':') + 1).replace('_', ' ');
        String pretty = path.substring(0, 1).toUpperCase(Locale.ROOT) + path.substring(1);
        return Component.translatableWithFallback("chemical." + id.replace(':', '.'), pretty);
    }

    @Override
    public Component getName(ItemStack stack) {
        Solid solid = solid(stack);
        if (solid == null) {
            return super.getName(stack);
        }
        return Component.translatable("item.reagent.chemical_solid", chemicalName(solid.chemical()), Component.translatable("form.reagent." + solid.form()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Solid solid = solid(stack);
        if (solid != null) {
            tooltip.add(Component.translatable("tooltip.reagent.solid_moles", String.format("%.3f", solid.moles())));
        }
    }
}
