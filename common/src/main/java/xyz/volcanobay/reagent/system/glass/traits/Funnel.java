package xyz.volcanobay.reagent.system.glass.traits;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.empiric.api.oct.OctLevel;
import xyz.volcanobay.empiric.api.part.Workspace;
import xyz.volcanobay.empiric.api.part.DrawOffset;
import xyz.volcanobay.empiric.api.part.OverlapRule;
import xyz.volcanobay.empiric.api.part.PartTraits;
import xyz.volcanobay.empiric.api.part.PartType;
import xyz.volcanobay.empiric.api.part.Parts;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.empiric.api.part.Placement;
import xyz.volcanobay.empiric.api.part.PlacementFailure;
import xyz.volcanobay.empiric.api.part.PlacementRule;
import xyz.volcanobay.empiric.api.part.SettleRule;
import xyz.volcanobay.empiric.api.part.Spot;
import xyz.volcanobay.reagent.core.Constants;
import xyz.volcanobay.reagent.system.glass.ReagentTraits;
import xyz.volcanobay.reagent.system.glass.render.InteriorProfile;

public final class Funnel implements PlacementRule, OverlapRule, SettleRule, DrawOffset {

    public static final PlacementFailure NO_MOUTH = PlacementFailure.register(Constants.id("no_mouth"));

    public final float bottomHalf;
    public final float topHalf;

    public Funnel(float bottomHalf, float topHalf) {
        this.bottomHalf = bottomHalf;
        this.topHalf = topHalf;
    }

    public int sink(int height, float mouthHalf, int vesselHeight) {
        if (topHalf <= bottomHalf) {
            return 0;
        }
        double share = Math.clamp((mouthHalf - bottomHalf) / (topHalf - bottomHalf), 0, 1);
        return Math.max(0, Math.min(vesselHeight - 1, (int) Math.floor(share * height + 1.0E-4)));
    }

    public static boolean holds(Piece vessel, PartType funnel, double x, double y, double z) {
        if (!funnel.has(ReagentTraits.FUNNEL) || !Vessel.holds(vessel.type) || vessel.type.has(PartTraits.HANDHELD)) {
            return false;
        }
        return Math.abs(y - funnelY(vessel, funnel)) < 1.0E-3 && Math.abs(x - mouthX(vessel, funnel)) < 1.0E-3 && Math.abs(z - mouthZ(vessel, funnel)) < 1.0E-3;
    }

    public static int funnelY(Piece vessel, PartType funnel) {
        Funnel shape = funnel.get(ReagentTraits.FUNNEL);
        InteriorProfile profile = Vessel.profile(vessel.type);
        float mouthHalf = profile != null ? profile.mouthHalf() : Math.min(vessel.width(), vessel.depth()) / 2f;
        return vessel.maxY() - (shape == null ? 0 : shape.sink(funnel.height(), mouthHalf, vessel.type.height()));
    }

    public static int mouthX(Piece vessel, PartType funnel) {
        return vessel.x + Math.floorDiv(vessel.width() - funnel.width(), 2);
    }

    public static int mouthZ(Piece vessel, PartType funnel) {
        return vessel.z + Math.floorDiv(vessel.depth() - funnel.depth(), 2);
    }

    public static @Nullable Piece on(Workspace workspace, Piece vessel) {
        for (Piece piece : workspace.pieces()) {
            if (piece.type.has(ReagentTraits.FUNNEL) && holds(vessel, piece.type, piece.x, piece.y, piece.z)) {
                return piece;
            }
        }
        return null;
    }

    public static @Nullable Piece host(Workspace workspace, Piece funnel) {
        for (Piece piece : workspace.pieces()) {
            if (piece != funnel && holds(piece, funnel.type, funnel.x, funnel.y, funnel.z)) {
                return piece;
            }
        }
        return null;
    }

    @Override
    public Placement.Result place(Level level, PartType type, BlockPos host, Vec3 aim, int rotation) {
        Spot best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Piece vessel : Workspace.of(OctLevel.get(level), host).pieces()) {
            int x = mouthX(vessel, type);
            int y = funnelY(vessel, type);
            int z = mouthZ(vessel, type);
            if (!holds(vessel, type, x, y, z) || Math.abs(aim.y - vessel.maxY()) > 3) {
                continue;
            }
            double dx = vessel.x + vessel.width() / 2.0 - aim.x;
            double dz = vessel.z + vessel.depth() / 2.0 - aim.z;
            double reach = Math.max(vessel.width(), vessel.depth()) / 2.0 + 2;
            double distance = dx * dx + dz * dz;
            if (distance < reach * reach && distance < bestDistance && Parts.canFit(level, host, type, x, y, z, 0, null)) {
                best = new Spot(host, x, y, z, 0);
                bestDistance = distance;
            }
        }
        return best != null ? Placement.Result.ok(best) : Placement.Result.failed(NO_MOUTH, null);
    }

    @Override
    public boolean allows(Piece host, Piece guest) {
        return holds(host, guest.type, guest.x, guest.y, guest.z);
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
        for (Piece vessel : workspace.pieces()) {
            if (holds(vessel, piece.type, piece.x, piece.y, piece.z)) {
                return new Vec3(vessel.x + vessel.width() / 2.0 - (piece.x + piece.width() / 2.0), 0,
                        vessel.z + vessel.depth() / 2.0 - (piece.z + piece.depth() / 2.0));
            }
        }
        return Vec3.ZERO;
    }
}
