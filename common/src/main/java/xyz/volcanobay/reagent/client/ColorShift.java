package xyz.volcanobay.reagent.client;

import net.minecraft.util.Mth;
import org.joml.Vector3f;

public final class ColorShift {

    private static final float GREY = 0.05f;
    private static final float MIN_VALUE = 0.05f;

    private ColorShift() {
    }

    public static int shift(int texel, int reference, int target) {
        Vector3f t = hsv(texel);
        Vector3f r = hsv(reference);
        Vector3f g = hsv(target);
        float hue = t.y < GREY ? g.x : t.x + g.x - (r.y < GREY ? 0 : r.x);
        float saturation = Mth.clamp(t.y + g.y - r.y, 0, 1);
        float value = Mth.clamp(t.z * g.z / Math.max(MIN_VALUE, r.z), 0, 1);
        return 0xFF000000 | Mth.hsvToRgb(hue - (float) Math.floor(hue), saturation, value) & 0xFFFFFF;
    }

    public static int average(int[] abgr) {
        long red = 0;
        long green = 0;
        long blue = 0;
        int count = 0;
        for (int pixel : abgr) {
            if (pixel >>> 24 != 0) {
                red += pixel & 0xff;
                green += pixel >> 8 & 0xff;
                blue += pixel >> 16 & 0xff;
                count++;
            }
        }
        return count == 0 ? 0xFFFFFF : (int) (red / count) << 16 | (int) (green / count) << 8 | (int) (blue / count);
    }

    private static Vector3f hsv(int rgb) {
        float red = (rgb >> 16 & 0xff) / 255f;
        float green = (rgb >> 8 & 0xff) / 255f;
        float blue = (rgb & 0xff) / 255f;
        float max = Math.max(red, Math.max(green, blue));
        float delta = max - Math.min(red, Math.min(green, blue));
        float hue;
        if (delta == 0) {
            hue = 0;
        } else if (max == red) {
            hue = ((green - blue) / delta + 6) % 6 / 6;
        } else if (max == green) {
            hue = ((blue - red) / delta + 2) / 6;
        } else {
            hue = ((red - green) / delta + 4) / 6;
        }
        return new Vector3f(hue, max == 0 ? 0 : delta / max, max);
    }
}
