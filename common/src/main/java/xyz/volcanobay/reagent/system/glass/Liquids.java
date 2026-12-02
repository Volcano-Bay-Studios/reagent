package xyz.volcanobay.reagent.system.glass;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.empiric.api.atmosphere.Volume;
import xyz.volcanobay.empiric.api.atmosphere.module.ItemVolumeModule;
import xyz.volcanobay.empiric.api.atmosphere.volume.ItemVolume;
import xyz.volcanobay.empiric.api.chemistry.Chemical;
import xyz.volcanobay.empiric.api.chemistry.ChemicalComponent;
import xyz.volcanobay.empiric.api.chemistry.ChemicalRegistry;
import xyz.volcanobay.empiric.api.part.PartType;
import xyz.volcanobay.empiric.system.AtmosphereSystem;
import xyz.volcanobay.reagent.system.glass.traits.Filter;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;

import java.util.ArrayList;
import java.util.function.Consumer;

public final class Liquids {

    public static final double ROOM_KELVIN = 293.15;
    public static final int EMPTY_COLOR = 0xcfe8ff;
    public static final ResourceLocation WATER = ResourceLocation.fromNamespaceAndPath("empiric", "water");
    private static final double WATER_DESATURATE = 0.35;
    /** 0 to 1 */
    public static final double SUSPENDED = 0.5;

    private Liquids() {
    }

    public static @Nullable Chemical water() {
        return ChemicalRegistry.getChemical(WATER);
    }

    public static ItemVolume emptyVolume(PartType type) {
        ItemVolume volume = new ItemVolume(holdsMl(type) / 1000.0);
        volume.setTemperature(ROOM_KELVIN);
        return volume;
    }

    public static double holdsMl(PartType type) {
        Filter filter = type.get(ReagentTraits.FILTER);
        return filter != null ? filter.capacityMl : Vessel.capacityMl(type);
    }

    public static void modify(ItemStack stack, PartType type, Consumer<ItemVolume> action) {
        AtmosphereSystem.ITEM_VOLUME.modify(stack, module -> {
            if (module.volume.getVolumeLiters() <= 0) {
                module.volume = emptyVolume(type);
            }
            action.accept(module.volume);
        });
    }

    public static double liquidMl(ItemStack stack) {
        ItemVolumeModule module = AtmosphereSystem.ITEM_VOLUME.get(stack);
        return module == null ? 0 : liquidMl(module.volume);
    }

    public static int color(ItemStack stack) {
        ItemVolumeModule module = AtmosphereSystem.ITEM_VOLUME.get(stack);
        return module == null ? EMPTY_COLOR : color(module.volume);
    }

    public static double liquidMl(Volume volume) {
        double ml = 0;
        for (ChemicalComponent component : new ArrayList<>(volume.getChemicalComponentsList().values())) {
            ml += toMl(component.chemical, component.getAmount(Volume.State.LIQUID));
        }
        return ml;
    }

    public static double freeMlOf(ItemStack stack, PartType type) {
        return Math.max(0, Vessel.capacityMl(type) - liquidMl(stack));
    }

    public static double freeMl(Volume volume, PartType type) {
        return Math.max(0, Vessel.capacityMl(type) - liquidMl(volume));
    }

    /** @return ARGB */
    public static int color(Volume volume) {
        double red = 0;
        double green = 0;
        double blue = 0;
        double total = 0;
        double opacity = 0;
        for (ChemicalComponent component : new ArrayList<>(volume.getChemicalComponentsList().values())) {
            double ml = toMl(component.chemical, component.getAmount(Volume.State.LIQUID));
            if (ml <= 0) {
                continue;
            }
            int color = displayColor(component.chemical);
            red += ml * (color >> 16 & 0xff);
            green += ml * (color >> 8 & 0xff);
            blue += ml * (color & 0xff);
            opacity += ml * component.chemical.getOpacity(Volume.State.LIQUID);
            total += ml;
        }
        if (total <= 0) {
            return EMPTY_COLOR;
        }
        int alpha = (int) Math.max(1, Math.min(255, Math.round(opacity / total * 1000) * 255 / 1000));
        return alpha << 24 | (int) Math.round(red / total) << 16 | (int) Math.round(green / total) << 8 | (int) Math.round(blue / total);
    }

    public static int displayColor(Chemical chemical) {
        int color = chemical.getColor();
        if (chemical != water()) {
            return color;
        }
        int red = color >> 16 & 0xff;
        int green = color >> 8 & 0xff;
        int blue = color & 0xff;
        double grey = red * 0.299 + green * 0.587 + blue * 0.114;
        red = (int) Math.round(red + (grey - red) * WATER_DESATURATE);
        green = (int) Math.round(green + (grey - green) * WATER_DESATURATE);
        blue = (int) Math.round(blue + (grey - blue) * WATER_DESATURATE);
        return red << 16 | green << 8 | blue;
    }

    public static void addLiquid(Volume volume, Chemical chemical, double ml) {
        volume.addChemical(chemical, toMoles(chemical, ml), Volume.State.LIQUID);
    }

    public static double pour(Volume from, Volume to, double ml) {
        double total = liquidMl(from);
        if (total <= 0 || ml <= 0) {
            return 0;
        }
        double moved = Math.min(ml, total);
        double share = moved / total;
        for (ChemicalComponent component : new ArrayList<>(from.getChemicalComponentsList().values())) {
            double amount = component.getAmount(Volume.State.LIQUID);
            if (amount > 0) {
                from.transferChemical(component.chemical, to, amount * share, Volume.State.LIQUID);
            }
        }
        return moved;
    }

    public static double pour(Volume from, Volume to, double ml, @Nullable Volume residue) {
        double total = liquidMl(from);
        double moved = pour(from, to, ml);
        if (moved <= 0) {
            return 0;
        }
        double share = moved / total * SUSPENDED;
        for (ChemicalComponent component : new ArrayList<>(from.getChemicalComponentsList().values())) {
            double amount = component.getAmount(Volume.State.SOLID);
            if (amount > 0) {
                from.transferChemical(component.chemical, residue != null ? residue : to, amount * share, Volume.State.SOLID);
            }
        }
        return moved;
    }

    public static String describe(double ml, PartType type) {
        return String.format("%.0f/%.0f mL", ml, Vessel.capacityMl(type));
    }

    private static double density(Chemical chemical) {
        double density = chemical.getDensityLiquid();
        return density > 0 ? density : 1;
    }

    public static double toMl(Chemical chemical, double moles) {
        return moles * chemical.getMolecularWeight() / density(chemical);
    }

    private static double toMoles(Chemical chemical, double ml) {
        return ml * density(chemical) / chemical.getMolecularWeight();
    }
}
