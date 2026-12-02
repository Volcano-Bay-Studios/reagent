package xyz.volcanobay.reagent.system.glass;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.empiric.api.atmosphere.Volume;
import xyz.volcanobay.empiric.api.atmosphere.module.ItemVolumeModule;
import xyz.volcanobay.empiric.api.chemistry.Chemical;
import xyz.volcanobay.empiric.api.chemistry.ChemicalComposition;
import xyz.volcanobay.empiric.api.chemistry.ChemicalComponent;
import xyz.volcanobay.empiric.api.chemistry.ChemicalRegistry;
import xyz.volcanobay.empiric.api.chemistry.ChemicalSolidForm;
import xyz.volcanobay.empiric.api.part.PartType;
import xyz.volcanobay.empiric.system.AtmosphereSystem;
import xyz.volcanobay.reagent.core.ReagentComponents.Solid;
import xyz.volcanobay.reagent.item.ChemicalSolidItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class Solids {

    private static final double EPSILON = 1.0E-9;

    private Solids() {
    }

    private record Part(Chemical chemical, double moles, @Nullable Volume.State state) {
    }

    public static boolean isChemical(ItemStack stack) {
        return !parts(stack).isEmpty();
    }

    private static List<Part> parts(ItemStack stack) {
        List<Part> parts = new ArrayList<>();
        Solid solid = ChemicalSolidItem.solid(stack);
        if (solid != null) {
            Chemical chemical = ChemicalSolidItem.chemical(solid);
            if (chemical != null && solid.moles() > 0) {
                parts.add(new Part(chemical, solid.moles(), Volume.State.SOLID));
            }
            return parts;
        }
        ChemicalSolidForm bound = ChemicalRegistry.solidFormOf(stack);
        if (bound != null) {
            Chemical chemical = ChemicalRegistry.getChemical(bound.getChemical());
            if (chemical != null) {
                parts.add(new Part(chemical, bound.getMoles(), Volume.State.SOLID));
            }
            return parts;
        }
        ChemicalComposition composition = ChemicalRegistry.compositionOf(stack);
        if (composition != null) {
            for (Map.Entry<String, Float> entry : composition.getChemicals().entrySet()) {
                Chemical chemical = ChemicalRegistry.getChemical(entry.getKey());
                if (chemical != null && entry.getValue() > 0) {
                    parts.add(new Part(chemical, entry.getValue(), composition.getState()));
                }
            }
        }
        return parts;
    }

    public static boolean insert(ItemStack vessel, PartType type, ItemStack held) {
        List<Part> parts = parts(held);
        if (parts.isEmpty()) {
            return false;
        }
        boolean[] added = new boolean[1];
        Liquids.modify(vessel, type, volume -> {
            double celsius = volume.getTemperature() - 273.15;
            double atm = volume.getGasPressure() / 101325;
            double liquid = 0;
            for (Part part : parts) {
                Volume.State state = part.state() != null ? part.state() : part.chemical().phaseAt(celsius, atm);
                if (state == Volume.State.LIQUID) {
                    liquid += Liquids.toMl(part.chemical(), part.moles());
                }
            }
            if (liquid > Liquids.freeMl(volume, type) + 1.0E-6) {
                return;
            }
            for (Part part : parts) {
                Volume.State state = part.state() != null ? part.state() : part.chemical().phaseAt(celsius, atm);
                volume.addChemical(part.chemical(), part.moles(), state);
            }
            added[0] = true;
        });
        return added[0];
    }

    public static boolean hasSolid(ItemStack vessel) {
        return largest(vessel) != null;
    }

    private static @Nullable Chemical largest(ItemStack vessel) {
        ItemVolumeModule module = AtmosphereSystem.ITEM_VOLUME.get(vessel);
        if (module == null) {
            return null;
        }
        Chemical best = null;
        double bestMl = 0;
        for (ChemicalComponent component : new ArrayList<>(module.volume.getChemicalComponentsList().values())) {
            double moles = component.getAmount(Volume.State.SOLID);
            double ml = Liquids.toMl(component.chemical, moles);
            if (moles > EPSILON && ml > bestMl) {
                best = component.chemical;
                bestMl = ml;
            }
        }
        return best;
    }

    public static ItemStack scoop(ItemStack vessel, PartType type) {
        Chemical chemical = largest(vessel);
        if (chemical == null) {
            return ItemStack.EMPTY;
        }
        ItemStack[] result = {ItemStack.EMPTY};
        Liquids.modify(vessel, type, volume -> {
            double solid = volume.getChemicalAmount(chemical, Volume.State.SOLID);
            ChemicalSolidForm bound = ChemicalRegistry.solidFormOf(chemical);
            if (bound != null) {
                int count = (int) Math.min(64, Math.floor((solid + EPSILON) / bound.getMoles()));
                if (count > 0) {
                    volume.addChemical(chemical, -count * bound.getMoles(), Volume.State.SOLID);
                    result[0] = bound.stack(count);
                    return;
                }
            }
            SolidForm form = SolidForms.named(chemical.getSolidForm());
            double moles = Math.min(form.scoopMoles, solid);
            volume.addChemical(chemical, -moles, Volume.State.SOLID);
            result[0] = ChemicalSolidItem.of(chemical, moles, form);
        });
        return result[0];
    }
}
