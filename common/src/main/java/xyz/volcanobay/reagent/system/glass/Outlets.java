package xyz.volcanobay.reagent.system.glass;

import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.empiric.api.atmosphere.Volume;
import xyz.volcanobay.empiric.api.atmosphere.module.ItemVolumeModule;
import xyz.volcanobay.empiric.api.part.PartTraits;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.empiric.api.part.Workspace;
import xyz.volcanobay.empiric.system.AtmosphereSystem;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;

public final class Outlets {

    /** In pixels */
    public static final double REACH = 9;
    private static final double FLOW_MOLES = 1.0E-4;
    private static final double FLOW_KELVIN = 5;

    private Outlets() {
    }

    public static @Nullable Piece receiver(Workspace workspace, Piece source) {
        Piece best = null;
        double bestDistance = REACH * REACH;
        double sx = source.x + source.width() / 2.0;
        double sz = source.z + source.depth() / 2.0;
        for (Piece piece : workspace.pieces()) {
            if (piece.id.equals(source.id) || !Vessel.holds(piece.type) || piece.type.has(PartTraits.HANDHELD) || Closures.sealed(piece.stack)
                    || piece.maxY() > source.maxY() + 2) {
                continue;
            }
            double dx = piece.x + piece.width() / 2.0 - sx;
            double dz = piece.z + piece.depth() / 2.0 - sz;
            double distance = dx * dx + dz * dz;
            if (distance <= bestDistance) {
                best = piece;
                bestDistance = distance;
            }
        }
        return best;
    }

    public static boolean flowing(Piece source, Piece receiver) {
        ItemVolumeModule from = AtmosphereSystem.ITEM_VOLUME.get(source.stack);
        ItemVolumeModule to = AtmosphereSystem.ITEM_VOLUME.get(receiver.stack);
        return from != null && from.volume.getStateTotal(Volume.State.GAS) > FLOW_MOLES
                && (to == null || from.volume.getTemperature() > to.volume.getTemperature() + FLOW_KELVIN);
    }
}
