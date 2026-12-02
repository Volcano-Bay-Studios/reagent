package xyz.volcanobay.reagent.system.glass.traits;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.empiric.api.part.PartOctEntity;
import xyz.volcanobay.empiric.api.part.PartTicker;
import xyz.volcanobay.empiric.api.part.PartType;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.reagent.system.glass.ReagentTraits;
import xyz.volcanobay.reagent.system.glass.render.InteriorProfile;
import xyz.volcanobay.reagent.system.glass.sim.VesselBehavior;

import java.util.Set;

public final class Vessel implements PartTicker {

    public static final class Mouth {
        public static final Mouth WIDE = new Mouth(40, 40, 0.05);
        public static final Mouth NARROW = new Mouth(20, 10, 0.01);
        public static final Mouth BROAD = new Mouth(60, 60, 0.5);
        public static final Mouth DROPPER = new Mouth(4, 10, 0.01);

        /** In mL per second */
        public final double pourMlPerSecond;
        /** In 1/s */
        public final double exchangeFlow;
        /** In 1/s */
        public final double exchangeDiffusion;

        public Mouth(double pourMlPerSecond, double exchangeFlow, double exchangeDiffusion) {
            this.pourMlPerSecond = pourMlPerSecond;
            this.exchangeFlow = exchangeFlow;
            this.exchangeDiffusion = exchangeDiffusion;
        }
    }

    /** In piece pixels */
    public final InteriorProfile profile;
    /** In millilitres */
    public final double capacityMl;
    public final Mouth mouth;
    public final Set<ResourceLocation> closures;
    public final boolean canDraw;
    public final boolean pourThroughFunnel;

    public Vessel(InteriorProfile profile, double capacityMl, Mouth mouth, Set<ResourceLocation> closures, boolean canDraw, boolean pourThroughFunnel) {
        this.profile = profile;
        this.capacityMl = capacityMl;
        this.mouth = mouth;
        this.closures = Set.copyOf(closures);
        this.canDraw = canDraw;
        this.pourThroughFunnel = pourThroughFunnel;
    }

    public static @Nullable Vessel of(@Nullable PartType type) {
        return type == null ? null : type.get(ReagentTraits.VESSEL);
    }

    public static boolean holds(@Nullable PartType type) {
        return of(type) != null;
    }

    public static double capacityMl(@Nullable PartType type) {
        Vessel vessel = of(type);
        return vessel == null ? 0 : vessel.capacityMl;
    }

    public static @Nullable InteriorProfile profile(@Nullable PartType type) {
        Vessel vessel = of(type);
        return vessel == null ? null : vessel.profile;
    }

    @Override
    public void tick(PartOctEntity entity, Piece piece) {
        VesselBehavior.tick(entity, piece);
    }
}
