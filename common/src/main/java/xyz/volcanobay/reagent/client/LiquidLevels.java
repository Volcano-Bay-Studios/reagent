package xyz.volcanobay.reagent.client;

import net.minecraft.world.item.ItemStack;
import xyz.volcanobay.reagent.client.renderer.LiquidRenderer;
import xyz.volcanobay.reagent.system.glass.Liquids;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public final class LiquidLevels {

    /** In millilitres per second */
    public static final double DEFAULT_RATE = 40;
    private static final long FORGET_NANOS = 5_000_000_000L;

    private static final Map<Object, Level> LEVELS = new HashMap<>();
    private static final Map<Object, Colour> COLORS = new HashMap<>();
    private static final Map<Object, Stirring> STIRRING = new HashMap<>();
    private static final double STIR_RIPPLE = 1.5;
    private static final double SWIRL_RATE = 2.5;
    private static long lastPrune;

    private LiquidLevels() {
    }

    public static double shown(Object key, double actual) {
        long now = System.nanoTime();
        prune(now);
        Level level = LEVELS.get(key);
        if (level == null) {
            LEVELS.put(key, new Level(actual, DEFAULT_RATE, now, now));
            return actual;
        }
        double seconds = Math.min(0.25, (now - level.updated) / 1.0E9);
        double step = level.rate * seconds;
        double shown = level.shown + Math.clamp(actual - level.shown, -step, step);
        LEVELS.put(key, new Level(shown, level.rate, now, now));
        return shown;
    }

    public static void set(Object key, double shown, double rate) {
        long now = System.nanoTime();
        LEVELS.put(key, new Level(shown, rate, now, now));
    }

    public static void release(Object key) {
        Level level = LEVELS.get(key);
        if (level != null) {
            LEVELS.put(key, new Level(level.shown, DEFAULT_RATE, level.updated, level.seen));
        }
    }

    public static int color(Object key, ItemStack stack, double actualMl) {
        long now = System.nanoTime();
        if (actualMl > 0.01) {
            int color = Liquids.color(stack);
            COLORS.put(key, new Colour(color, now));
            return color;
        }
        Colour known = COLORS.get(key);
        if (known == null) {
            return Liquids.color(stack);
        }
        COLORS.put(key, new Colour(known.color, now));
        return known.color;
    }

    public static void setColor(Object key, int color) {
        COLORS.put(key, new Colour(color, System.nanoTime()));
    }

    /**
     * @param stir 0 to 1
     */
    public static LiquidRenderer.Motion motion(Object key, float stir) {
        long now = System.nanoTime();
        Stirring state = STIRRING.get(key);
        if (state == null) {
            if (stir <= 0) {
                return LiquidRenderer.Motion.idle();
            }
            state = new Stirring();
            state.updated = now;
            STIRRING.put(key, state);
        }
        double seconds = Math.min(0.25, (now - state.updated) / 1.0E9);
        state.updated = now;
        state.stir += (stir - state.stir) * (1 - Math.exp(-seconds * 3));
        state.ripple = (state.ripple + seconds * state.stir * STIR_RIPPLE) % LiquidRenderer.Motion.PHASE_PERIOD;
        state.swirl = (state.swirl + seconds * state.stir * SWIRL_RATE) % (Math.PI * 2);
        double phase = (LiquidRenderer.Motion.idlePhase() + state.ripple) % LiquidRenderer.Motion.PHASE_PERIOD;
        return new LiquidRenderer.Motion((float) phase, (float) state.swirl, (float) state.stir);
    }

    private static void prune(long now) {
        if (now - lastPrune < FORGET_NANOS) {
            return;
        }
        lastPrune = now;
        Iterator<Level> levels = LEVELS.values().iterator();
        while (levels.hasNext()) {
            if (now - levels.next().seen > FORGET_NANOS) {
                levels.remove();
            }
        }
        COLORS.values().removeIf(colour -> now - colour.seen > FORGET_NANOS);
        STIRRING.values().removeIf(state -> now - state.updated > FORGET_NANOS);
    }

    public static void clear() {
        LEVELS.clear();
        COLORS.clear();
        STIRRING.clear();
    }

    private record Level(double shown, double rate, long updated, long seen) {
    }

    private record Colour(int color, long seen) {
    }

    private static final class Stirring {
        double stir;
        double ripple;
        double swirl;
        long updated;
    }
}
