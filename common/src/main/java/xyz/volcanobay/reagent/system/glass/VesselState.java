package xyz.volcanobay.reagent.system.glass;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.empiric.api.atmosphere.volume.ItemVolume;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.empiric.api.part.PieceRuntime;
import xyz.volcanobay.reagent.core.Constants;

public final class VesselState {

    public static final PieceRuntime.State<VesselState> KEY = new PieceRuntime.State<>(Constants.id("vessel"), VesselState::new);

    public static final int BOILING = flag("boiling");
    public static final int STIRRING = flag("stirring");
    public static final int STRAINED = flag("strained");
    public static final int PRESSURISED = flag("pressurised");
    public static final int VACUUM = flag("vacuum");

    /** 0 to 1 */
    public float stir;
    public long lastSync;
    public double syncedMl = -1;
    public double syncedKelvin;
    public double syncedMoles;
    /** In mL */
    public double stepMl = -1;
    public int syncedColor = -1;
    public @Nullable ItemVolume tube;

    public static VesselState of(Piece piece) {
        return piece.runtime.get(KEY);
    }

    private static int flag(String name) {
        ResourceLocation id = Constants.id(name);
        return PieceRuntime.flag(id);
    }

    public static void bootstrap() {
    }
}
