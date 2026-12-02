package xyz.volcanobay.reagent.system.glass.render;

import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class LiquidGeometry {

    private static final float MIN_POUR_TILT = (float) Math.toRadians(30);

    private static final int SEARCH_STEPS = 32;
    private static final float EPSILON = 1.0E-5f;

    private LiquidGeometry() {
    }

    /**
     * @param positions Three floats per vertex, three vertices per triangle
     * @param normals   Three floats per triangle, facing out of the liquid
     * @param surface   Per triangle, whether it's part of the top surface
     * @param surfaceCentre Null when there's no liquid
     */
    public record Shape(float[] positions, float[] normals, boolean[] surface, Vector3f surfaceCentre) {
        public static final Shape EMPTY = new Shape(new float[0], new float[0], new boolean[0], null);

        public int triangles() {
            return surface.length;
        }

        public boolean isEmpty() {
            return surface.length == 0;
        }
    }

    private record Frustum(List<List<Vector3f>> faces, List<Boolean> internal) {
    }

    /**
     * @param fraction How full the vessel is, 0 to 1
     */
    public static Shape build(InteriorProfile profile, float width, float depth, double fraction, Quaternionfc worldToVessel) {
        if (fraction <= 1.0E-4) {
            return Shape.EMPTY;
        }
        List<Frustum> frusta = frusta(profile, width, depth);
        Vector3f up = worldToVessel.transform(new Vector3f(0, 1, 0)).normalize();
        float level = fraction >= 1 ? Float.POSITIVE_INFINITY : level(frusta, up, fraction * totalVolume(frusta));
        return shape(frusta, up, level);
    }

    public static float lipAngle(InteriorProfile profile, float width, float depth, double fraction, Vector3fc axis) {
        if (fraction >= 1) {
            return 0;
        }
        List<Frustum> frusta = frusta(profile, width, depth);
        double volume = Math.max(0, fraction) * totalVolume(frusta);
        List<Vector3f> rim = ring(profile, profile.rings().size() - 1, width, depth);
        float low = 0;
        float high = (float) Math.toRadians(175);
        for (int i = 0; i < SEARCH_STEPS; i++) {
            float mid = (low + high) / 2;
            Vector3f up = new Vector3f(0, 1, 0).rotateAxis(-mid, axis.x(), axis.y(), axis.z()).normalize();
            float surface = volume <= 0 ? lowest(frusta, up) : level(frusta, up, volume);
            float lip = Float.POSITIVE_INFINITY;
            for (Vector3f point : rim) {
                lip = Math.min(lip, point.dot(up));
            }
            if (surface >= lip) {
                high = mid;
            } else {
                low = mid;
            }
        }
        return high;
    }

    public static float pourTilt(InteriorProfile profile, float width, float depth, double fraction, double chosen, Vector3fc axis) {
        double share = Math.max(0, Math.min(chosen, fraction));
        float out = lipAngle(profile, width, depth, Math.max(0, Math.min(1, fraction) - share), axis);
        return Math.max(out, (float) (MIN_POUR_TILT * share));
    }

    public static Vector3f lip(InteriorProfile profile, float width, float depth, Quaternionfc worldToVessel) {
        Vector3f up = worldToVessel.transform(new Vector3f(0, 1, 0)).normalize();
        Vector3f lowest = null;
        for (Vector3f point : ring(profile, profile.rings().size() - 1, width, depth)) {
            if (lowest == null || point.dot(up) < lowest.dot(up)) {
                lowest = point;
            }
        }
        return lowest;
    }

    public static double volume(Shape shape) {
        double volume = 0;
        float[] p = shape.positions();
        for (int i = 0; i + 8 < p.length; i += 9) {
            volume += triple(p[i], p[i + 1], p[i + 2], p[i + 3], p[i + 4], p[i + 5], p[i + 6], p[i + 7], p[i + 8]);
        }
        return volume / 6;
    }

    public static double capacity(InteriorProfile profile, float width, float depth) {
        return totalVolume(frusta(profile, width, depth));
    }

    private static List<Frustum> frusta(InteriorProfile profile, float width, float depth) {
        List<Frustum> frusta = new ArrayList<>();
        int count = profile.rings().size();
        for (int i = 1; i < count; i++) {
            List<Vector3f> below = ring(profile, i - 1, width, depth);
            List<Vector3f> above = ring(profile, i, width, depth);
            List<List<Vector3f>> faces = new ArrayList<>();
            List<Boolean> internal = new ArrayList<>();
            faces.add(new ArrayList<>(below));
            internal.add(i > 1);
            faces.add(new ArrayList<>(above));
            internal.add(i < count - 1);
            int sides = below.size();
            for (int k = 0; k < sides; k++) {
                int next = (k + 1) % sides;
                faces.add(new ArrayList<>(List.of(below.get(k), below.get(next), above.get(next), above.get(k))));
                internal.add(false);
            }
            Vector3f centre = new Vector3f();
            for (Vector3f point : below) {
                centre.add(point);
            }
            for (Vector3f point : above) {
                centre.add(point);
            }
            centre.div(below.size() + above.size());
            for (List<Vector3f> face : faces) {
                if (normal(face).dot(centroid(face).sub(centre)) < 0) {
                    Collections.reverse(face);
                }
            }
            frusta.add(new Frustum(faces, internal));
        }
        return frusta;
    }

    private static List<Vector3f> ring(InteriorProfile profile, int index, float width, float depth) {
        InteriorProfile.Ring ring = profile.rings().get(index);
        boolean square = profile.isSquare();
        int sides = profile.sides();
        double radius = square ? ring.half() * Math.sqrt(2) : ring.half() * Math.sqrt(2 * Math.PI / (sides * Math.sin(2 * Math.PI / sides)));
        double offset = square ? Math.PI / 4 : 0;
        List<Vector3f> points = new ArrayList<>();
        for (int k = 0; k < sides; k++) {
            double angle = offset + 2 * Math.PI * k / sides;
            points.add(new Vector3f((float) (width / 2 + radius * Math.cos(angle)), ring.y(), (float) (depth / 2 + radius * Math.sin(angle))));
        }
        return points;
    }

    private static double totalVolume(List<Frustum> frusta) {
        double total = 0;
        for (Frustum frustum : frusta) {
            for (List<Vector3f> face : frustum.faces()) {
                total += faceVolume(face);
            }
        }
        return total / 6;
    }

    private static float level(List<Frustum> frusta, Vector3f up, double volume) {
        float low = lowest(frusta, up);
        float high = Float.NEGATIVE_INFINITY;
        for (Frustum frustum : frusta) {
            for (List<Vector3f> face : frustum.faces()) {
                for (Vector3f point : face) {
                    high = Math.max(high, point.dot(up));
                }
            }
        }
        for (int i = 0; i < SEARCH_STEPS; i++) {
            float mid = (low + high) / 2;
            if (clippedVolume(frusta, up, mid) < volume) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return (low + high) / 2;
    }

    private static float lowest(List<Frustum> frusta, Vector3f up) {
        float low = Float.POSITIVE_INFINITY;
        for (Frustum frustum : frusta) {
            for (List<Vector3f> face : frustum.faces()) {
                for (Vector3f point : face) {
                    low = Math.min(low, point.dot(up));
                }
            }
        }
        return low;
    }

    private static double clippedVolume(List<Frustum> frusta, Vector3f up, float level) {
        double total = 0;
        for (Frustum frustum : frusta) {
            List<Vector3f> cut = new ArrayList<>();
            for (List<Vector3f> face : frustum.faces()) {
                List<Vector3f> clipped = clip(face, up, level, cut);
                total += faceVolume(clipped);
            }
            total += faceVolume(cap(cut, up));
        }
        return total / 6;
    }

    private static Shape shape(List<Frustum> frusta, Vector3f up, float level) {
        List<float[]> triangles = new ArrayList<>();
        List<Boolean> surface = new ArrayList<>();
        Vector3f centre = new Vector3f();
        int capPoints = 0;
        for (Frustum frustum : frusta) {
            List<Vector3f> cut = new ArrayList<>();
            for (int f = 0; f < frustum.faces().size(); f++) {
                List<Vector3f> clipped = clip(frustum.faces().get(f), up, level, cut);
                if (!frustum.internal().get(f)) {
                    boolean mouth = f == 1;
                    fan(clipped, triangles, surface, mouth);
                    if (mouth && clipped.size() >= 3) {
                        for (Vector3f point : clipped) {
                            centre.add(point);
                            capPoints++;
                        }
                    }
                }
            }
            List<Vector3f> cap = cap(cut, up);
            fan(cap, triangles, surface, true);
            for (Vector3f point : cap) {
                centre.add(point);
                capPoints++;
            }
        }
        if (triangles.isEmpty()) {
            return Shape.EMPTY;
        }
        float[] positions = new float[triangles.size() * 9];
        float[] normals = new float[triangles.size() * 3];
        boolean[] flags = new boolean[triangles.size()];
        for (int i = 0; i < triangles.size(); i++) {
            float[] triangle = triangles.get(i);
            System.arraycopy(triangle, 0, positions, i * 9, 9);
            Vector3f a = new Vector3f(triangle[3] - triangle[0], triangle[4] - triangle[1], triangle[5] - triangle[2]);
            Vector3f b = new Vector3f(triangle[6] - triangle[0], triangle[7] - triangle[1], triangle[8] - triangle[2]);
            Vector3f normal = a.cross(b);
            if (normal.lengthSquared() > 0) {
                normal.normalize();
            }
            normals[i * 3] = normal.x;
            normals[i * 3 + 1] = normal.y;
            normals[i * 3 + 2] = normal.z;
            flags[i] = surface.get(i);
        }
        return new Shape(positions, normals, flags, capPoints == 0 ? null : centre.div(capPoints));
    }

    private static List<Vector3f> clip(List<Vector3f> polygon, Vector3f up, float level, List<Vector3f> crossings) {
        List<Vector3f> out = new ArrayList<>();
        int size = polygon.size();
        for (int i = 0; i < size; i++) {
            Vector3f current = polygon.get(i);
            Vector3f next = polygon.get((i + 1) % size);
            float a = current.dot(up) - level;
            float b = next.dot(up) - level;
            if (a <= 0) {
                out.add(current);
            }
            if (a < 0 && b > 0 || a > 0 && b < 0) {
                Vector3f crossing = new Vector3f(current).lerp(next, a / (a - b));
                out.add(crossing);
                crossings.add(crossing);
            } else if (a == 0) {
                crossings.add(current);
            }
        }
        return out;
    }

    private static List<Vector3f> cap(List<Vector3f> crossings, Vector3f up) {
        List<Vector3f> points = new ArrayList<>();
        for (Vector3f point : crossings) {
            boolean seen = false;
            for (Vector3f other : points) {
                if (other.distanceSquared(point) < EPSILON) {
                    seen = true;
                    break;
                }
            }
            if (!seen) {
                points.add(point);
            }
        }
        if (points.size() < 3) {
            return List.of();
        }
        Vector3f centre = new Vector3f();
        for (Vector3f point : points) {
            centre.add(point);
        }
        centre.div(points.size());
        Vector3f u = Math.abs(up.y) < 0.9f ? new Vector3f(0, 1, 0).cross(up).normalize() : new Vector3f(1, 0, 0).cross(up).normalize();
        Vector3f v = new Vector3f(up).cross(u);
        points.sort((first, second) -> {
            Vector3f a = new Vector3f(first).sub(centre);
            Vector3f b = new Vector3f(second).sub(centre);
            return Double.compare(Math.atan2(a.dot(v), a.dot(u)), Math.atan2(b.dot(v), b.dot(u)));
        });
        if (normal(points).dot(up) < 0) {
            Collections.reverse(points);
        }
        return points;
    }

    private static void fan(List<Vector3f> polygon, List<float[]> triangles, List<Boolean> surface, boolean top) {
        for (int i = 1; i + 1 < polygon.size(); i++) {
            Vector3f a = polygon.get(0);
            Vector3f b = polygon.get(i);
            Vector3f c = polygon.get(i + 1);
            if (new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a)).lengthSquared() < EPSILON * EPSILON) {
                continue;
            }
            triangles.add(new float[]{a.x, a.y, a.z, b.x, b.y, b.z, c.x, c.y, c.z});
            surface.add(top);
        }
    }

    private static Vector3f normal(List<Vector3f> polygon) {
        Vector3f normal = new Vector3f();
        for (int i = 0; i < polygon.size(); i++) {
            Vector3f a = polygon.get(i);
            Vector3f b = polygon.get((i + 1) % polygon.size());
            normal.add((a.y - b.y) * (a.z + b.z), (a.z - b.z) * (a.x + b.x), (a.x - b.x) * (a.y + b.y));
        }
        return normal;
    }

    private static Vector3f centroid(List<Vector3f> polygon) {
        Vector3f centre = new Vector3f();
        for (Vector3f point : polygon) {
            centre.add(point);
        }
        return centre.div(polygon.size());
    }

    private static double faceVolume(List<Vector3f> polygon) {
        double total = 0;
        for (int i = 1; i + 1 < polygon.size(); i++) {
            Vector3f a = polygon.get(0);
            Vector3f b = polygon.get(i);
            Vector3f c = polygon.get(i + 1);
            total += triple(a.x, a.y, a.z, b.x, b.y, b.z, c.x, c.y, c.z);
        }
        return total;
    }

    private static double triple(double ax, double ay, double az, double bx, double by, double bz, double cx, double cy, double cz) {
        return ax * (by * cz - bz * cy) - ay * (bx * cz - bz * cx) + az * (bx * cy - by * cx);
    }
}
