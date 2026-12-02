package xyz.volcanobay.reagent.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import xyz.volcanobay.empiric.api.oct.OctLevel;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.empiric.api.part.Workspace;
import xyz.volcanobay.empiric.api.part.client.PartRendering;
import xyz.volcanobay.reagent.system.glass.ClosureType;
import xyz.volcanobay.reagent.system.glass.Closures;
import xyz.volcanobay.reagent.system.glass.Liquids;
import xyz.volcanobay.reagent.system.glass.Outlets;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;

import java.util.ArrayList;
import java.util.List;

public final class TubeRenderer {

    private static final float RADIUS = 0.45f;
    private static final int SIDES = 4;
    private static final float LEVEL = 0.5f;
    private static final float JOIN = 0.6f;
    private static final float CLEARANCE = 3.5f;
    private static final float END_HEIGHT = 1.5f;
    private static final float STUB = 3f;
    private static final int TUBE_COLOR = 0x99D8F2FF;
    private static final int BUBBLE_COLOR = 0x99FFFFFF;
    private static final int BUBBLES = 4;
    private static final double BUBBLE_SECONDS = 1.1;
    private static final float BUBBLE_SIZE = 0.3f;

    private TubeRenderer() {
    }

    public static void render(Piece piece, PoseStack pose, int light) {
        BlockPos block = PartRendering.currentBlock();
        ClientLevel level = Minecraft.getInstance().level;
        if (block == null || level == null) {
            return;
        }
        Workspace workspace = Workspace.of(OctLevel.get(level), block);
        Piece source = workspace.find(piece.id);
        if (source == null) {
            return;
        }
        Piece receiver = Outlets.receiver(workspace, source);
        float sx = source.x + source.width() / 2f;
        float sz = source.z + source.depth() / 2f;
        float top = source.maxY();
        List<Vector3f> corners = new ArrayList<>();
        corners.add(new Vector3f(sx, top - 0.5f, sz));
        float endY = 0;
        boolean capped = false;
        boolean bubbles = false;
        if (receiver == null) {
            corners.add(new Vector3f(sx, top + STUB, sz));
            corners.add(new Vector3f(sx + STUB, top + STUB, sz));
        } else {
            List<Piece> group = sources(workspace, receiver, source);
            float apex = receiver.maxY();
            for (Piece member : group) {
                apex = Math.max(apex, member.maxY());
            }
            apex += CLEARANCE;
            float rx = receiver.x + receiver.width() / 2f;
            float rz = receiver.z + receiver.depth() / 2f;
            endY = Math.min(receiver.y + END_HEIGHT, receiver.maxY() - 1);
            corners.add(new Vector3f(sx, apex, sz));
            Vector3f joinsAt = joinsAt(source, group, apex, rx, rz);
            if (joinsAt != null) {
                corners.add(joinsAt);
                capped = true;
            } else {
                corners.add(new Vector3f(rx, apex, rz));
                if (leads(source, group, apex, rx, rz)) {
                    corners.add(new Vector3f(rx, endY, rz));
                    for (Piece member : group) {
                        bubbles |= Outlets.flowing(member, receiver);
                    }
                } else {
                    capped = true;
                }
            }
        }

        Matrix4f mat = new Matrix4f(pose.last().pose()).scale(1 / 16f);
        Quaternionf rot = new Quaternionf().rotateY((float) Math.toRadians(source.yaw()));
        float centreX = source.x + source.width() / 2f;
        float centreZ = source.z + source.depth() / 2f;
        List<Vector3f> path = new ArrayList<>();
        for (Vector3f point : corners) {
            path.add(mat.transformPosition(local(point, rot, source, centreX, centreZ)));
        }
        Vector3f middle = new Vector3f(path.getFirst()).add(path.getLast()).mul(0.5f);
        tube(path, light, middle, mat, rot, source, centreX, centreZ, receiver, endY, capped, bubbles);
    }

    private static void tube(List<Vector3f> path, int light, Vector3f sortPoint, Matrix4f mat, Quaternionf rot, Piece source,
                             float centreX, float centreZ, Piece receiver, float endY, boolean capped, boolean bubbles) {
        float reach = RADIUS / 16f * Mth.SQRT_OF_TWO;
        int count = path.size();
        int segments = count - 1;
        Vector3f[] tangent = new Vector3f[segments];
        Vector3f[] side = new Vector3f[segments];
        int base = 0;
        for (int j = 0; j < segments; j++) {
            tangent[j] = new Vector3f(path.get(j + 1)).sub(path.get(j)).normalize();
        }
        for (int j = segments - 1; j >= 0; j--) {
            if (Math.abs(tangent[j].y) < LEVEL) {
                base = j;
            }
        }
        side[base] = Math.abs(tangent[base].y) < LEVEL ? new Vector3f(tangent[base]).cross(0, 1, 0).normalize() : perpendicular(tangent[base]);
        for (int j = base + 1; j < segments; j++) {
            side[j] = new Quaternionf().rotationTo(tangent[j - 1], tangent[j]).transform(new Vector3f(side[j - 1]));
        }
        for (int j = base - 1; j >= 0; j--) {
            side[j] = new Quaternionf().rotationTo(tangent[j + 1], tangent[j]).transform(new Vector3f(side[j + 1]));
        }
        Vector3f[][] ring = new Vector3f[count][SIDES];
        for (int i = 0; i < count; i++) {
            int incoming = Math.max(i - 1, 0);
            Vector3f along = tangent[incoming];
            boolean bend = i > 0 && i < segments;
            Vector3f mitre = bend ? new Vector3f(along).add(tangent[i]).normalize() : along;
            float stretch = mitre.dot(along);
            Vector3f other = new Vector3f(along).cross(side[incoming]).normalize();
            for (int k = 0; k < SIDES; k++) {
                float corner = Mth.TWO_PI * (k + 0.5f) / SIDES;
                Vector3f offset = new Vector3f(side[incoming]).mul(reach * Mth.cos(corner)).fma(reach * Mth.sin(corner), other);
                offset.fma(-mitre.dot(offset) / stretch, along);
                ring[i][k] = new Vector3f(path.get(i)).add(offset);
            }
        }
        float[] positions = new float[segments * SIDES * 18 + (capped ? 18 : 0)];
        float[] normals = new float[positions.length];
        int at = 0;
        for (int i = 0; i < segments; i++) {
            Vector3f other = new Vector3f(tangent[i]).cross(side[i]).normalize();
            for (int k = 0; k < SIDES; k++) {
                int next = (k + 1) % SIDES;
                float face = Mth.TWO_PI * (k + 1) / SIDES;
                Vector3f out = new Vector3f(side[i]).mul(Mth.cos(face)).fma(Mth.sin(face), other);
                Vector3f[] corners = {ring[i][k], ring[i + 1][k], ring[i + 1][next], ring[i][k], ring[i + 1][next], ring[i][next]};
                for (Vector3f corner : corners) {
                    positions[at] = corner.x;
                    positions[at + 1] = corner.y;
                    positions[at + 2] = corner.z;
                    normals[at] = out.x;
                    normals[at + 1] = out.y;
                    normals[at + 2] = out.z;
                    at += 3;
                }
            }
        }
        if (capped) {
            Vector3f[] last = ring[segments];
            Vector3f out = tangent[segments - 1];
            for (int corner : new int[]{0, 1, 2, 0, 2, 3}) {
                positions[at] = last[corner].x;
                positions[at + 1] = last[corner].y;
                positions[at + 2] = last[corner].z;
                normals[at] = out.x;
                normals[at + 1] = out.y;
                normals[at + 2] = out.z;
                at += 3;
            }
        }
        LiquidRenderer.queueMesh(positions, normals, TUBE_COLOR, light, sortPoint);
        if (bubbles) {
            bubbles(receiver, endY, mat, rot, source, centreX, centreZ, light);
        }
    }

    private static List<Piece> sources(Workspace workspace, Piece receiver, Piece source) {
        List<Piece> group = new ArrayList<>();
        for (Piece piece : workspace.pieces()) {
            ClosureType closure = Closures.get(piece.stack);
            if (piece.id.equals(source.id) || closure != null && closure.outlet && Outlets.receiver(workspace, piece) == receiver) {
                group.add(piece);
            }
        }
        return group;
    }

    private static Vector3f joinsAt(Piece source, List<Piece> group, float apex, float rx, float rz) {
        float sx = source.x + source.width() / 2f;
        float sz = source.z + source.depth() / 2f;
        float dx = rx - sx;
        float dz = rz - sz;
        float length = Mth.sqrt(dx * dx + dz * dz);
        Vector3f nearest = null;
        float nearestAlong = length;
        for (Piece other : group) {
            if (other.id.equals(source.id)) {
                continue;
            }
            float ox = other.x + other.width() / 2f - sx;
            float oz = other.z + other.depth() / 2f - sz;
            float along = (ox * dx + oz * dz) / length;
            float aside = Math.abs(ox * dz - oz * dx) / length;
            if (aside < JOIN && along > JOIN && along < nearestAlong - JOIN) {
                nearest = new Vector3f(sx + ox, apex, sz + oz);
                nearestAlong = along;
            }
        }
        return nearest;
    }

    private static boolean leads(Piece source, List<Piece> group, float apex, float rx, float rz) {
        for (Piece other : group) {
            if (other.id.compareTo(source.id) < 0 && joinsAt(other, group, apex, rx, rz) == null) {
                return false;
            }
        }
        return true;
    }

    private static void bubbles(Piece receiver, float endY, Matrix4f toCamera, Quaternionf toLocal, Piece source, float centreX, float centreZ, int light) {
        double ml = Liquids.liquidMl(receiver.stack);
        float surface = (float) (receiver.y + Mth.clamp(ml / Vessel.capacityMl(receiver.type), 0, 1) * receiver.height());
        if (ml < 0.01 || surface <= endY + 0.4f) {
            return;
        }
        float rx = receiver.x + receiver.width() / 2f;
        float rz = receiver.z + receiver.depth() / 2f;
        double seconds = System.nanoTime() / 1.0E9;
        float[] positions = new float[BUBBLES * 18];
        float[] normals = new float[positions.length];
        float size = BUBBLE_SIZE / 16f;
        Vector3f sort = new Vector3f();
        int at = 0;
        for (int i = 0; i < BUBBLES; i++) {
            float t = (float) ((seconds / BUBBLE_SECONDS + (double) i / BUBBLES) % 1);
            float sway = Mth.sin((float) (seconds * 3 + i * 1.7)) * 0.25f * t;
            Vector3f centre = toCamera.transformPosition(local(new Vector3f(rx + sway, endY + (surface - endY) * t, rz - sway), toLocal, source, centreX, centreZ));
            sort.add(centre);
            Vector3f forward = new Vector3f(centre).negate().normalize();
            Vector3f right = new Vector3f(0, 1, 0).cross(forward).normalize().mul(size);
            Vector3f up = new Vector3f(forward).cross(right).normalize().mul(size);
            Vector3f[] quad = {
                    new Vector3f(centre).sub(right).sub(up), new Vector3f(centre).add(right).sub(up), new Vector3f(centre).add(right).add(up),
                    new Vector3f(centre).sub(right).sub(up), new Vector3f(centre).add(right).add(up), new Vector3f(centre).sub(right).add(up)};
            for (Vector3f corner : quad) {
                positions[at] = corner.x;
                positions[at + 1] = corner.y;
                positions[at + 2] = corner.z;
                normals[at] = -forward.x;
                normals[at + 1] = -forward.y;
                normals[at + 2] = -forward.z;
                at += 3;
            }
        }
        LiquidRenderer.queueMesh(positions, normals, BUBBLE_COLOR, light, sort.div(BUBBLES));
    }

    private static Vector3f local(Vector3f block, Quaternionf toLocal, Piece source, float centreX, float centreZ) {
        Vector3f point = toLocal.transform(new Vector3f(block.x - centreX, block.y - source.y, block.z - centreZ));
        return point.add(source.type.width() / 2f, 0, source.type.depth() / 2f);
    }

    private static Vector3f perpendicular(Vector3f tangent) {
        Vector3f reference = Math.abs(tangent.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        return new Vector3f(tangent).cross(reference).normalize();
    }
}
