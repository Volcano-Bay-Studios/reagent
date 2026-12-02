package xyz.volcanobay.reagent.system.glass.traits;

import xyz.volcanobay.empiric.api.part.PartOctEntity;
import xyz.volcanobay.empiric.api.part.PartTicker;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.reagent.system.glass.sim.HeaterBehavior;

public final class HeaterSpec implements PartTicker {

    /** In degrees Celsius */
    public final int maxC;
    /** In degrees Celsius */
    public final int stepC;
    /** In tenths of a degree per tick */
    public final int tenthsPerTick;
    /** In W per 4x4 px of contact */
    public final double watts;
    /** In W/K per 4x4 px of contact */
    public final double contact;

    public HeaterSpec(int maxC, int stepC, int tenthsPerTick, double watts, double contact) {
        this.maxC = maxC;
        this.stepC = stepC;
        this.tenthsPerTick = tenthsPerTick;
        this.watts = watts;
        this.contact = contact;
    }

    @Override
    public void tick(PartOctEntity entity, Piece piece) {
        if (entity.level() != null) {
            HeaterBehavior.tick(entity.level(), entity.pos(), piece);
        }
    }
}
