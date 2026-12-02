package xyz.volcanobay.reagent.system.glass.traits;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.empiric.api.oct.OctLevel;
import xyz.volcanobay.empiric.api.part.DrawOffset;
import xyz.volcanobay.empiric.api.part.OverlapRule;
import xyz.volcanobay.empiric.api.part.PartType;
import xyz.volcanobay.empiric.api.part.Parts;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.empiric.api.part.Placement;
import xyz.volcanobay.empiric.api.part.PlacementFailure;
import xyz.volcanobay.empiric.api.part.PlacementRule;
import xyz.volcanobay.empiric.api.part.SettleRule;
import xyz.volcanobay.empiric.api.part.Spot;
import xyz.volcanobay.empiric.api.part.Workspace;
import xyz.volcanobay.reagent.core.Constants;
import xyz.volcanobay.reagent.system.glass.ReagentTraits;

public final class Filter implements PlacementRule, OverlapRule, SettleRule, DrawOffset {

    public static final PlacementFailure NO_FUNNEL = PlacementFailure.register(Constants.id("no_funnel"));
    private static final int SEAT = 1;

    /** In millilitres */
    public final double capacityMl;

    public Filter(double capacityMl) {
        this.capacityMl = capacityMl;
    }

    /** @param x In block pixels, as are y and z */
    public static boolean holds(Piece funnel, PartType filter, double x, double y, double z) {
        return funnel.type.has(ReagentTraits.FUNNEL) && Math.abs(y - seatY(funnel)) < 1.0E-3
                && Math.abs(x - seatX(funnel, filter)) < 1.0E-3 && Math.abs(z - seatZ(funnel, filter)) < 1.0E-3;
    }

    public static int seatY(Piece funnel) {
        return funnel.y + SEAT;
    }

    public static int seatX(Piece funnel, PartType filter) {
        return funnel.x + Math.floorDiv(funnel.width() - filter.width(), 2);
    }

    public static int seatZ(Piece funnel, PartType filter) {
        return funnel.z + Math.floorDiv(funnel.depth() - filter.depth(), 2);
    }

    public static @Nullable Piece in(Workspace workspace, Piece funnel) {
        for (Piece piece : workspace.pieces()) {
            if (piece.type.has(ReagentTraits.FILTER) && holds(funnel, piece.type, piece.x, piece.y, piece.z)) {
                return piece;
            }
        }
        return null;
    }

    public static @Nullable Piece host(Workspace workspace, Piece filter) {
        for (Piece piece : workspace.pieces()) {
            if (piece != filter && holds(piece, filter.type, filter.x, filter.y, filter.z)) {
                return piece;
            }
        }
        return null;
    }

    public static @Nullable Piece catching(Workspace workspace, Piece vessel) {
        Piece funnel = Funnel.on(workspace, vessel);
        return funnel == null ? null : in(workspace, funnel);
    }

    @Override
    public Placement.Result place(Level level, PartType type, BlockPos host, Vec3 aim, int rotation) {
        Spot best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Piece funnel : Workspace.of(OctLevel.get(level), host).pieces()) {
            if (!funnel.type.has(ReagentTraits.FUNNEL) || Math.abs(aim.y - funnel.maxY()) > 3) {
                continue;
            }
            int x = seatX(funnel, type);
            int y = seatY(funnel);
            int z = seatZ(funnel, type);
            double dx = funnel.x + funnel.width() / 2.0 - aim.x;
            double dz = funnel.z + funnel.depth() / 2.0 - aim.z;
            double reach = Math.max(funnel.width(), funnel.depth()) / 2.0 + 2;
            double distance = dx * dx + dz * dz;
            if (distance < reach * reach && distance < bestDistance && Parts.canFit(level, host, type, x, y, z, 0, null)) {
                best = new Spot(host, x, y, z, 0);
                bestDistance = distance;
            }
        }
        return best != null ? Placement.Result.ok(best) : Placement.Result.failed(NO_FUNNEL, null);
    }

    @Override
    public boolean allows(Piece host, Piece guest) {
        if (!guest.type.has(ReagentTraits.FILTER)) {
            return false;
        }
        if (host.type.has(ReagentTraits.FUNNEL)) {
            return holds(host, guest.type, guest.x, guest.y, guest.z);
        }
        return Vessel.holds(host.type) && guest.y >= host.maxY() - 3 && guest.y <= host.maxY();
    }

    @Override
    public boolean settle(Level level, BlockPos pos, Workspace workspace, Piece piece) {
        if (host(workspace, piece) == null) {
            Parts.drop(level, pos, piece);
        }
        return true;
    }

    @Override
    public Vec3 offset(Workspace workspace, Piece piece) {
        Piece funnel = host(workspace, piece);
        if (funnel == null) {
            return Vec3.ZERO;
        }
        Vec3 shift = workspace.drawOffset(funnel);
        return new Vec3(funnel.x + funnel.width() / 2.0 - (piece.x + piece.width() / 2.0) + shift.x, 0,
                funnel.z + funnel.depth() / 2.0 - (piece.z + piece.depth() / 2.0) + shift.z);
    }
}
