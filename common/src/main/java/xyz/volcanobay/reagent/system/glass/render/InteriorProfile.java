package xyz.volcanobay.reagent.system.glass.render;

import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class InteriorProfile {

    private static final int SAMPLES = 64;
    private static final float INSET = 0.08f;
    private static final float SHOULDER = 0.2f;
    private static final float TOP_GAP = 0.06f;

    public static final int SQUARE = 4;
    public static final int ROUND = 12;

    public record Ring(float y, float half) {
    }

    private final int sides;
    private final List<Ring> rings;
    private final double[] volumes = new double[SAMPLES + 1];

    private InteriorProfile(int sides, List<Ring> rings) {
        this.sides = sides;
        this.rings = Collections.unmodifiableList(rings);
        double step = (top() - bottom()) / SAMPLES;
        for (int i = 1; i <= SAMPLES; i++) {
            double low = bottom() + (i - 1) * step;
            double high = low + step;
            double area = (areaAt(low) + 4 * areaAt((low + high) / 2) + areaAt(high)) / 6;
            volumes[i] = volumes[i - 1] + area * step;
        }
    }

    public static InteriorProfile square(float half, float bottom, float top) {
        return new InteriorProfile(SQUARE, List.of(new Ring(bottom, half - INSET), new Ring(top, half - INSET)));
    }

    public static InteriorProfile fromModel(String file, InteriorProfile fallback) {
        List<ModelBoxes.Segment> segments = ModelBoxes.segments(file);
        if (segments.isEmpty()) {
            return fallback;
        }
        List<Ring> rings = new ArrayList<>();
        for (int i = 0; i < segments.size(); i++) {
            ModelBoxes.Segment segment = segments.get(i);
            float bottomHalf = Math.max(0.01f, segment.bottomHalf() - INSET);
            float topHalf = Math.max(0.01f, segment.topHalf() - INSET);
            float bottom = segment.bottom() + (i == 0 ? INSET : SHOULDER / 2);
            float top = segment.top() - (i == segments.size() - 1 ? TOP_GAP : SHOULDER / 2);
            if (!rings.isEmpty()) {
                Ring last = rings.get(rings.size() - 1);
                if (Math.abs(last.half() - bottomHalf) < 1.0E-3) {
                    rings.remove(rings.size() - 1);
                    bottom = last.y();
                } else if (bottom <= last.y()) {
                    bottom = last.y() + 0.01f;
                }
            }
            if (top > bottom) {
                rings.add(new Ring(bottom, bottomHalf));
                rings.add(new Ring(top, topHalf));
            }
        }
        return rings.size() < 2 ? fallback : new InteriorProfile(SQUARE, rings);
    }

    public static InteriorProfile round(List<Ring> rings) {
        List<Ring> list = new ArrayList<>();
        for (Ring ring : rings) {
            list.add(new Ring(ring.y(), Math.max(0.01f, ring.half() - INSET)));
        }
        return new InteriorProfile(ROUND, list);
    }

    public float mouthHalf() {
        return rings.get(rings.size() - 1).half() + INSET;
    }

    public int sides() {
        return sides;
    }

    public boolean isSquare() {
        return sides == SQUARE;
    }

    public List<Ring> rings() {
        return rings;
    }

    public float bottom() {
        return rings.get(0).y();
    }

    public float top() {
        return rings.get(rings.size() - 1).y();
    }

    public float halfAt(double y) {
        if (y <= bottom()) {
            return rings.get(0).half();
        }
        for (int i = 1; i < rings.size(); i++) {
            Ring below = rings.get(i - 1);
            Ring above = rings.get(i);
            if (y <= above.y()) {
                float t = (float) ((y - below.y()) / Math.max(1.0E-6, above.y() - below.y()));
                return Mth.lerp(t, below.half(), above.half());
            }
        }
        return rings.get(rings.size() - 1).half();
    }

    public double areaAt(double y) {
        double half = halfAt(y);
        return isSquare() ? 4 * half * half : Math.PI * half * half;
    }

    public double volumeBelow(double y) {
        double t = (y - bottom()) / (top() - bottom()) * SAMPLES;
        if (t <= 0) {
            return 0;
        }
        if (t >= SAMPLES) {
            return volumes[SAMPLES];
        }
        int i = (int) t;
        return Mth.lerp(t - i, volumes[i], volumes[i + 1]);
    }

    public double totalVolume() {
        return volumes[SAMPLES];
    }

    public float heightForFraction(double fraction) {
        double wanted = Mth.clamp(fraction, 0, 1) * totalVolume();
        int low = 0;
        int high = SAMPLES;
        while (high - low > 1) {
            int mid = (low + high) / 2;
            if (volumes[mid] < wanted) {
                low = mid;
            } else {
                high = mid;
            }
        }
        double span = volumes[high] - volumes[low];
        double t = span <= 0 ? 0 : (wanted - volumes[low]) / span;
        return (float) (bottom() + (low + t) * (top() - bottom()) / SAMPLES);
    }
}
