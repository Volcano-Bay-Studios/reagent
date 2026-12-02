package xyz.volcanobay.reagent.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.empiric.api.atmosphere.Volume;
import xyz.volcanobay.empiric.api.atmosphere.VolumeHelper;
import xyz.volcanobay.empiric.api.atmosphere.volume.ItemVolume;
import xyz.volcanobay.empiric.api.chemistry.Chemical;
import xyz.volcanobay.empiric.api.chemistry.ChemicalRegistry;
import xyz.volcanobay.empiric.api.oct.OctLevel;
import xyz.volcanobay.empiric.api.oct.OctPos;
import xyz.volcanobay.empiric.system.AtmosphereSystem;
import xyz.volcanobay.empiric.system.TemperatureSystem;
import xyz.volcanobay.empiric.api.part.PartOctEntity;
import xyz.volcanobay.empiric.api.part.PartType;
import xyz.volcanobay.empiric.api.part.Parts;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.empiric.api.part.Spot;
import xyz.volcanobay.reagent.item.ChemicalSolidItem;
import xyz.volcanobay.reagent.system.glass.ClosureType;
import xyz.volcanobay.reagent.system.glass.traits.EquipmentTooltip;
import xyz.volcanobay.reagent.system.glass.Closures;
import xyz.volcanobay.reagent.system.glass.GlasswareTypes;
import xyz.volcanobay.reagent.system.glass.traits.HeaterSpec;
import xyz.volcanobay.reagent.system.glass.Liquids;
import xyz.volcanobay.reagent.system.glass.ReagentTraits;
import xyz.volcanobay.reagent.system.glass.SolidForms;
import xyz.volcanobay.reagent.system.glass.Solids;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;
import xyz.volcanobay.reagent.system.glass.VesselState;
import xyz.volcanobay.reagent.system.glass.sim.HeaterBehavior;
import xyz.volcanobay.reagent.system.glass.sim.VesselBehavior;
import xyz.volcanobay.reagent.core.ReagentComponents;
import xyz.volcanobay.reagent.core.ReagentItems;

import java.util.List;
import java.util.function.Consumer;

import static xyz.volcanobay.reagent.gametest.ReagentTests.spot;
import static xyz.volcanobay.reagent.gametest.ReagentTests.stack;
import static xyz.volcanobay.reagent.gametest.ReagentTests.test;

final class SimulationTests {

    private static final double R = 8.314;

    private SimulationTests() {
    }

    static List<TestFunction> tests() {
        return List.of(
                test("vessel_warms_and_boils_on_hot_cell", SimulationTests::warmsAndBoils),
                test("water_boils_on_hot_plate", SimulationTests::boilsOnHotPlate),
                test("pipet_draw_keeps_boiling_flask_hot", SimulationTests::pipetDrawKeepsBoilingFlask),
                test("pouring_from_boiling_keeps_temperature", SimulationTests::pouringFromBoilingKeepsTemperature),
                test("tooltip_contents_fold_and_sort", SimulationTests::tooltipContents),
                test("vessel_cools_to_its_surroundings", SimulationTests::coolsDown),
                test("vessel_headspace_filled", SimulationTests::headspaceFilled),
                test("open_vessel_exchanges_gas", SimulationTests::openExchanges),
                test("sealed_vessel_keeps_gas", SimulationTests::sealedKeepsGas),
                test("film_tears_under_pressure", SimulationTests::filmTears),
                test("film_tears_when_hot", SimulationTests::filmTearsHot),
                test("cork_pops_and_drops", SimulationTests::corkPops),
                test("cork_holds_vacuum", SimulationTests::corkHoldsVacuum),
                test("delivery_tube_condenses_in_receiver", SimulationTests::deliveryTube),
                test("dish_dries_brine_to_crystals", SimulationTests::dishDries),
                test("bunsen_burner_outheats_hot_plate", SimulationTests::burnerRange),
                test("vessel_sync_throttled", SimulationTests::syncThrottled));
    }

    private record Placed(ServerLevel level, BlockPos host, Piece piece, PartOctEntity entity) {
        void step(int times) {
            for (int i = 0; i < times; i++) {
                VesselBehavior.step(entity, piece);
            }
        }

        ItemVolume volume() {
            return VolumeHelper.getItemVolume(piece.stack);
        }

        OctPos cell() {
            return VesselBehavior.cell(host, piece);
        }

        Volume air() {
            return VesselBehavior.air(level, host, piece);
        }

        double gaugeKpa() {
            return (volume().getGasPressure() - air().getGasPressure()) / 1000;
        }
    }

    private static Chemical chemical(GameTestHelper helper, String id) {
        Chemical chemical = ChemicalRegistry.getChemical(id);
        helper.assertTrue(chemical != null, id + " isn't loaded");
        return chemical;
    }

    private static Placed place(GameTestHelper helper, PartType type, double waterMl, @Nullable ClosureType closure, Consumer<ItemVolume> setup) {
        ServerLevel level = helper.getLevel();
        Chemical water = chemical(helper, "empiric:water");
        ItemStack stack = stack(type);
        Liquids.modify(stack, type, volume -> {
            if (waterMl > 0) {
                Liquids.addLiquid(volume, water, waterMl);
            }
            setup.accept(volume);
        });
        if (closure != null) {
            helper.assertTrue(Closures.apply(stack, type, closure), "couldn't seal the " + GlasswareTypes.name(type));
        }
        Spot spot = spot(helper, 1, 6, 0, 6);
        Piece piece = Parts.place(level, spot, type, stack);
        helper.assertTrue(piece != null, "the " + GlasswareTypes.name(type) + " wasn't placed");
        PartOctEntity entity = Parts.entity(OctLevel.get(level), spot.host(), piece.anchor());
        helper.assertTrue(entity != null, "the placed piece has no entity");
        return new Placed(level, spot.host(), piece, entity);
    }

    private static double outside(GameTestHelper helper) {
        return AtmosphereSystem.levelAtmosphere(helper.getLevel()).pressure * 1000;
    }

    private static void gas(Volume volume, Chemical chemical, double pascal) {
        volume.addChemical(chemical, pascal * volume.getGasSpace() / (R * volume.getTemperature()), Volume.State.GAS);
    }

    private static double celsius(Placed placed) {
        return placed.volume().getTemperature() - 273.15;
    }

    private static void warmsAndBoils(GameTestHelper helper) {
        Placed placed = place(helper, GlasswareTypes.BEAKER, 200, null, volume -> {
        });
        double before = Liquids.liquidMl(placed.piece().stack);
        boolean boiled = false;
        for (int i = 0; i < 240; i++) {
            TemperatureSystem.set(placed.level(), placed.cell(), 2000);
            placed.step(1);
            boiled |= placed.piece().runtime.has(VesselState.BOILING);
        }
        double celsius = celsius(placed);
        helper.assertTrue(celsius > 99 && celsius < 102, "water on a 200 °C cell should sit at its boiling point after two minutes, it is " + celsius);
        helper.assertTrue(boiled, "the vessel never showed it was boiling");
        double after = Liquids.liquidMl(placed.piece().stack);
        helper.assertTrue(after < before - 1, "no water boiled off: " + before + " mL then " + after + " mL");
        helper.assertTrue(Math.abs(placed.gaugeKpa()) < 5, "an open boiling beaker built up " + placed.gaugeKpa() + " kPa");
        helper.succeed();
    }

    private static void boilsOnHotPlate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Spot plateSpot = spot(helper, 1, 3, 0, 1);
        Piece plate = Parts.place(level, plateSpot, GlasswareTypes.HOT_PLATE, stack(GlasswareTypes.HOT_PLATE));
        helper.assertTrue(plate != null, "the hot plate wasn't placed");
        HeaterBehavior.set(level, plateSpot.host(), plate, new ReagentComponents.Heater(true, 350));
        Chemical water = chemical(helper, "empiric:water");
        ItemStack stack = stack(GlasswareTypes.BEAKER);
        Liquids.modify(stack, GlasswareTypes.BEAKER, volume -> Liquids.addLiquid(volume, water, 200));
        Spot spot = new Spot(plateSpot.host(), 6, plate.maxY(), 7);
        Piece piece = Parts.place(level, spot, GlasswareTypes.BEAKER, stack);
        helper.assertTrue(piece != null, "the beaker wasn't placed on the hot plate");
        Placed placed = new Placed(level, spot.host(), piece, Parts.entity(OctLevel.get(level), spot.host(), piece.anchor()));
        double before = Liquids.liquidMl(piece.stack);
        boolean boiled = false;
        for (int i = 0; i < 360; i++) {
            TemperatureSystem.set(level, placed.cell(), TemperatureSystem.ambient(level));
            placed.step(1);
            boiled |= piece.runtime.has(VesselState.BOILING);
        }
        double celsius = celsius(placed);
        helper.assertTrue(boiled, "water on a hot plate at 350 °C never boiled, it reached " + celsius + " °C");
        helper.assertTrue(celsius > 99 && celsius < 102, "boiling water should sit at its boiling point, it is " + celsius);
        helper.assertTrue(Liquids.liquidMl(piece.stack) < before - 1, "no water boiled off");

        HeaterBehavior.set(level, plateSpot.host(), plate, new ReagentComponents.Heater(true, 60));
        Liquids.modify(piece.stack, GlasswareTypes.BEAKER, volume -> volume.setTemperature(293.15));
        placed.step(600);
        celsius = celsius(placed);
        helper.assertTrue(celsius > 55 && celsius < 61, "a hot plate set to 60 °C should hold the water near 60 °C, it is " + celsius);
        helper.succeed();
    }

    private static void tooltipContents(GameTestHelper helper) {
        Chemical argon = chemical(helper, "empiric:argon");
        Placed open = place(helper, GlasswareTypes.BEAKER, 100, null, volume -> gas(volume, argon, 20_000));
        List<EquipmentTooltip.Line> folded = EquipmentTooltip.lines(open.piece(), false);
        List<EquipmentTooltip.Line> unfolded = EquipmentTooltip.lines(open.piece(), true);
        helper.assertTrue(folded.stream().noneMatch(line -> line.text.toLowerCase().contains("water")), "the chemicals show without crouching: " + folded);
        helper.assertTrue(folded.stream().anyMatch(line -> line.hint != null), "the folded section should carry the crouch hint: " + folded);
        helper.assertTrue(unfolded.stream().anyMatch(line -> line.text.toLowerCase().contains("water")), "unfolding should list the water: " + unfolded);
        helper.assertTrue(unfolded.stream().noneMatch(line -> line.text.toLowerCase().contains("argon")), "gas in an open vessel shouldn't be listed: " + unfolded);

        Placed sealed = placed(helper, GlasswareTypes.ERLENMEYER_FLASK, Closures.CORK, argon, 20_000);
        Liquids.modify(sealed.piece().stack, GlasswareTypes.ERLENMEYER_FLASK, volume -> Liquids.addLiquid(volume, chemical(helper, "empiric:water"), 100));
        List<EquipmentTooltip.Line> lines = EquipmentTooltip.lines(sealed.piece(), true);
        int water = -1;
        int gas = -1;
        for (int i = 0; i < lines.size(); i++) {
            String text = lines.get(i).text.toLowerCase();
            if (text.contains("water")) {
                water = i;
            } else if (text.contains("argon")) {
                gas = i;
            }
        }
        helper.assertTrue(water >= 0 && gas >= 0, "a sealed vessel should list its water and gas: " + lines);
        helper.assertTrue(water < gas, "the larger amount should come first: " + lines);
        helper.succeed();
    }

    private static void pouringFromBoilingKeepsTemperature(GameTestHelper helper) {
        Placed placed = place(helper, GlasswareTypes.BEAKER, 200, null, volume -> {
        });
        for (int i = 0; i < 240; i++) {
            TemperatureSystem.set(placed.level(), placed.cell(), 2000);
            placed.step(1);
        }
        double before = celsius(placed);
        ItemVolume sink = new ItemVolume(0.25);
        sink.setTemperature(293.15);
        Liquids.modify(placed.piece().stack, GlasswareTypes.BEAKER, volume -> Liquids.pour(volume, sink, 100));
        placed.step(1);
        double after = celsius(placed);
        helper.assertTrue(Math.abs(after - before) < 1, "taking liquid out of a boiling beaker changed it from " + before + " to " + after + " °C");
        helper.assertTrue(Math.abs(placed.gaugeKpa()) < 5, "the space the liquid left should fill with air, it is " + placed.gaugeKpa() + " kPa off");
        helper.succeed();
    }

    private static void pipetDrawKeepsBoilingFlask(GameTestHelper helper) {
        Placed placed = place(helper, GlasswareTypes.ERLENMEYER_FLASK, 60, null, volume -> {
        });
        for (int i = 0; i < 90; i++) {
            TemperatureSystem.set(placed.level(), placed.cell(), 2000);
            placed.step(1);
        }
        double before = celsius(placed);
        helper.assertTrue(placed.piece().runtime.has(VesselState.BOILING), "the flask should be boiling, it is at " + before + " °C");
        ItemStack pipet = stack(GlasswareTypes.PIPET);
        double load = Math.min(Vessel.capacityMl(GlasswareTypes.PIPET), 10);
        Liquids.modify(pipet, GlasswareTypes.PIPET, to -> Liquids.modify(placed.piece().stack, GlasswareTypes.ERLENMEYER_FLASK, from -> Liquids.pour(from, to, load)));
        placed.step(1);
        double after = celsius(placed);
        helper.assertTrue(Math.abs(after - before) < 0.5, "drawing from a boiling flask moved it from " + before + " to " + after + " °C");
        double[] drawn = new double[1];
        Liquids.modify(pipet, GlasswareTypes.PIPET, volume -> drawn[0] = volume.getTemperature() - 273.15);
        helper.assertTrue(Math.abs(drawn[0] - before) < 0.5, "the liquid in the pipet should be as hot as the flask was (" + before + "), it is " + drawn[0] + " °C");
        helper.succeed();
    }

    private static void coolsDown(GameTestHelper helper) {
        Placed placed = place(helper, GlasswareTypes.BEAKER, 200, null, volume -> volume.setTemperature(353.15));
        int ambient = TemperatureSystem.ambient(placed.level());
        double cell = ambient / 10.0;
        double air = placed.air().getTemperature() - 273.15;
        for (int i = 0; i < 900; i++) {
            TemperatureSystem.set(placed.level(), placed.cell(), ambient);
            placed.step(1);
        }
        double celsius = celsius(placed);
        helper.assertTrue(celsius > Math.min(cell, air) - 1 && celsius < Math.max(cell, air) + 1,
                "hot water should cool to between its cell (" + cell + ") and the air (" + air + "), it is " + celsius);
        helper.succeed();
    }

    private static void headspaceFilled(GameTestHelper helper) {
        Placed placed = place(helper, GlasswareTypes.BEAKER, 100, null, volume -> {
        });
        helper.assertTrue(placed.volume().getStateTotal(Volume.State.GAS) == 0, "the beaker started with gas");
        placed.step(1);
        helper.assertTrue(Math.abs(placed.gaugeKpa()) < 1, "the space over the water should hold air at the outside pressure, it is " + placed.gaugeKpa() + " kPa off");
        helper.succeed();
    }

    private static void openExchanges(GameTestHelper helper) {
        Chemical argon = chemical(helper, "empiric:argon");
        Placed placed = place(helper, GlasswareTypes.BEAKER, 0, null, volume -> gas(volume, argon, 200_000));
        double before = placed.volume().getChemicalAmount(argon, Volume.State.GAS);
        placed.step(120);
        double after = placed.volume().getChemicalAmount(argon, Volume.State.GAS);
        helper.assertTrue(Math.abs(placed.gaugeKpa()) < 1, "an open beaker should vent to the outside pressure, it is " + placed.gaugeKpa() + " kPa off");
        helper.assertTrue(after < before * 0.2, "the argon didn't leave the open beaker: " + before + " mol then " + after);
        helper.succeed();
    }

    private static void sealedKeepsGas(GameTestHelper helper) {
        Chemical argon = chemical(helper, "empiric:argon");
        Placed placed = place(helper, GlasswareTypes.ERLENMEYER_FLASK, 0, Closures.CORK, volume -> gas(volume, argon, 200_000));
        double before = placed.volume().getChemicalAmount(argon, Volume.State.GAS);
        placed.step(120);
        double after = placed.volume().getChemicalAmount(argon, Volume.State.GAS);
        helper.assertTrue(Closures.get(placed.piece().stack) == Closures.CORK, "a cork at 1 atm over gave way");
        helper.assertTrue(Math.abs(after - before) < before * 1.0E-6, "gas got through the cork: " + before + " mol then " + after);
        helper.succeed();
    }

    private static void filmTears(GameTestHelper helper) {
        Chemical argon = chemical(helper, "empiric:argon");
        Placed low = place(helper, GlasswareTypes.BEAKER, 100, Closures.FILM, volume -> gas(volume, argon, outside(helper) + 10_000));
        low.step(1);
        helper.assertTrue(Closures.get(low.piece().stack) == Closures.FILM, "film should hold 10 kPa");

        Placed high = placed(helper, GlasswareTypes.BEAKER, Closures.FILM, argon, outside(helper) + 50_000);
        high.step(1);
        helper.assertTrue(Closures.get(high.piece().stack) == null, "film should tear at 50 kPa");
        helper.assertTrue(Math.abs(high.gaugeKpa()) < 1, "a torn film should let the pressure out");
        helper.succeed();
    }

    private static Placed placed(GameTestHelper helper, PartType type, ClosureType closure, Chemical gas, double pascal) {
        ServerLevel level = helper.getLevel();
        ItemStack stack = stack(type);
        Liquids.modify(stack, type, volume -> gas(volume, gas, pascal));
        Closures.apply(stack, type, closure);
        Spot spot = spot(helper, 2, 6, 0, 6);
        Piece piece = Parts.place(level, spot, type, stack);
        helper.assertTrue(piece != null, "the second " + GlasswareTypes.name(type) + " wasn't placed");
        return new Placed(level, spot.host(), piece, Parts.entity(OctLevel.get(level), spot.host(), piece.anchor()));
    }

    private static void filmTearsHot(GameTestHelper helper) {
        Chemical argon = chemical(helper, "empiric:argon");
        Placed placed = place(helper, GlasswareTypes.BEAKER, 100, Closures.FILM, volume -> {
            volume.setTemperature(373.15 + 20);
            gas(volume, argon, outside(helper));
        });
        placed.step(1);
        helper.assertTrue(Closures.get(placed.piece().stack) == null, "film over 100 °C water should give way");
        helper.succeed();
    }

    private static void corkPops(GameTestHelper helper) {
        Chemical argon = chemical(helper, "empiric:argon");
        Placed placed = place(helper, GlasswareTypes.ERLENMEYER_FLASK, 0, Closures.CORK, volume -> gas(volume, argon, outside(helper) + 200_000));
        placed.step(1);
        helper.assertTrue(Closures.get(placed.piece().stack) == null, "a cork at 200 kPa over should pop");
        List<ItemEntity> corks = placed.level().getEntitiesOfClass(ItemEntity.class, new AABB(placed.host()).inflate(1),
                item -> item.getItem().is(ReagentItems.CORK.get()));
        helper.assertTrue(corks.size() == 1, "the popped cork should drop as an item, found " + corks.size());
        helper.assertTrue(corks.get(0).getDeltaMovement().y > 0, "the cork should fly up");
        helper.assertTrue(Math.abs(placed.gaugeKpa()) < 1, "the pressure should vent when the cork pops");
        helper.succeed();
    }

    private static void corkHoldsVacuum(GameTestHelper helper) {
        Chemical argon = chemical(helper, "empiric:argon");
        Placed corked = place(helper, GlasswareTypes.ERLENMEYER_FLASK, 0, Closures.CORK, volume -> gas(volume, argon, 30_000));
        corked.step(4);
        helper.assertTrue(Closures.get(corked.piece().stack) == Closures.CORK, "a cork should hold a vacuum");
        helper.assertTrue(corked.piece().runtime.has(VesselState.VACUUM), "the flask should show it's under vacuum");

        Placed filmed = placed(helper, GlasswareTypes.BEAKER, Closures.FILM, argon, 30_000);
        filmed.step(1);
        helper.assertTrue(Closures.get(filmed.piece().stack) == null, "film should be pulled in and tear under a strong vacuum");
        helper.succeed();
    }

    private static void syncThrottled(GameTestHelper helper) {
        Placed placed = place(helper, GlasswareTypes.BEAKER, 100, null, volume -> {
        });
        placed.step(1);
        VesselState runtime = VesselState.of(placed.piece());
        long synced = runtime.lastSync;
        double ml = runtime.syncedMl;
        helper.assertTrue(ml >= 0, "the first step should sync the vessel");
        placed.step(5);
        helper.assertTrue(runtime.syncedMl == ml && runtime.lastSync == synced, "a vessel that didn't change was synced again");
        helper.succeed();
    }

    private static Placed placeAt(GameTestHelper helper, PartType type, double waterMl, @Nullable ClosureType closure, Spot spot) {
        ServerLevel level = helper.getLevel();
        ItemStack stack = stack(type);
        Liquids.modify(stack, type, volume -> {
            if (waterMl > 0) {
                Liquids.addLiquid(volume, chemical(helper, "empiric:water"), waterMl);
            }
        });
        if (closure != null) {
            helper.assertTrue(Closures.apply(stack, type, closure), "couldn't close the " + GlasswareTypes.name(type));
        }
        Piece piece = Parts.place(level, spot, type, stack);
        helper.assertTrue(piece != null, "the " + GlasswareTypes.name(type) + " wasn't placed");
        PartOctEntity entity = Parts.entity(OctLevel.get(level), spot.host(), piece.anchor());
        helper.assertTrue(entity != null, "the placed piece has no entity");
        return new Placed(level, spot.host(), piece, entity);
    }

    private static void deliveryTube(GameTestHelper helper) {
        Placed source = placeAt(helper, GlasswareTypes.ERLENMEYER_FLASK, 25, Closures.TUBE, spot(helper, 1, 6, 0, 6));
        Placed receiver = placeAt(helper, GlasswareTypes.BEAKER, 50, null, spot(helper, 0, 14, 0, 6));
        double before = Liquids.liquidMl(receiver.piece().stack);
        double lowest = Double.POSITIVE_INFINITY;
        double highest = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < 600; i++) {
            TemperatureSystem.set(source.level(), source.cell(), 2000);
            double gauge = source.gaugeKpa();
            if (i >= 300) {
                lowest = Math.min(lowest, gauge);
                highest = Math.max(highest, gauge);
            }
            double celsius = celsius(source);
            source.step(1);
            receiver.step(1);
            helper.assertTrue(Closures.get(source.piece().stack) == Closures.TUBE, "the delivery cork gave way at step " + i + " (gauge before " + gauge + " kPa, " + celsius + " C, after " + source.gaugeKpa() + " kPa, " + celsius(source) + " C)");
        }
        double distilled = Liquids.liquidMl(receiver.piece().stack);
        helper.assertTrue(Closures.get(source.piece().stack) == Closures.TUBE, "the delivery cork should hold while it vents");
        helper.assertTrue(distilled > before + 5, "steam through the tube should condense in the beaker, it holds " + distilled + " mL; flask has " + Liquids.liquidMl(source.piece().stack) + " mL at " + celsius(source) + " C, receiver gas water " + receiver.volume().getChemicalAmount(chemical(helper, "empiric:water"), Volume.State.GAS) + " mol at " + celsius(receiver) + " C");
        helper.assertTrue(Math.abs(source.gaugeKpa()) < 50, "a vented flask built up " + source.gaugeKpa() + " kPa");
        helper.assertTrue(highest < 3 * VesselBehavior.TUBE_RELIEF_KPA && highest - lowest < 2 * VesselBehavior.TUBE_RELIEF_KPA,
                "a boiling vented flask's pressure should hold steady, it swung from " + lowest + " to " + highest + " kPa");
        helper.succeed();
    }

    private static void dishDries(GameTestHelper helper) {
        Chemical salt = chemical(helper, "empiric:sodium_chloride");
        Placed dish = placeAt(helper, GlasswareTypes.EVAPORATING_DISH, 30, null, spot(helper, 1, 1, 0, 1));
        Liquids.modify(dish.piece().stack, dish.piece().type, volume -> volume.addChemical(salt, 0.1, Volume.State.SOLID));
        for (int i = 0; i < 600; i++) {
            TemperatureSystem.set(dish.level(), dish.cell(), 2000);
            dish.step(1);
        }
        helper.assertTrue(Liquids.liquidMl(dish.piece().stack) < 1, "the brine should have boiled dry, " + Liquids.liquidMl(dish.piece().stack) + " mL is left");
        helper.assertTrue(dish.volume().getChemicalAmount(salt, Volume.State.SOLID) > 0.09, "the salt should be left behind as a solid");
        ItemStack scooped = Solids.scoop(dish.piece().stack, dish.piece().type);
        helper.assertTrue(ChemicalSolidItem.solid(scooped) != null && ChemicalSolidItem.solid(scooped).form().equals(SolidForms.CRYSTAL.id.getPath()),
                "salt should come out as crystals: " + scooped);
        helper.succeed();
    }

    private static void burnerRange(GameTestHelper helper) {
        HeaterSpec plate = GlasswareTypes.HOT_PLATE.get(ReagentTraits.HEATER);
        HeaterSpec burner = GlasswareTypes.BUNSEN_BURNER.get(ReagentTraits.HEATER);
        helper.assertTrue(burner.maxC > plate.maxC, "a burner should get hotter than a hot plate");
        helper.assertTrue(HeaterBehavior.setpointAt(burner, 1) == burner.maxC, "the burner's slider should reach " + burner.maxC);
        helper.succeed();
    }
}
