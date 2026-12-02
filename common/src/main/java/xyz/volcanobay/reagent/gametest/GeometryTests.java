package xyz.volcanobay.reagent.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import xyz.volcanobay.empiric.api.part.PartTraits;
import xyz.volcanobay.empiric.api.part.PartType;
import xyz.volcanobay.reagent.system.glass.Closures;
import xyz.volcanobay.reagent.system.glass.GlasswareTypes;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;
import xyz.volcanobay.reagent.system.glass.render.InteriorProfile;
import xyz.volcanobay.reagent.system.glass.render.LiquidGeometry;
import xyz.volcanobay.reagent.system.glass.render.ModelBoxes;

import java.util.List;

import static xyz.volcanobay.reagent.gametest.ReagentTests.test;

final class GeometryTests {

    private GeometryTests() {
    }

    static List<TestFunction> tests() {
        return List.of(
                test("profile_volume_rises", GeometryTests::volumeRises),
                test("profile_height_round_trip", GeometryTests::heightRoundTrip),
                test("liquid_tilted_holds_volume", GeometryTests::tiltedHoldsVolume),
                test("liquid_lip_angle_falls_when_fuller", GeometryTests::lipAngleFalls),
                test("type_sizes_match_models", GeometryTests::sizesMatchModels),
                test("liquid_fills_model", GeometryTests::liquidFillsModel),
                test("every_vessel_tips_to_pour", GeometryTests::everyVesselTips),
                test("cork_model_fits_necks", GeometryTests::corkFits));
    }

    private static void volumeRises(GameTestHelper helper) {
        for (PartType type : GlasswareTypes.all()) {
            InteriorProfile profile = Vessel.profile(type);
            if (profile == null) {
                continue;
            }
            double last = -1;
            for (int i = 0; i <= 20; i++) {
                double volume = profile.volumeBelow(profile.bottom() + (profile.top() - profile.bottom()) * i / 20.0);
                helper.assertTrue(volume >= last, GlasswareTypes.name(type) + "'s volume fell as the height rose");
                last = volume;
            }
        }
        helper.succeed();
    }

    private static void heightRoundTrip(GameTestHelper helper) {
        for (PartType type : GlasswareTypes.all()) {
            InteriorProfile profile = Vessel.profile(type);
            if (profile == null) {
                continue;
            }
            for (double fraction = 0.1; fraction < 1; fraction += 0.2) {
                double back = profile.volumeBelow(profile.heightForFraction(fraction)) / profile.totalVolume();
                helper.assertTrue(Math.abs(back - fraction) < 0.005, GlasswareTypes.name(type) + " at " + fraction + " came back as " + back);
            }
        }
        helper.succeed();
    }

    private static void tiltedHoldsVolume(GameTestHelper helper) {
        Vector3f axis = new Vector3f(1, 0, 0);
        for (PartType type : GlasswareTypes.all()) {
            InteriorProfile profile = Vessel.profile(type);
            if (profile == null) {
                continue;
            }
            double capacity = LiquidGeometry.capacity(profile, type.width(), type.depth());
            for (int degrees : new int[]{0, 45, 90, 120}) {
                Quaternionf worldToVessel = new Quaternionf().rotationAxis((float) Math.toRadians(-degrees), axis);
                for (double fraction : new double[]{0.1, 0.4, 0.8}) {
                    LiquidGeometry.Shape shape = LiquidGeometry.build(profile, type.width(), type.depth(), fraction, worldToVessel);
                    double held = LiquidGeometry.volume(shape) / capacity;
                    helper.assertTrue(Math.abs(held - fraction) < 0.01,
                            GlasswareTypes.name(type) + " tipped " + degrees + "° at " + fraction + " full holds " + held);
                    helper.assertTrue(shape.surfaceCentre() != null, GlasswareTypes.name(type) + " tipped " + degrees + "° has no surface");
                }
            }
        }
        helper.succeed();
    }

    private static void lipAngleFalls(GameTestHelper helper) {
        Vector3f axis = new Vector3f(1, 0, 0);
        for (PartType type : List.of(GlasswareTypes.BEAKER, GlasswareTypes.ERLENMEYER_FLASK, GlasswareTypes.GRADUATED_CYLINDER)) {
            InteriorProfile profile = Vessel.profile(type);
            float last = Float.POSITIVE_INFINITY;
            for (double fraction = 0.1; fraction < 1; fraction += 0.2) {
                float angle = LiquidGeometry.lipAngle(profile, type.width(), type.depth(), fraction, axis);
                helper.assertTrue(angle <= last + 1.0E-3, GlasswareTypes.name(type) + " spilled later when fuller: " + Math.toDegrees(angle) + "° at " + fraction);
                helper.assertTrue(angle > 0 && angle < Math.PI, GlasswareTypes.name(type) + " spills at " + Math.toDegrees(angle) + "°");
                last = angle;
            }
        }
        helper.succeed();
    }

    private static void sizesMatchModels(GameTestHelper helper) {
        for (PartType type : GlasswareTypes.all()) {
            AABB size = ModelBoxes.bounds(GlasswareTypes.modelFile(type));
            if (size == null) {
                continue;
            }
            helper.assertTrue(Math.abs(size.getXsize() - type.width()) < 1.0E-3 && Math.abs(size.getYsize() - type.height()) < 1.0E-3
                            && Math.abs(size.getZsize() - type.depth()) < 1.0E-3 && Math.abs(size.minY) < 1.0E-3,
                    GlasswareTypes.name(type) + " is " + type.width() + "x" + type.height() + "x" + type.depth() + " but its model is "
                            + size.getXsize() + "x" + size.getYsize() + "x" + size.getZsize() + " from y " + size.minY);
        }
        helper.succeed();
    }

    private static void liquidFillsModel(GameTestHelper helper) {
        for (PartType type : List.of(GlasswareTypes.BEAKER, GlasswareTypes.GRADUATED_CYLINDER, GlasswareTypes.ERLENMEYER_FLASK,
                GlasswareTypes.TEST_TUBE, GlasswareTypes.PIPET, GlasswareTypes.GLASS_PLATE)) {
            InteriorProfile profile = Vessel.profile(type);
            List<ModelBoxes.Segment> segments = ModelBoxes.segments(GlasswareTypes.modelFile(type));
            helper.assertTrue(profile != null && !segments.isEmpty(), GlasswareTypes.name(type) + " has no profile or model");
            double modelVolume = 0;
            for (ModelBoxes.Segment segment : segments) {
                double low = 4 * segment.bottomHalf() * segment.bottomHalf();
                double high = 4 * segment.topHalf() * segment.topHalf();
                modelVolume += (segment.top() - segment.bottom()) * (low + high + Math.sqrt(low * high)) / 3;
                float middle = (segment.bottom() + segment.top()) / 2;
                float half = (segment.bottomHalf() + segment.topHalf()) / 2;
                helper.assertTrue(profile.halfAt(middle) > half - 0.15f, GlasswareTypes.name(type) + "'s liquid stops short of its wall at " + middle);
            }
            double share = LiquidGeometry.capacity(profile, type.width(), type.depth()) / modelVolume;
            helper.assertTrue(share > 0.75 && share <= 1, GlasswareTypes.name(type) + "'s liquid fills " + share + " of its model");
        }
        helper.succeed();
    }

    private static void everyVesselTips(GameTestHelper helper) {
        for (PartType type : GlasswareTypes.all()) {
            InteriorProfile profile = Vessel.profile(type);
            if (profile == null || type.has(PartTraits.HANDHELD)) {
                continue;
            }
            for (Vector3f axis : List.of(new Vector3f(1, 0, 0), new Vector3f(0, 0, 1))) {
                float some = LiquidGeometry.pourTilt(profile, type.width(), type.depth(), 1, 0.3, axis);
                float all = LiquidGeometry.pourTilt(profile, type.width(), type.depth(), 1, 1, axis);
                helper.assertTrue(Math.toDegrees(some) > 5, GlasswareTypes.name(type) + " barely tips to pour a third: " + Math.toDegrees(some) + "°");
                helper.assertTrue(Math.toDegrees(all) > 45 && all > some, GlasswareTypes.name(type) + " doesn't tip far to pour it all: " + Math.toDegrees(all) + "°");
            }
        }
        helper.succeed();
    }

    private static void corkFits(GameTestHelper helper) {
        AABB cork = ModelBoxes.bounds("cork.json");
        helper.assertTrue(cork != null, "the cork model couldn't be read");
        for (PartType type : GlasswareTypes.all()) {
            if (!Closures.fits(type, Closures.CORK) || Vessel.profile(type) == null) {
                continue;
            }
            float mouth = Vessel.profile(type).mouthHalf() * 2;
            helper.assertTrue(Math.abs(mouth - cork.getXsize()) < 0.5 && Math.abs(mouth - cork.getZsize()) < 0.5,
                    GlasswareTypes.name(type) + "'s mouth is " + mouth + " px across but the cork is " + cork.getXsize() + "x" + cork.getZsize());
        }
        helper.succeed();
    }
}
