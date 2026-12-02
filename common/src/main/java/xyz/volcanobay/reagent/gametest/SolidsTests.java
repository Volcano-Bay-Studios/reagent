package xyz.volcanobay.reagent.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import xyz.volcanobay.empiric.api.atmosphere.Volume;
import xyz.volcanobay.empiric.api.chemistry.Chemical;
import xyz.volcanobay.empiric.api.chemistry.ChemicalRegistry;
import xyz.volcanobay.empiric.api.chemistry.sim.VolumeSimulation;
import xyz.volcanobay.empiric.api.oct.OctLevel;
import xyz.volcanobay.empiric.api.part.PartType;
import xyz.volcanobay.empiric.api.part.Parts;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.empiric.api.part.Placement;
import xyz.volcanobay.empiric.api.part.Spot;
import xyz.volcanobay.empiric.api.part.Workspace;
import xyz.volcanobay.reagent.item.ChemicalSolidItem;
import xyz.volcanobay.reagent.system.glass.traits.Filter;
import xyz.volcanobay.reagent.system.glass.GlasswareTypes;
import xyz.volcanobay.reagent.system.glass.Liquids;
import xyz.volcanobay.reagent.system.glass.Pouring;
import xyz.volcanobay.reagent.system.glass.SolidForms;
import xyz.volcanobay.reagent.system.glass.Solids;
import xyz.volcanobay.reagent.core.ReagentComponents.Solid;

import java.util.List;

final class SolidsTests {

    private SolidsTests() {
    }

    static List<TestFunction> tests() {
        return List.of(
                ReagentTests.test("solids_round_trip", SolidsTests::roundTrip),
                ReagentTests.test("bucket_needs_room", SolidsTests::bucketNeedsRoom),
                ReagentTests.test("casein_curdles_and_scoops", SolidsTests::caseinChain),
                ReagentTests.test("filter_catches_solids", SolidsTests::filter));
    }

    private static Chemical chemical(GameTestHelper helper, String id) {
        Chemical chemical = ChemicalRegistry.getChemical("empiric:" + id);
        helper.assertTrue(chemical != null, "empiric:" + id + " isn't loaded");
        return chemical;
    }

    private static double solid(ItemStack vessel, Chemical chemical) {
        double[] moles = new double[1];
        Liquids.modify(vessel, GlasswareTypes.BEAKER, volume -> moles[0] = volume.getChemicalAmount(chemical, Volume.State.SOLID));
        return moles[0];
    }

    private static void roundTrip(GameTestHelper helper) {
        Chemical sulfur = chemical(helper, "sulfur");
        ItemStack beaker = ReagentTests.stack(GlasswareTypes.BEAKER);
        Liquids.modify(beaker, GlasswareTypes.BEAKER, volume -> volume.addChemical(sulfur, 0.12, Volume.State.SOLID));
        helper.assertTrue(Solids.hasSolid(beaker), "a beaker holding sulfur has no solid");

        ItemStack scooped = Solids.scoop(beaker, GlasswareTypes.BEAKER);
        Solid component = ChemicalSolidItem.solid(scooped);
        helper.assertTrue(component != null && component.chemical().equals("empiric:sulfur"), "the scoop isn't sulfur: " + scooped);
        helper.assertTrue(component.form().equals(SolidForms.POWDER.id.getPath()), "sulfur should come out as powder, not " + component.form());
        helper.assertTrue(Math.abs(component.moles() - SolidForms.POWDER.scoopMoles) < 1.0E-9, "a scoop took " + component.moles() + " mol");
        helper.assertTrue(Math.abs(solid(beaker, sulfur) - (0.12 - component.moles())) < 1.0E-9, "the beaker kept the wrong amount");

        helper.assertTrue(Solids.insert(beaker, GlasswareTypes.BEAKER, scooped), "the scoop didn't go back in");
        helper.assertTrue(Math.abs(solid(beaker, sulfur) - 0.12) < 1.0E-9, "the round trip changed the amount: " + solid(beaker, sulfur));

        ItemStack empty = ReagentTests.stack(GlasswareTypes.BEAKER);
        helper.assertTrue(Solids.scoop(empty, GlasswareTypes.BEAKER).isEmpty(), "an empty beaker gave a scoop");
        helper.succeed();
    }

    private static void bucketNeedsRoom(GameTestHelper helper) {
        ItemStack beaker = ReagentTests.stack(GlasswareTypes.BEAKER);
        ItemStack bucket = new ItemStack(Items.MILK_BUCKET);
        helper.assertTrue(Solids.isChemical(bucket), "milk isn't made of chemicals");
        helper.assertTrue(!Solids.insert(beaker, GlasswareTypes.BEAKER, bucket), "a bucket of milk went into a 250 mL beaker");
        helper.assertTrue(Liquids.liquidMl(beaker) < 0.01, "a refused bucket left liquid behind");
        helper.assertTrue(!Solids.isChemical(new ItemStack(Items.STICK)), "a stick is made of chemicals");
        helper.succeed();
    }

    private static void caseinChain(GameTestHelper helper) {
        Chemical casein = chemical(helper, "casein");
        Chemical protein = chemical(helper, "milk_protein");
        Chemical acid = chemical(helper, "acetic_acid");
        ItemStack beaker = ReagentTests.stack(GlasswareTypes.BEAKER);
        Liquids.modify(beaker, GlasswareTypes.BEAKER, volume -> {
            Liquids.addLiquid(volume, Liquids.water(), 100);
            Liquids.addLiquid(volume, protein, 5);
            Liquids.addLiquid(volume, acid, 5);
            volume.setTemperature(333.15);
            for (int i = 0; i < 120; i++) {
                VolumeSimulation.step(volume, 1, 0.5);
            }
        });
        helper.assertTrue(solid(beaker, casein) > 0.01, "the warm stirred milk didn't curdle, casein is " + solid(beaker, casein));

        ItemStack scooped = Solids.scoop(beaker, GlasswareTypes.BEAKER);
        Solid component = ChemicalSolidItem.solid(scooped);
        helper.assertTrue(component != null && component.chemical().equals("empiric:casein"), "the scoop isn't casein: " + scooped);
        helper.assertTrue(component.form().equals(SolidForms.HARD.id.getPath()), "casein should come out hard, not " + component.form());
        helper.succeed();
    }

    private static Piece find(ServerLevel level, BlockPos host, PartType type) {
        return ReagentTests.first(ReagentTests.pieces(level, host), type);
    }

    private static void filter(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Chemical casein = chemical(helper, "casein");
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        Placement.Result alone = Placement.find(level, GlasswareTypes.FILTER, ReagentTests.onTop(host.below(), 8, 8), Direction.NORTH);
        helper.assertTrue(!alone.ok() && alone.failure() == Filter.NO_FUNNEL, "filter paper shouldn't stand on its own: " + alone);

        helper.assertTrue(ReagentTests.place(level, new Spot(host, 2, 0, 2), GlasswareTypes.BEAKER), "beaker wasn't placed");
        Piece beaker = find(level, host, GlasswareTypes.BEAKER);
        Placement.Result funnelSpot = Placement.find(level, GlasswareTypes.FUNNEL, ReagentTests.onPiece(host, beaker), Direction.NORTH);
        helper.assertTrue(funnelSpot.ok() && ReagentTests.place(level, funnelSpot.spot(), GlasswareTypes.FUNNEL), "funnel wasn't placed: " + funnelSpot);
        Piece funnel = find(level, host, GlasswareTypes.FUNNEL);
        Placement.Result filterSpot = Placement.find(level, GlasswareTypes.FILTER, ReagentTests.onPiece(host, funnel), Direction.NORTH);
        helper.assertTrue(filterSpot.ok() && ReagentTests.place(level, filterSpot.spot(), GlasswareTypes.FILTER), "filter paper wasn't placed in the funnel: " + filterSpot);
        Workspace workspace = Workspace.of(OctLevel.get(level), host);
        Piece filter = find(level, host, GlasswareTypes.FILTER);
        helper.assertTrue(Filter.host(workspace, filter) != null && Filter.catching(workspace, workspace.find(beaker.id)) != null, "the filter and funnel should know each other");

        ServerPlayer player = ReagentTests.player(helper, GameType.SURVIVAL);
        player.setPos(host.getX() + 0.5, host.getY(), host.getZ() + 0.5);
        ItemStack cylinder = ReagentTests.stack(GlasswareTypes.GRADUATED_CYLINDER);
        Liquids.modify(cylinder, GlasswareTypes.GRADUATED_CYLINDER, volume -> {
            Liquids.addLiquid(volume, Liquids.water(), 20);
            volume.addChemical(casein, 0.2, Volume.State.SOLID);
        });
        player.setItemInHand(InteractionHand.MAIN_HAND, cylinder);
        double moved = Pouring.transfer(player, host, beaker.id, InteractionHand.MAIN_HAND, 20);
        helper.assertTrue(Math.abs(moved - 20) < 0.01, "the liquid should pour through the filter, poured " + moved);
        helper.assertTrue(Math.abs(Liquids.liquidMl(workspace.find(beaker.id).stack) - 20) < 0.01, "the beaker should hold the filtrate");

        double[] caught = new double[1];
        double[] through = new double[1];
        Liquids.modify(find(level, host, GlasswareTypes.FILTER).stack, GlasswareTypes.FILTER, volume -> caught[0] = volume.getChemicalAmount(casein, Volume.State.SOLID));
        Liquids.modify(find(level, host, GlasswareTypes.BEAKER).stack, GlasswareTypes.BEAKER, volume -> through[0] = volume.getChemicalAmount(casein, Volume.State.SOLID));
        helper.assertTrue(Math.abs(caught[0] - 0.2 * Liquids.SUSPENDED) < 1.0E-9, "the filter caught " + caught[0] + " mol of casein");
        helper.assertTrue(through[0] < 1.0E-9, "casein got through the filter: " + through[0]);
        ItemStack residue = Solids.scoop(find(level, host, GlasswareTypes.FILTER).stack, GlasswareTypes.FILTER);
        helper.assertTrue(ChemicalSolidItem.solid(residue) != null, "nothing could be scooped off the filter");

        Parts.remove(level, host, funnel.id);
        Placement.settle(level, host);
        helper.assertTrue(ReagentTests.dropped(level, host, GlasswareTypes.FILTER), "the filter should fall once its funnel is gone");
        helper.succeed();
    }
}
