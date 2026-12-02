package xyz.volcanobay.reagent.gametest;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3i;
import xyz.volcanobay.empiric.api.chemistry.Chemical;
import xyz.volcanobay.empiric.api.oct.OctBlockEntityComplement;
import xyz.volcanobay.empiric.api.oct.OctLevel;
import xyz.volcanobay.empiric.api.oct.OctPos;
import xyz.volcanobay.empiric.gametest.EmpiricTests;
import xyz.volcanobay.empiric.gametest.TestPlayers;
import xyz.volcanobay.empiric.oct.FullOctBlockEntity;
import xyz.volcanobay.empiric.registry.EmpiricBlocks;
import xyz.volcanobay.reagent.core.Constants;
import xyz.volcanobay.empiric.api.part.Workspace;
import xyz.volcanobay.empiric.api.part.PartOctBlock;
import xyz.volcanobay.empiric.api.part.PartOctEntity;
import xyz.volcanobay.empiric.api.part.PartTraits;
import xyz.volcanobay.empiric.api.part.PartType;
import xyz.volcanobay.empiric.api.part.Parts;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.empiric.api.part.Placement;
import xyz.volcanobay.empiric.api.part.PlacementFailure;
import xyz.volcanobay.empiric.api.part.Selection;
import xyz.volcanobay.empiric.api.part.Spot;
import xyz.volcanobay.empiric.api.part.trait.Sockets;
import xyz.volcanobay.empiric.api.part.trait.Controls;
import xyz.volcanobay.reagent.system.glass.Closures;
import xyz.volcanobay.reagent.system.glass.Contents;
import xyz.volcanobay.reagent.system.glass.traits.Funnel;
import xyz.volcanobay.reagent.system.glass.GlasswareTypes;
import xyz.volcanobay.reagent.system.glass.traits.ItemHolder;
import xyz.volcanobay.reagent.system.glass.ItemSizes;
import xyz.volcanobay.reagent.system.glass.Liquids;
import xyz.volcanobay.reagent.system.glass.Pouring;
import xyz.volcanobay.reagent.system.glass.PlacementTurns;
import xyz.volcanobay.reagent.system.glass.ReagentTraits;
import xyz.volcanobay.reagent.item.StirStickItem;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;
import xyz.volcanobay.reagent.system.glass.VesselState;
import xyz.volcanobay.reagent.system.glass.sim.HeaterBehavior;
import xyz.volcanobay.reagent.core.ReagentBlocks;
import xyz.volcanobay.reagent.core.ReagentItems;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

public class ReagentTests {

    private static final String STRUCTURE = Constants.MOD_ID + ":gametest/empty";

    @GameTestGenerator
    public Collection<TestFunction> tests() {
        List<TestFunction> tests = new ArrayList<>(List.of(
                test("many_pieces_in_one_block", ReagentTests::manyPieces),
                test("overlap_is_refused", ReagentTests::overlap),
                test("piece_spans_octants", ReagentTests::spansOctants),
                test("shares_block_with_other_octs", ReagentTests::sharesBlock),
                test("rack_snaps_tubes", ReagentTests::rackSockets),
                test("contents_survive_saving", ReagentTests::saveAndLoad),
                test("legacy_save_keeps_one_copy", ReagentTests::legacyLoad),
                test("bad_entries_are_skipped", ReagentTests::badEntries),
                test("placing_is_all_or_nothing", ReagentTests::atomicPlace),
                test("water_fills_to_capacity", ReagentTests::waterFill),
                test("pouring_between_vessels", ReagentTests::pouring),
                test("items_inside_vessels", ReagentTests::itemsInside),
                test("item_sizes", ReagentTests::itemSizes),
                test("items_on_a_plate", ReagentTests::itemsOnPlate),
                test("breaking_takes_one_piece", ReagentTests::breakOnePiece),
                test("empty_octant_breaks", ReagentTests::orphanBreaks),
                test("replacing_the_block_drops_pieces", ReagentTests::setblockDrops),
                test("explosions_drop_pieces", ReagentTests::explosionDrops),
                test("placement_snaps_to_free_spot", ReagentTests::snapsToFreeSpot),
                test("drops_onto_supports", ReagentTests::dropsToSupport),
                test("no_overhang", ReagentTests::noOverhang),
                test("tall_reaches_block_above", ReagentTests::tooTall),
                test("partial_surface_is_refused", ReagentTests::partialSurface),
                test("settles_when_support_goes", ReagentTests::settles),
                test("falls_off_without_support", ReagentTests::popsOff),
                test("only_flat_equipment_collides", ReagentTests::collision),
                test("creative_placing_uses_the_item", ReagentTests::creativePlace),
                test("pickup_goes_to_the_hand", ReagentTests::pickup),
                test("adventure_cannot_pick_up", ReagentTests::adventure),
                test("full_vessel_lets_items_through", ReagentTests::fullVesselPasses),
                test("rotated_footprint", ReagentTests::rotated),
                test("turned_placement", ReagentTests::turnedPlacement),
                test("placement_turn_snaps", ReagentTests::turnSnaps),
                test("funnel_in_mouth", ReagentTests::funnelInMouth),
                test("plate_pours_through_funnel", ReagentTests::platePoursThroughFunnel),
                test("stirring_needs_stick_and_open_vessel", ReagentTests::stirring),
                test("hot_plate_controls_and_sneak_pickup", ReagentTests::hotPlate)));
        tests.addAll(SimulationTests.tests());
        tests.addAll(SolidsTests.tests());
        tests.addAll(GeometryTests.tests());
        return tests;
    }

    static TestFunction test(String name, Consumer<GameTestHelper> function) {
        return new TestFunction(Constants.MOD_ID, Constants.MOD_ID + "." + name, STRUCTURE, Rotation.NONE, EmpiricTests.TIMEOUT, 0, true, false, 1, 1, false,
                helper -> {
                    floor(helper);
                    function.accept(helper);
                });
    }

    static void floor(GameTestHelper helper) {
        for (int x = 0; x < 4; x++) {
            for (int z = 0; z < 4; z++) {
                helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    static Spot spot(GameTestHelper helper, int blockX, int x, int y, int z) {
        return new Spot(helper.absolutePos(new BlockPos(blockX, 1, 1)), x, y, z);
    }

    static ItemStack stack(PartType type) {
        return new ItemStack(ReagentItems.of(type));
    }

    static boolean place(Level level, Spot spot, PartType type) {
        return Parts.place(level, spot, type, stack(type)) != null;
    }

    static Piece first(Collection<Piece> pieces, PartType type) {
        for (Piece piece : pieces) {
            if (piece.type.id().equals(type.id())) {
                return piece;
            }
        }
        return null;
    }

    static List<Piece> pieces(Level level, BlockPos host) {
        Workspace workspace = Workspace.of(OctLevel.get(level), host);
        return workspace.pieces().stream().filter(workspace::isHome).toList();
    }

    static ServerPlayer player(GameTestHelper helper, GameType mode) {
        return TestPlayers.mock(helper, mode);
    }

    static BlockHitResult topOf(BlockPos host, Piece piece) {
        Vec3 at = Vec3.atLowerCornerOf(host).add((piece.x + piece.width() / 2.0) / 16, piece.maxY() / 16.0, (piece.z + piece.depth() / 2.0) / 16);
        return new BlockHitResult(at, Direction.UP, host, false);
    }

    static BlockHitResult onTop(BlockPos block, double x, double z) {
        return new BlockHitResult(Vec3.atLowerCornerOf(block).add(x / 16, 1, z / 16), Direction.UP, block, false);
    }

    static void look(ServerPlayer player, BlockPos host, Piece piece) {
        Vec3 target = Vec3.atLowerCornerOf(host).add(piece.box().getCenter().scale(1 / 16.0));
        player.setPos(target.x, target.y + 1.2 - player.getEyeHeight(), target.z - 1.5);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, target);
    }

    private static void manyPieces(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OctLevel oct = OctLevel.get(level);
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        Vector3i[] spots = {new Vector3i(0, 0, 0), new Vector3i(5, 0, 0), new Vector3i(0, 0, 6), new Vector3i(9, 0, 9)};
        for (Vector3i at : spots) {
            helper.assertTrue(place(level, new Spot(host, at.x, at.y, at.z), GlasswareTypes.BEAKER), "beaker at " + at.x + "," + at.z + " wasn't placed");
        }
        helper.assertTrue(level.getBlockState(host).is(EmpiricBlocks.OCT_BLOCK.get()), "placing didn't create the oct block");
        helper.assertTrue(pieces(level, host).size() == 4, "expected 4 beakers, found " + pieces(level, host).size());
        helper.assertTrue(oct.getOctState(host, 0).is(ReagentBlocks.GLASSWARE.get()), "octant 0 isn't glassware");
        helper.assertTrue(!level.getBlockState(host).getShape(level, host).isEmpty(), "the block has no shape");
        helper.succeed();
    }

    private static void overlap(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Spot first = spot(helper, 1, 6, 0, 6);
        helper.assertTrue(place(level, first, GlasswareTypes.BEAKER), "first beaker wasn't placed");
        BlockPos host = first.host();
        helper.assertTrue(!Parts.canFit(level, host, GlasswareTypes.BEAKER, 7, 0, 6, 0, null), "an overlapping beaker was allowed");
        helper.assertTrue(Parts.canFit(level, host, GlasswareTypes.BEAKER, 10, 0, 6, 0, null), "a beaker beside the first one was refused");
        helper.assertTrue(place(level, new Spot(host, 14, 0, 6), GlasswareTypes.BEAKER), "a beaker over the block's edge was refused");
        BlockPos east = host.east();
        helper.assertTrue(level.getBlockState(east).is(EmpiricBlocks.OCT_BLOCK.get()) && Parts.isPart(OctLevel.get(level).getOctState(east, 0)),
                "the block the beaker reaches into should hold glassware");
        Workspace beside = Workspace.of(OctLevel.get(level), east);
        helper.assertTrue(beside.pieces().stream().anyMatch(piece -> piece.type.id().equals(GlasswareTypes.BEAKER.id()) && piece.x == -2 && piece.z == 6),
                "the next block should see the beaker 2 px into it");
        helper.assertTrue(!Parts.canFit(level, east, GlasswareTypes.BEAKER, 0, 0, 6, 0, null), "a beaker overlapping one from the next block was allowed");
        helper.assertTrue(Parts.canFit(level, east, GlasswareTypes.BEAKER, 2, 0, 6, 0, null), "a beaker beside one from the next block was refused");
        UUID id = beside.pieces().stream().filter(piece -> piece.x == -2).findFirst().orElseThrow().id;
        helper.assertTrue(!Parts.remove(level, east, id).isEmpty(), "the beaker should be removable from the block it reaches into");
        helper.assertTrue(Workspace.of(OctLevel.get(level), host).find(id) == null && !level.getBlockState(east).is(EmpiricBlocks.OCT_BLOCK.get()),
                "removing it should clear both blocks");
        helper.succeed();
    }

    private static void spansOctants(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OctLevel oct = OctLevel.get(level);
        Spot spot = spot(helper, 1, 6, 0, 6);
        helper.assertTrue(place(level, spot, GlasswareTypes.BEAKER), "beaker wasn't placed");
        List<Integer> cells = Parts.cells(GlasswareTypes.BEAKER, 6, 0, 6);
        helper.assertTrue(cells.size() == 4, "a beaker over the middle should touch 4 octants, not " + cells);
        for (int cell : cells) {
            helper.assertTrue(Parts.isPart(oct.getOctState(spot.host(), cell)), "octant " + cell + " isn't glassware");
        }
        helper.assertTrue(Parts.entity(oct, spot.host(), 0).pieces().size() == 1, "the anchor octant should hold the piece");
        helper.assertTrue(Parts.entity(oct, spot.host(), 1).isEmpty(), "only the anchor octant stores the piece");
        Piece piece = pieces(level, spot.host()).get(0);
        ItemStack taken = Parts.remove(level, spot.host(), piece.id);
        helper.assertTrue(taken.getItem() == ReagentItems.of(GlasswareTypes.BEAKER), "removing returned " + taken);
        helper.assertTrue(level.getBlockState(spot.host()).isAir(), "removing the only piece should leave the block empty");
        helper.succeed();
    }

    private static void sharesBlock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OctLevel oct = OctLevel.get(level);
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        complement(oct, host, 7);
        helper.assertTrue(place(level, new Spot(host, 0, 0, 0), GlasswareTypes.BEAKER), "glassware should fit beside other oct content");
        helper.assertTrue(!Parts.canFit(level, host, GlasswareTypes.BEAKER, 10, 10, 10, 0, null), "glassware was placed over other oct content");
        helper.assertTrue(oct.getOctState(host, 7).is(EmpiricBlocks.OCT_BLOCK_COMPLEMENT.get()), "the other oct content was replaced");
        helper.succeed();
    }

    private static void complement(OctLevel oct, BlockPos host, int octant) {
        oct.setOctState(host, octant, EmpiricBlocks.OCT_BLOCK_COMPLEMENT.get().defaultBlockState());
        if (oct.getOctEntity(host, octant) instanceof OctBlockEntityComplement complement) {
            complement.setSourcePos(new OctPos(host, octant == 0 ? 1 : 0));
        }
    }

    private static void rackSockets(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Spot rack = spot(helper, 1, 0, 0, 4);
        helper.assertTrue(place(level, rack, GlasswareTypes.TEST_TUBE_RACK), "rack wasn't placed");
        BlockPos host = rack.host();
        double top = GlasswareTypes.TEST_TUBE_RACK.height() / 16.0;
        Sockets rackSockets = GlasswareTypes.TEST_TUBE_RACK.get(PartTraits.SOCKETS);
        int sockets = rackSockets.positions().size();
        for (int i = 0; i < sockets; i++) {
            Sockets.Socket socket = rackSockets.positions().get(i);
            Vec3 aim = new Vec3(host.getX() + (rack.x() + socket.x() + 1) / 16.0, host.getY() + top, host.getZ() + (rack.z() + socket.z() + 1) / 16.0);
            Placement.Result result = Placement.find(level, GlasswareTypes.TEST_TUBE, new BlockHitResult(aim, Direction.UP, host, false), Direction.NORTH);
            Spot snapped = result.spot();
            helper.assertTrue(result.ok() && snapped.x() == rack.x() + socket.x() && snapped.z() == rack.z() + socket.z() && snapped.y() == rackSockets.floor(),
                    "tube " + i + " didn't snap into its socket: " + result);
            helper.assertTrue(Parts.place(level, snapped, GlasswareTypes.TEST_TUBE, stack(GlasswareTypes.TEST_TUBE)) != null, "tube " + i + " wasn't placed");
        }
        helper.assertTrue(pieces(level, host).size() == sockets + 1, "expected the rack and " + sockets + " tubes, found " + pieces(level, host).size());
        Placement.settle(level, host);
        helper.assertTrue(pieces(level, host).size() == sockets + 1, "tubes in a rack should stay put when the block settles");
        helper.succeed();
    }

    private static void saveAndLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Chemical water = Liquids.water();
        helper.assertTrue(water != null, "empiric:water isn't loaded");
        Spot spot = new Spot(helper.absolutePos(new BlockPos(1, 1, 1)), 6, 0, 6, 1);
        ItemStack vessel = stack(GlasswareTypes.BEAKER);
        Liquids.modify(vessel, GlasswareTypes.BEAKER, volume -> Liquids.addLiquid(volume, water, 100));
        helper.assertTrue(Parts.place(level, spot, GlasswareTypes.BEAKER, vessel) != null, "beaker wasn't placed");

        FullOctBlockEntity loaded = reload(level, spot.host(), tag -> {
        });
        helper.assertTrue(loaded.getOctEntity(0) instanceof PartOctEntity, "the glassware entity wasn't restored");
        PartOctEntity restored = (PartOctEntity) loaded.getOctEntity(0);
        helper.assertTrue(restored.pieces().size() == 1, "the piece wasn't restored");
        Piece piece = restored.pieces().get(0);
        helper.assertTrue(piece.type.id().equals(GlasswareTypes.BEAKER.id()) && piece.x == 6 && piece.z == 6 && piece.rotation == 1, "the piece moved while saving");
        double ml = Liquids.liquidMl(piece.stack);
        helper.assertTrue(Math.abs(ml - 100) < 0.5, "the beaker should still hold 100 mL, not " + ml);
        helper.succeed();
    }

    private static FullOctBlockEntity reload(ServerLevel level, BlockPos pos, Consumer<CompoundTag> edit) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        CompoundTag tag = blockEntity.saveWithFullMetadata(level.registryAccess());
        edit.accept(tag);
        BlockEntity loaded = BlockEntity.loadStatic(pos, level.getBlockState(pos), tag, level.registryAccess());
        return (FullOctBlockEntity) loaded;
    }

    private static void legacyLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Spot spot = spot(helper, 1, 6, 0, 6);
        helper.assertTrue(place(level, spot, GlasswareTypes.BEAKER), "beaker wasn't placed");
        FullOctBlockEntity loaded = reload(level, spot.host(), tag -> {
            CompoundTag real = tag.getCompound("0").getList("pieces", 10).getCompound(0);
            real.putByte("anchor", (byte) 0);
            for (int octant : new int[]{1, 4, 5}) {
                CompoundTag copy = real.copy();
                copy.remove("stack");
                ListTag list = new ListTag();
                list.add(copy);
                tag.getCompound(Integer.toString(octant)).put("pieces", list);
            }
        });
        int total = 0;
        for (int octant = 0; octant < 8; octant++) {
            if (loaded.getOctEntity(octant) instanceof PartOctEntity entity) {
                total += entity.pieces().size();
            }
        }
        helper.assertTrue(total == 1, "an old save should load as one piece, not " + total);
        helper.succeed();
    }

    private static void badEntries(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Spot spot = spot(helper, 1, 0, 0, 0);
        helper.assertTrue(place(level, spot, GlasswareTypes.BEAKER), "beaker wasn't placed");
        FullOctBlockEntity loaded = reload(level, spot.host(), tag -> {
            ListTag list = tag.getCompound("0").getList("pieces", 10);
            CompoundTag unknown = list.getCompound(0).copy();
            unknown.putString("type", "reagent:no_such_thing");
            list.add(unknown);
            CompoundTag broken = list.getCompound(0).copy();
            broken.putString("type", "::not a location::");
            list.add(broken);
            CompoundTag noId = list.getCompound(0).copy();
            noId.remove("id");
            list.add(noId);
        });
        PartOctEntity entity = (PartOctEntity) loaded.getOctEntity(0);
        helper.assertTrue(entity.pieces().size() == 1, "bad entries should be skipped, not " + entity.pieces().size() + " pieces");
        helper.succeed();
    }

    private static void atomicPlace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OctLevel oct = OctLevel.get(level);
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        complement(oct, host, 1);
        helper.assertTrue(Parts.place(level, new Spot(host, 6, 0, 0), GlasswareTypes.BEAKER, stack(GlasswareTypes.BEAKER)) == null,
                "a beaker reaching into other oct content was placed");
        helper.assertTrue(oct.getOctState(host, 0).isAir(), "a refused piece left glassware behind");
        helper.succeed();
    }

    private static void waterFill(GameTestHelper helper) {
        Chemical water = Liquids.water();
        helper.assertTrue(water != null, "empiric:water isn't loaded");
        ItemStack cylinder = stack(GlasswareTypes.GRADUATED_CYLINDER);
        Liquids.modify(cylinder, GlasswareTypes.GRADUATED_CYLINDER, volume -> Liquids.addLiquid(volume, water, Liquids.freeMl(volume, GlasswareTypes.GRADUATED_CYLINDER)));
        double ml = Liquids.liquidMl(cylinder);
        double full = Vessel.capacityMl(GlasswareTypes.GRADUATED_CYLINDER);
        helper.assertTrue(Math.abs(ml - full) < 0.5, "a full cylinder should hold " + full + " mL, not " + ml);
        helper.assertTrue(Liquids.freeMlOf(cylinder, GlasswareTypes.GRADUATED_CYLINDER) < 0.5, "a full cylinder still has room");
        helper.assertTrue((Liquids.color(cylinder) & 0xffffff) == Liquids.displayColor(water), "the water should be water coloured");

        ServerLevel level = helper.getLevel();
        BlockPos cauldron = helper.absolutePos(new BlockPos(2, 1, 2));
        level.setBlock(cauldron, Blocks.WATER_CAULDRON.defaultBlockState().setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3), Block.UPDATE_ALL);
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        ItemStack beaker = stack(GlasswareTypes.BEAKER);
        player.setItemInHand(InteractionHand.MAIN_HAND, beaker);
        beaker.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, onTop(cauldron, 8, 8)));
        helper.assertTrue(Math.abs(Liquids.liquidMl(beaker) - 250) < 0.5, "an empty beaker should fill to 250 mL from a cauldron, has " + Liquids.liquidMl(beaker));
        helper.assertTrue(level.getBlockState(cauldron).getValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL) == 2, "taking water should lower the cauldron");
        helper.succeed();
    }

    private static void pouring(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Chemical water = Liquids.water();
        helper.assertTrue(water != null, "empiric:water isn't loaded");
        Spot spot = spot(helper, 1, 6, 0, 6);
        ItemStack vessel = stack(GlasswareTypes.BEAKER);
        Liquids.modify(vessel, GlasswareTypes.BEAKER, volume -> Liquids.addLiquid(volume, water, 100));
        helper.assertTrue(Parts.place(level, spot, GlasswareTypes.BEAKER, vessel) != null, "beaker wasn't placed");
        BlockPos host = spot.host();
        UUID id = pieces(level, host).get(0).id;

        ServerPlayer player = player(helper, GameType.SURVIVAL);
        player.setPos(host.getX() + 0.5, host.getY(), host.getZ() + 0.5);

        ItemStack cylinder = stack(GlasswareTypes.GRADUATED_CYLINDER);
        Liquids.modify(cylinder, GlasswareTypes.GRADUATED_CYLINDER, volume -> Liquids.addLiquid(volume, water, 60));
        player.setItemInHand(InteractionHand.MAIN_HAND, cylinder);
        double moved = Pouring.transfer(player, host, id, InteractionHand.MAIN_HAND, 25);
        helper.assertTrue(Math.abs(moved - 25) < 0.01, "should have poured the 25 mL asked for, poured " + moved);
        helper.assertTrue(Math.abs(Liquids.liquidMl(cylinder) - 35) < 0.01, "the cylinder should have 35 mL left, has " + Liquids.liquidMl(cylinder));
        helper.assertTrue(Math.abs(Liquids.liquidMl(pieces(level, host).get(0).stack) - 125) < 0.01, "the beaker should have 125 mL");

        helper.assertTrue(Pouring.transfer(player, host, id, InteractionHand.MAIN_HAND, -10) == 0, "only a pipet can draw");
        moved = Pouring.transfer(player, host, id, InteractionHand.MAIN_HAND, 500);
        helper.assertTrue(Math.abs(moved - 35) < 0.01, "asking for more should pour what's left, poured " + moved);
        helper.assertTrue(Liquids.liquidMl(cylinder) < 0.01, "the cylinder should be empty");

        ItemStack pipet = stack(GlasswareTypes.PIPET);
        player.setItemInHand(InteractionHand.MAIN_HAND, pipet);
        double drawn = Math.min(Vessel.capacityMl(GlasswareTypes.PIPET), 160);
        moved = Pouring.transfer(player, host, id, InteractionHand.MAIN_HAND, -500);
        helper.assertTrue(Math.abs(moved - drawn) < 0.01, "a pipet should draw at most its capacity, drew " + moved);
        moved = Pouring.transfer(player, host, id, InteractionHand.MAIN_HAND, 4);
        helper.assertTrue(Math.abs(moved - 4) < 0.01 && Math.abs(Liquids.liquidMl(pipet) - (drawn - 4)) < 0.01, "the pipet should have dispensed 4 mL");
        double left = 160 - drawn + 4;
        helper.assertTrue(Math.abs(Liquids.liquidMl(pieces(level, host).get(0).stack) - left) < 0.01, "the beaker should have " + left + " mL");

        player.setPos(host.getX() + 40, host.getY(), host.getZ());
        helper.assertTrue(Pouring.transfer(player, host, id, InteractionHand.MAIN_HAND, 1) == 0, "pouring from far away shouldn't work");

        for (PartType type : List.of(GlasswareTypes.BEAKER, GlasswareTypes.GRADUATED_CYLINDER, GlasswareTypes.PIPET)) {
            double step = Pouring.step(type);
            helper.assertTrue(step > 0 && Math.abs(step - Vessel.capacityMl(type) / 10) <= Math.max(1, Vessel.capacityMl(type) / 20),
                    GlasswareTypes.name(type) + " should snap to about a tenth of its " + Vessel.capacityMl(type) + " mL, snaps to " + step);
        }
        helper.succeed();
    }

    private static void itemsInside(GameTestHelper helper) {
        ItemStack vessel = stack(GlasswareTypes.BEAKER);
        helper.assertTrue(Contents.insert(vessel, GlasswareTypes.BEAKER, new ItemStack(Items.IRON_NUGGET, 4)), "the first item didn't fit");
        helper.assertTrue(Contents.insert(vessel, GlasswareTypes.BEAKER, new ItemStack(Items.GOLD_NUGGET)), "the second item didn't fit");
        helper.assertTrue(!Contents.insert(vessel, GlasswareTypes.BEAKER, new ItemStack(Items.COPPER_INGOT)), "a beaker only has 2 slots");
        helper.assertTrue(Contents.items(vessel).size() == 2 && Contents.items(vessel).get(0).getCount() == 1, "items should go in one at a time");
        helper.assertTrue(Contents.removeLast(vessel).getItem() == Items.GOLD_NUGGET, "items should come out last in, first out");
        helper.assertTrue(Contents.items(vessel).size() == 1, "removing an item left the wrong count");
        helper.succeed();
    }

    private static void itemSizes(GameTestHelper helper) {
        helper.assertTrue(ItemSizes.classify(new ItemStack(Items.IRON_NUGGET)) == ItemSizes.SMALL, "a nugget should be small");
        helper.assertTrue(ItemSizes.classify(new ItemStack(Items.STONE)) == ItemSizes.LARGE, "a block should be large");
        helper.assertTrue(ItemSizes.classify(new ItemStack(Items.DIAMOND_SWORD)) == null, "a sword shouldn't fit anything");
        helper.assertTrue(ItemSizes.classify(stack(GlasswareTypes.BEAKER)) == null, "equipment doesn't go inside equipment");
        ItemStack beaker = stack(GlasswareTypes.BEAKER);
        helper.assertTrue(!Contents.insert(beaker, GlasswareTypes.BEAKER, new ItemStack(Items.STONE)), "a block went into a beaker");
        ItemStack plate = stack(GlasswareTypes.GLASS_PLATE);
        helper.assertTrue(Contents.insert(plate, GlasswareTypes.GLASS_PLATE, new ItemStack(Items.STONE)), "a block should go on a plate");
        helper.assertTrue(!Contents.insert(plate, GlasswareTypes.GLASS_PLATE, new ItemStack(Items.IRON_NUGGET)), "a block takes up the whole plate");
        ItemStack small = stack(GlasswareTypes.GLASS_PLATE);
        for (int i = 0; i < 4; i++) {
            helper.assertTrue(Contents.insert(small, GlasswareTypes.GLASS_PLATE, new ItemStack(Items.IRON_NUGGET)), "small item " + i + " should fit on a plate");
        }
        helper.assertTrue(!Contents.insert(small, GlasswareTypes.GLASS_PLATE, new ItemStack(Items.IRON_NUGGET)), "a plate holds 4 small items");
        helper.succeed();
    }

    private static void itemsOnPlate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.assertTrue(place(level, new Spot(host, 1, 0, 1), GlasswareTypes.GLASS_PLATE), "plate wasn't placed");
        Piece plate = pieces(level, host).get(0);
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 3));
        BlockState state = OctLevel.get(level).getOctState(host, 0);
        PartOctBlock block = (PartOctBlock) state.getBlock();
        ItemInteractionResult result = block.useItemOn(player.getMainHandItem(), state, OctLevel.get(level), host, 0, player, InteractionHand.MAIN_HAND, topOf(host, plate));
        helper.assertTrue(result.consumesAction(), "a block should go on the plate");
        helper.assertTrue(player.getMainHandItem().getCount() == 2, "one block should have been used");
        plate = pieces(level, host).get(0);
        helper.assertTrue(ItemHolder.spots(plate).size() == 1 && plate.bodyBox().maxY > plate.maxY(), "the block should stand on the plate");
        helper.assertTrue(!Parts.canFit(level, host, GlasswareTypes.BEAKER, 6, 1, 6, 0, null), "a beaker was allowed into the block on the plate");

        ItemHolder.ItemSpot spot = ItemHolder.spots(plate).get(0);
        Vec3 itemTop = Vec3.atLowerCornerOf(host).add(spot.box.getCenter().x / 16, spot.box.maxY / 16, spot.box.getCenter().z / 16);
        Selection selection = Selection.at(OctLevel.get(level), host, itemTop, Direction.UP);
        helper.assertTrue(selection != null && selection.is(ItemHolder.class), "the item on the plate should be selectable: " + selection);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        block.useWithoutItem(state, OctLevel.get(level), host, 0, player, new BlockHitResult(itemTop, Direction.UP, host, false));
        helper.assertTrue(player.getMainHandItem().is(Items.STONE), "taking the item should put it in the hand");
        helper.assertTrue(pieces(level, host).size() == 1 && ItemHolder.spots(pieces(level, host).get(0)).isEmpty(), "the plate should be left, empty");
        helper.succeed();
    }

    private static void breakOnePiece(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OctLevel oct = OctLevel.get(level);
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.assertTrue(place(level, new Spot(host, 0, 0, 0), GlasswareTypes.BEAKER), "first beaker wasn't placed");
        helper.assertTrue(place(level, new Spot(host, 4, 0, 0), GlasswareTypes.BEAKER), "second beaker wasn't placed");
        helper.assertTrue(place(level, new Spot(host, 6, 0, 8), GlasswareTypes.BEAKER), "third beaker wasn't placed");

        ServerPlayer player = player(helper, GameType.SURVIVAL);
        Vec3 target = new Vec3(host.getX() + 6 / 16.0, host.getY() + 3 / 16.0, host.getZ() + 2 / 16.0);
        player.setPos(target.x, target.y - player.getEyeHeight(), host.getZ() - 2);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, target);

        Vec3 from = player.getEyePosition();
        Selection selection = Selection.ray(oct, host, from, from.add(player.getViewVector(1).scale(6)));
        helper.assertTrue(selection != null && selection.piece().x == 4, "the second beaker should be the one looked at: " + selection);
        helper.assertTrue(Math.abs(selection.box().minX - 4) < 1.0E-6 && Math.abs(selection.box().maxX - 8) < 1.0E-6, "the outline should be the whole beaker");

        BlockState octState = oct.getOctState(host, 0);
        PartOctBlock block = (PartOctBlock) octState.getBlock();
        helper.assertTrue(block.destroyedByPlayer(octState, oct, level, host, 0, player), "the break wasn't handled");
        List<Piece> left = pieces(level, host);
        helper.assertTrue(left.size() == 2, "expected 2 beakers left, found " + left.size());
        helper.assertTrue(left.stream().noneMatch(piece -> piece.x == 4), "the beaker that was looked at is still there");
        helper.assertTrue(level.getBlockState(host).is(EmpiricBlocks.OCT_BLOCK.get()), "the block went with it");

        player.lookAt(EntityAnchorArgument.Anchor.EYES, target.add(0, 5, 0));
        block.destroyedByPlayer(oct.getOctState(host, 0), oct, level, host, 0, player);
        helper.assertTrue(pieces(level, host).size() == 2, "breaking while looking away removed something");
        helper.succeed();
    }

    private static void orphanBreaks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OctLevel oct = OctLevel.get(level);
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        oct.setOctState(host, 3, ReagentBlocks.GLASSWARE.get().defaultBlockState());
        BlockState state = oct.getOctState(host, 3);
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        helper.assertTrue(!((PartOctBlock) state.getBlock()).destroyedByPlayer(state, oct, level, host, 3, player),
                "an octant nothing reaches into should break like any other");
        helper.succeed();
    }

    static boolean dropped(ServerLevel level, BlockPos pos, PartType type) {
        return !level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2), item -> item.getItem().is(ReagentItems.of(type))).isEmpty();
    }

    private static void setblockDrops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.assertTrue(place(level, new Spot(host, 6, 0, 6), GlasswareTypes.BEAKER), "beaker wasn't placed");
        level.setBlock(host, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(dropped(level, host, GlasswareTypes.BEAKER), "replacing the block should drop the beaker");
        helper.succeed();
    }

    private static void explosionDrops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.assertTrue(place(level, new Spot(host, 6, 0, 6), GlasswareTypes.BEAKER), "beaker wasn't placed");
        level.explode(null, host.getX() + 0.5, host.getY() + 0.5, host.getZ() + 0.5, 1.5f, Level.ExplosionInteraction.BLOCK);
        helper.assertTrue(!level.getBlockState(host).is(EmpiricBlocks.OCT_BLOCK.get()), "the explosion should have broken the glassware");
        helper.assertTrue(dropped(level, host, GlasswareTypes.BEAKER), "an explosion should drop the beaker");
        helper.succeed();
    }

    private static void snapsToFreeSpot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.assertTrue(place(level, new Spot(host, 0, 0, 0), GlasswareTypes.BEAKER), "first beaker wasn't placed");
        Placement.Result result = Placement.find(level, GlasswareTypes.BEAKER, onTop(host.below(), 2, 2), Direction.NORTH);
        helper.assertTrue(result.ok(), "no spot was found next to the beaker: " + result);
        Spot spot = result.spot();
        int x = (spot.host().getX() - host.getX()) * 16 + spot.x();
        int z = (spot.host().getZ() - host.getZ()) * 16 + spot.z();
        helper.assertTrue(Math.max(Math.abs(x), Math.abs(z)) == 4 && Math.min(Math.abs(x), Math.abs(z)) == 0,
                "the spot should be the closest one clear of the beaker, it's at " + x + ", " + z);
        helper.assertTrue(place(level, spot, GlasswareTypes.BEAKER), "the snapped spot wasn't placed");
        helper.succeed();
    }

    private static void dropsToSupport(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        Placement.Result floor = Placement.find(level, GlasswareTypes.GLASS_PLATE, onTop(host.below(), 8, 8), Direction.NORTH);
        helper.assertTrue(floor.ok() && floor.spot().y() == 0, "a plate on the floor should sit at 0: " + floor);
        helper.assertTrue(place(level, floor.spot(), GlasswareTypes.GLASS_PLATE), "plate wasn't placed");
        Piece plate = pieces(level, host).get(0);
        Placement.Result onPlate = Placement.find(level, GlasswareTypes.BEAKER, topOf(host, plate), Direction.NORTH);
        helper.assertTrue(onPlate.ok() && onPlate.spot().y() == 1, "a beaker on the plate should stand on it: " + onPlate);
        helper.assertTrue(place(level, onPlate.spot(), GlasswareTypes.BEAKER), "beaker wasn't placed on the plate");
        Piece beaker = first(pieces(level, host), GlasswareTypes.BEAKER);
        helper.assertTrue(beaker != null, "the beaker is missing");
        Placement.Result onBeaker = Placement.find(level, GlasswareTypes.BEAKER, topOf(host, beaker), Direction.NORTH);
        helper.assertTrue(!onBeaker.ok() || onBeaker.spot().y() == 1, "nothing should stand on a beaker: " + onBeaker);
        helper.succeed();
    }

    private static void noOverhang(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos host = helper.absolutePos(new BlockPos(1, 3, 1));
        helper.assertTrue(place(level, new Spot(host, 0, 0, 0), GlasswareTypes.TEST_TUBE_RACK), "rack wasn't placed");
        Placement.Stand hanging = Placement.support(level, host, 10, 3, 4, 4, 16, null);
        helper.assertTrue(hanging.top() == 9 && !hanging.stable(), "a beaker mostly off the rack should be unstable: " + hanging);
        Placement.Stand standing = Placement.support(level, host, 1, 0, 4, 4, 16, null);
        helper.assertTrue(standing.top() == 9 && standing.stable(), "a beaker on the rack should be stable: " + standing);
        helper.assertTrue(Placement.support(level, host, 12, 8, 4, 4, 16, null).top() < 0, "nothing should hold up a beaker in mid air");
        helper.succeed();
    }

    private static void tooTall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.assertTrue(place(level, new Spot(host, 1, 10, 1), GlasswareTypes.GLASS_PLATE), "plate wasn't placed");
        Placement.Result result = Placement.find(level, GlasswareTypes.GRADUATED_CYLINDER, topOf(host, pieces(level, host).get(0)), Direction.NORTH);
        helper.assertTrue(result.ok() && result.spot().y() == 11, "a cylinder on a high plate should reach into the block above: " + result);
        helper.assertTrue(place(level, result.spot(), GlasswareTypes.GRADUATED_CYLINDER), "the cylinder wasn't placed");
        helper.assertTrue(level.getBlockState(host.above()).is(EmpiricBlocks.OCT_BLOCK.get()), "the block above should hold the cylinder's top");
        helper.succeed();
    }

    private static void partialSurface(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos slab = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(slab, Blocks.STONE_SLAB.defaultBlockState(), Block.UPDATE_ALL);
        BlockHitResult hit = new BlockHitResult(Vec3.atLowerCornerOf(slab).add(0.5, 0.5, 0.5), Direction.UP, slab, false);
        Placement.Result result = Placement.find(level, GlasswareTypes.BEAKER, hit, Direction.NORTH);
        helper.assertTrue(result.failure() == PlacementFailure.PARTIAL_SURFACE, "a slab top isn't somewhere glassware fits: " + result);
        helper.succeed();
    }

    private static void settles(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.assertTrue(place(level, new Spot(host, 1, 0, 1), GlasswareTypes.GLASS_PLATE), "plate wasn't placed");
        helper.assertTrue(place(level, new Spot(host, 6, 1, 6), GlasswareTypes.BEAKER), "beaker wasn't placed");
        Piece plate = first(pieces(level, host), GlasswareTypes.GLASS_PLATE);
        helper.assertTrue(plate != null, "the glass_plate is missing");
        Parts.remove(level, host, plate.id);
        helper.succeedWhen(() -> {
            List<Piece> left = pieces(level, host);
            helper.assertTrue(left.size() == 1 && left.get(0).y == 0, "the beaker should have settled onto the floor: " + left.stream().map(piece -> piece.y).toList());
        });
    }

    private static void popsOff(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos lower = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos upper = lower.above();
        helper.assertTrue(place(level, new Spot(lower, 1, 15, 1), GlasswareTypes.GLASS_PLATE), "plate wasn't placed");
        Placement.Result above = Placement.find(level, GlasswareTypes.BEAKER, new BlockHitResult(Vec3.atLowerCornerOf(upper).add(0.5, 0, 0.5), Direction.UP, lower, false), Direction.NORTH);
        helper.assertTrue(above.ok() && above.spot().host().equals(upper) && above.spot().y() == 0, "a beaker should stand on a plate at the top of the block below: " + above);
        helper.assertTrue(place(level, above.spot(), GlasswareTypes.BEAKER), "beaker wasn't placed");
        Parts.remove(level, lower, pieces(level, lower).get(0).id);
        helper.succeedWhen(() -> {
            helper.assertTrue(pieces(level, upper).isEmpty(), "the beaker should have fallen off");
            helper.assertTrue(dropped(level, upper, GlasswareTypes.BEAKER), "the beaker should have dropped as an item");
        });
    }

    private static void collision(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos beakers = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos plates = helper.absolutePos(new BlockPos(2, 1, 1));
        helper.assertTrue(place(level, new Spot(beakers, 6, 0, 6), GlasswareTypes.BEAKER), "beaker wasn't placed");
        helper.assertTrue(place(level, new Spot(plates, 1, 0, 1), GlasswareTypes.GLASS_PLATE), "plate wasn't placed");
        helper.assertTrue(level.getBlockState(beakers).getCollisionShape(level, beakers).isEmpty(), "a beaker shouldn't be stood on");
        helper.assertTrue(!level.getBlockState(beakers).getShape(level, beakers).isEmpty(), "a beaker should still be selectable");
        helper.assertTrue(!level.getBlockState(plates).getCollisionShape(level, plates).isEmpty(), "a plate should be solid");
        helper.succeed();
    }

    private static void creativePlace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(1, 0, 1));
        ServerPlayer player = player(helper, GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack(GlasswareTypes.BEAKER));
        InteractionResult result = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, onTop(floor, 4, 4)));
        helper.assertTrue(result.consumesAction(), "the beaker wasn't placed: " + result);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "placing in creative should use up the item");

        player.setItemInHand(InteractionHand.MAIN_HAND, stack(GlasswareTypes.BEAKER));
        player.setShiftKeyDown(true);
        result = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, onTop(floor, 12, 12)));
        helper.assertTrue(result.consumesAction(), "the second beaker wasn't placed: " + result);
        helper.assertTrue(!player.getMainHandItem().isEmpty(), "sneaking in creative should keep the item");
        helper.assertTrue(pieces(level, floor.above()).size() == 2, "both beakers should be down");
        helper.succeed();
    }

    private static void pickup(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OctLevel oct = OctLevel.get(level);
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.assertTrue(place(level, new Spot(host, 6, 0, 6), GlasswareTypes.BEAKER), "beaker wasn't placed");
        Piece beaker = pieces(level, host).get(0);
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        player.getInventory().selected = 3;
        BlockState state = oct.getOctState(host, beaker.anchor());
        PartOctBlock block = (PartOctBlock) state.getBlock();

        player.setShiftKeyDown(true);
        helper.assertTrue(block.useWithoutItem(state, oct, host, beaker.anchor(), player, topOf(host, beaker)) == InteractionResult.PASS,
                "sneaking at an empty vessel shouldn't do anything");
        helper.assertTrue(pieces(level, host).size() == 1, "sneaking picked the beaker up");

        player.setShiftKeyDown(false);
        block.useWithoutItem(state, oct, host, beaker.anchor(), player, topOf(host, beaker));
        helper.assertTrue(pieces(level, host).isEmpty(), "the beaker wasn't picked up");
        helper.assertTrue(player.getMainHandItem().is(ReagentItems.of(GlasswareTypes.BEAKER)), "the beaker should be in the hand, not " + player.getMainHandItem());
        helper.succeed();
    }

    private static void hotPlate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OctLevel oct = OctLevel.get(level);
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.assertTrue(place(level, new Spot(host, 3, 0, 1), GlasswareTypes.HOT_PLATE), "hot plate wasn't placed");
        Piece plate = pieces(level, host).get(0);
        Vec3 origin = Vec3.atLowerCornerOf(host);
        Vec3 slider = origin.add((plate.x + 6) / 16.0, 0, (plate.z + 1.5) / 16.0);
        Selection onSlider = Selection.ray(oct, host, slider.add(0, 15 / 16.0, 0), slider);
        helper.assertTrue(onSlider != null && onSlider.layer() instanceof Controls && onSlider.index() == 0, "looking down at the slider should aim at it: " + onSlider);
        Vec3 button = origin.add((plate.x + 1.5) / 16.0, 0, (plate.z + 1.5) / 16.0);
        Selection onButton = Selection.ray(oct, host, button.add(0, 15 / 16.0, 0), button);
        helper.assertTrue(onButton != null && onButton.layer() instanceof Controls && onButton.index() == 1, "looking down at the button should aim at it: " + onButton);

        ServerPlayer player = player(helper, GameType.SURVIVAL);
        player.setXRot(-90);
        BlockState state = oct.getOctState(host, plate.anchor());
        PartOctBlock block = (PartOctBlock) state.getBlock();
        BlockHitResult top = new BlockHitResult(origin.add((plate.x + 5) / 16.0, 2 / 16.0, (plate.z + 8) / 16.0), Direction.UP, host, false);
        player.setShiftKeyDown(false);
        block.useWithoutItem(state, oct, host, plate.anchor(), player, top);
        helper.assertTrue(pieces(level, host).size() == 1, "a plain right click picked the hot plate up");
        player.setShiftKeyDown(true);
        block.useWithoutItem(state, oct, host, plate.anchor(), player, top);
        helper.assertTrue(pieces(level, host).isEmpty() && player.getMainHandItem().is(ReagentItems.of(GlasswareTypes.HOT_PLATE)),
                "sneaking should pick the hot plate up, hand holds " + player.getMainHandItem());
        helper.succeed();
    }

    private static void adventure(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OctLevel oct = OctLevel.get(level);
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.assertTrue(place(level, new Spot(host, 6, 0, 6), GlasswareTypes.BEAKER), "beaker wasn't placed");
        Piece beaker = pieces(level, host).get(0);
        ServerPlayer player = player(helper, GameType.ADVENTURE);
        BlockState state = oct.getOctState(host, beaker.anchor());
        ((PartOctBlock) state.getBlock()).useWithoutItem(state, oct, host, beaker.anchor(), player, topOf(host, beaker));
        helper.assertTrue(pieces(level, host).size() == 1, "an adventure player picked the beaker up");
        helper.succeed();
    }

    private static void fullVesselPasses(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OctLevel oct = OctLevel.get(level);
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        ItemStack full = stack(GlasswareTypes.BEAKER);
        Contents.insert(full, GlasswareTypes.BEAKER, new ItemStack(Items.IRON_NUGGET));
        Contents.insert(full, GlasswareTypes.BEAKER, new ItemStack(Items.IRON_NUGGET));
        helper.assertTrue(Parts.place(level, new Spot(host, 6, 0, 6), GlasswareTypes.BEAKER, full) != null, "beaker wasn't placed");
        Piece beaker = pieces(level, host).get(0);
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH));
        BlockState state = oct.getOctState(host, beaker.anchor());
        ItemInteractionResult result = ((PartOctBlock) state.getBlock()).useItemOn(player.getMainHandItem(), state, oct, host, beaker.anchor(), player, InteractionHand.MAIN_HAND, topOf(host, beaker));
        helper.assertTrue(result == ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION, "a full vessel should let other items do their own thing, got " + result);
        helper.succeed();
    }

    private static void rotated(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        Placement.Result result = Placement.find(level, GlasswareTypes.TEST_TUBE_RACK, onTop(host.below(), 8, 8), Direction.EAST);
        helper.assertTrue(result.ok() && result.spot().rotation() == Direction.EAST.get2DDataValue(), "a rack placed facing east should turn: " + result);
        helper.assertTrue(place(level, result.spot(), GlasswareTypes.TEST_TUBE_RACK), "rack wasn't placed");
        Piece rack = pieces(level, host).get(0);
        helper.assertTrue(rack.width() == 4 && rack.depth() == 16, "a quarter turn should swap the footprint: " + rack.width() + "x" + rack.depth());
        Vec3 aim = Vec3.atLowerCornerOf(host).add((rack.x + 1.5) / 16, rack.maxY() / 16.0, (rack.z + 6) / 16.0);
        Placement.Result tube = Placement.find(level, GlasswareTypes.TEST_TUBE, new BlockHitResult(aim, Direction.UP, host, false), Direction.EAST);
        helper.assertTrue(tube.ok() && tube.spot().y() == rack.y + rack.type.get(PartTraits.SOCKETS).floor(), "a tube should snap into a turned rack: " + tube);
        helper.assertTrue(rack.box().contains(tube.spot().x() + 1, rack.y + 1, tube.spot().z() + 1), "the socket should be inside the turned rack");
        helper.succeed();
    }

    private static void turnedPlacement(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        Placement.Result plate = Placement.find(level, GlasswareTypes.GLASS_PLATE, onTop(host.below(), 8, 8), Direction.NORTH, 30);
        helper.assertTrue(plate.ok() && plate.spot().turn() == 30, "a plate placed at 30 degrees should turn: " + plate);
        Placement.Result beaker = Placement.find(level, GlasswareTypes.BEAKER, onTop(host.below(), 8, 8), Direction.NORTH, 30);
        helper.assertTrue(beaker.ok() && beaker.spot().turn() == 0, "a beaker can't turn freely: " + beaker);
        Piece placed = Parts.place(level, plate.spot(), GlasswareTypes.GLASS_PLATE, stack(GlasswareTypes.GLASS_PLATE));
        helper.assertTrue(placed != null, "plate wasn't placed");
        Piece stored = first(pieces(level, plate.spot().host()), GlasswareTypes.GLASS_PLATE);
        helper.assertTrue(stored != null && stored.turn == 30, "the stored plate should keep its turn");
        helper.succeed();
    }

    private static void turnSnaps(GameTestHelper helper) {
        helper.assertTrue(PlacementTurns.snap(37) == 30, "37 should snap to 30, got " + PlacementTurns.snap(37));
        helper.assertTrue(PlacementTurns.snap(-200) == 165, "-200 should snap to 165, got " + PlacementTurns.snap(-200));
        float half = Piece.normalizeTurn(180);
        helper.assertTrue(PlacementTurns.snap(180) == half, "180 should snap to " + half + ", got " + PlacementTurns.snap(180));
        helper.succeed();
    }

    static BlockHitResult onPiece(BlockPos host, Piece piece) {
        Vec3 at = Vec3.atLowerCornerOf(host).add((piece.x + piece.width() / 2.0) / 16, piece.maxY() / 16.0, (piece.z + piece.depth() / 2.0) / 16);
        return new BlockHitResult(at, Direction.UP, host, false);
    }

    private static void funnelInMouth(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        PartType funnelType = GlasswareTypes.FUNNEL;
        for (PartType vessel : List.of(GlasswareTypes.BEAKER, GlasswareTypes.GRADUATED_CYLINDER, GlasswareTypes.ERLENMEYER_FLASK, GlasswareTypes.TEST_TUBE)) {
            int expected = vessel == GlasswareTypes.BEAKER ? 2 : vessel == GlasswareTypes.GRADUATED_CYLINDER ? 1 : 0;
            int sink = funnelType.get(ReagentTraits.FUNNEL).sink(funnelType.height(), Vessel.profile(vessel).mouthHalf(), vessel.height());
            helper.assertTrue(sink == expected, "a funnel should sink " + expected + " px into a " + GlasswareTypes.name(vessel) + ", sinks " + sink);
        }
        Placement.Result alone = Placement.find(level, GlasswareTypes.FUNNEL, onTop(host.below(), 8, 8), Direction.NORTH);
        helper.assertTrue(!alone.ok() && alone.failure() == Funnel.NO_MOUTH, "a funnel shouldn't stand on its own: " + alone);

        helper.assertTrue(place(level, new Spot(host, 2, 0, 2), GlasswareTypes.BEAKER), "beaker wasn't placed");
        Piece beaker = pieces(level, host).get(0);
        Placement.Result result = Placement.find(level, GlasswareTypes.FUNNEL, onPiece(host, beaker), Direction.NORTH);
        helper.assertTrue(result.ok() && result.spot().y() == Funnel.funnelY(beaker, GlasswareTypes.FUNNEL) && result.spot().y() < beaker.maxY()
                && result.spot().x() == Funnel.mouthX(beaker, GlasswareTypes.FUNNEL), "a funnel should go in the beaker's mouth: " + result);
        helper.assertTrue(place(level, result.spot(), GlasswareTypes.FUNNEL), "funnel wasn't placed");
        Workspace workspace = Workspace.of(OctLevel.get(level), host);
        Piece funnel = first(workspace.pieces(), GlasswareTypes.FUNNEL);
        helper.assertTrue(funnel != null, "the funnel is missing");
        helper.assertTrue(Funnel.host(workspace, funnel) != null && Funnel.on(workspace, workspace.find(beaker.id)) != null, "the funnel and beaker should know each other");
        helper.assertTrue(Pouring.receiver(workspace, funnel).id.equals(beaker.id), "pouring at the funnel should go into the beaker");

        Placement.settle(level, host);
        helper.assertTrue(pieces(level, host).size() == 2, "a funnel in a vessel should stay put");
        Parts.remove(level, host, beaker.id);
        Placement.settle(level, host);
        helper.assertTrue(pieces(level, host).isEmpty() && dropped(level, host, GlasswareTypes.FUNNEL), "the funnel should fall off once its vessel is gone");

        helper.assertTrue(place(level, new Spot(host, 2, 0, 2), GlasswareTypes.BEAKER) && place(level, new Spot(host, 6, 0, 2), GlasswareTypes.BEAKER),
                "beakers side by side weren't placed");
        Piece left = pieces(level, host).stream().filter(piece -> piece.x == 2).findFirst().orElseThrow();
        Placement.Result beside = Placement.find(level, GlasswareTypes.FUNNEL, onPiece(host, left), Direction.NORTH);
        helper.assertTrue(beside.ok(), "a funnel should fit in a beaker with another beside it: " + beside);

        BlockPos racked = helper.absolutePos(new BlockPos(2, 1, 1));
        helper.assertTrue(place(level, new Spot(racked, 0, 0, 6), GlasswareTypes.TEST_TUBE_RACK), "rack wasn't placed");
        Piece rack = pieces(level, racked).get(0);
        Sockets rackSockets = GlasswareTypes.TEST_TUBE_RACK.get(PartTraits.SOCKETS);
        Sockets.Socket socket = rackSockets.positions().get(2);
        Spot tube = new Spot(racked, rack.x + socket.x(), rack.y + rackSockets.floor(), rack.z + socket.z());
        helper.assertTrue(Parts.place(level, tube, GlasswareTypes.TEST_TUBE, stack(GlasswareTypes.TEST_TUBE)) != null, "tube wasn't placed");
        Piece tubePiece = first(pieces(level, racked), GlasswareTypes.TEST_TUBE);
        helper.assertTrue(tubePiece != null, "the test_tube is missing");
        Placement.Result inTube = Placement.find(level, GlasswareTypes.FUNNEL, onPiece(racked, tubePiece), Direction.NORTH);
        helper.assertTrue(inTube.ok(), "a funnel should go in a racked tube: " + inTube);
        helper.succeed();
    }

    private static void platePoursThroughFunnel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Chemical water = Liquids.water();
        helper.assertTrue(water != null, "empiric:water isn't loaded");
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.assertTrue(place(level, new Spot(host, 2, 0, 2), GlasswareTypes.BEAKER), "beaker wasn't placed");
        Piece beaker = pieces(level, host).get(0);
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        player.setPos(host.getX() + 0.5, host.getY(), host.getZ() + 0.5);
        ItemStack plate = stack(GlasswareTypes.GLASS_PLATE);
        Liquids.modify(plate, GlasswareTypes.GLASS_PLATE, volume -> Liquids.addLiquid(volume, water, 50));
        player.setItemInHand(InteractionHand.MAIN_HAND, plate);

        Workspace workspace = Workspace.of(OctLevel.get(level), host);
        helper.assertTrue(Pouring.needsFunnel(GlasswareTypes.GLASS_PLATE, workspace, beaker), "a plate should need a funnel");
        helper.assertTrue(!Pouring.needsFunnel(GlasswareTypes.BEAKER, workspace, beaker), "a beaker pours without one");
        helper.assertTrue(Pouring.transfer(player, host, beaker.id, InteractionHand.MAIN_HAND, 20) == 0, "a plate poured without a funnel");

        Placement.Result funnel = Placement.find(level, GlasswareTypes.FUNNEL, onPiece(host, beaker), Direction.NORTH);
        helper.assertTrue(funnel.ok() && place(level, funnel.spot(), GlasswareTypes.FUNNEL), "funnel wasn't placed: " + funnel);
        double moved = Pouring.transfer(player, host, beaker.id, InteractionHand.MAIN_HAND, 20);
        helper.assertTrue(Math.abs(moved - 20) < 0.01, "a plate should pour through a funnel, poured " + moved);
        helper.succeed();
    }

    private static void stirring(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Chemical water = Liquids.water();
        helper.assertTrue(water != null, "empiric:water isn't loaded");
        BlockPos host = helper.absolutePos(new BlockPos(1, 1, 1));
        ItemStack beaker = stack(GlasswareTypes.BEAKER);
        Liquids.modify(beaker, GlasswareTypes.BEAKER, volume -> Liquids.addLiquid(volume, water, 100));
        Piece piece = Parts.place(level, new Spot(host, 2, 0, 2), GlasswareTypes.BEAKER, beaker);
        helper.assertTrue(piece != null, "beaker wasn't placed");
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        player.setPos(host.getX() + 0.5, host.getY(), host.getZ() + 0.5);

        StirStickItem.stir(player, host, piece.id, 0.5f);
        helper.assertTrue(VesselState.of(piece).stir == 0, "stirred without a stick in hand");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ReagentItems.STIR_STICK.get()));
        StirStickItem.stir(player, host, piece.id, 0.5f);
        helper.assertTrue(Math.abs(VesselState.of(piece).stir - 0.5f) < 1.0E-4, "a gentle stir should stir gently, got " + VesselState.of(piece).stir);
        StirStickItem.stir(player, host, piece.id, 7f);
        helper.assertTrue(VesselState.of(piece).stir <= 1, "stirring should top out at 1, got " + VesselState.of(piece).stir);

        VesselState.of(piece).stir = 0;
        Closures.apply(piece.stack, piece.type, Closures.FILM);
        StirStickItem.stir(player, host, piece.id, 1f);
        helper.assertTrue(VesselState.of(piece).stir == 0, "a sealed vessel shouldn't be stirred");
        helper.succeed();
    }
}
