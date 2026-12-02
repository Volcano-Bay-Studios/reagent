package xyz.volcanobay.reagent.system.glass;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import xyz.volcanobay.empiric.api.model.EmpiricModel;
import xyz.volcanobay.empiric.api.model.EmpiricModels;
import xyz.volcanobay.empiric.api.part.Hitbox;
import xyz.volcanobay.empiric.api.part.PartTraits;
import xyz.volcanobay.empiric.api.part.PartType;
import xyz.volcanobay.empiric.api.part.trait.Controls;
import xyz.volcanobay.empiric.api.part.trait.Hitboxes;
import xyz.volcanobay.empiric.api.part.trait.Shapes;
import xyz.volcanobay.empiric.api.part.trait.Socketed;
import xyz.volcanobay.empiric.api.part.trait.Sockets;
import xyz.volcanobay.empiric.api.part.trait.Support;
import xyz.volcanobay.empiric.core.registry.Register;
import xyz.volcanobay.reagent.core.Constants;
import xyz.volcanobay.reagent.system.glass.render.InteriorProfile;
import xyz.volcanobay.reagent.system.glass.render.LiquidGeometry;
import xyz.volcanobay.reagent.system.glass.render.ModelBoxes;
import xyz.volcanobay.reagent.system.glass.sim.HeaterBehavior;
import xyz.volcanobay.reagent.core.ReagentBlocks;
import xyz.volcanobay.reagent.core.ReagentItems;
import xyz.volcanobay.reagent.system.glass.traits.EquipmentTooltip;
import xyz.volcanobay.reagent.system.glass.traits.Filter;
import xyz.volcanobay.reagent.system.glass.traits.Funnel;
import xyz.volcanobay.reagent.system.glass.traits.HeaterSpec;
import xyz.volcanobay.reagent.system.glass.traits.ItemHolder;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

public final class GlasswareTypes {

    /** mL per cubic pixel of the inside */
    public static final double ML_PER_CUBIC_PIXEL = 2.86;
    private static final double PANEL_DEGREES = Math.toDegrees(Math.atan2(1, 3));
    private static final double PANEL_LENGTH = Math.sqrt(10);

    private static final List<PartType> ALL = new ArrayList<>();

    private static final Set<ResourceLocation> FILM = Set.of(Closures.FILM.id);
    private static final Set<ResourceLocation> FILM_OR_CORK = Set.of(Closures.FILM.id, Closures.CORK.id, Closures.TUBE.id);

    @Register
    public static final PartType BEAKER = add(glass("beaker", 4, 6, 4, false)
            .with(ReagentTraits.VESSEL, vessel("beaker.json", 4, 6, 4, Vessel.Mouth.WIDE, FILM, false, false))
            .with(ReagentTraits.ITEM_HOLDER, new ItemHolder(2, Set.of(ItemSizes.SMALL.id), false)));
    @Register
    public static final PartType GRADUATED_CYLINDER = add(glass("graduated_cylinder", 3, 12, 3, false)
            .with(ReagentTraits.VESSEL, vessel("graduated_cylinder.json", 3, 12, 3, Vessel.Mouth.WIDE, FILM, false, false)));
    @Register
    public static final PartType ERLENMEYER_FLASK = add(glass("erlenmeyer_flask", 4, 7, 4, true)
            .with(ReagentTraits.VESSEL, vessel("erlenmeyer_flask.obj", 4, 7, 4, Vessel.Mouth.NARROW, FILM_OR_CORK, false, false))
            .with(ReagentTraits.ITEM_HOLDER, new ItemHolder(1, Set.of(ItemSizes.SMALL.id), false)));
    @Register
    public static final PartType TEST_TUBE = add(glass("test_tube", 2, 8, 2, false)
            .with(ReagentTraits.VESSEL, vessel("test_tube.json", 2, 8, 2, Vessel.Mouth.NARROW, FILM_OR_CORK, false, false))
            .with(ReagentTraits.ITEM_HOLDER, new ItemHolder(1, Set.of(ItemSizes.SMALL.id), false))
            .with(PartTraits.SOCKETED, new Socketed()));
    @Register
    public static final PartType GLASS_PLATE = add(glass("glass_plate", 14, 1, 14, false)
            .with(ReagentTraits.VESSEL, vessel("glass_plate.json", 14, 1, 14, Vessel.Mouth.WIDE, FILM, false, true))
            .with(ReagentTraits.ITEM_HOLDER, new ItemHolder(4, Set.of(ItemSizes.SMALL.id, ItemSizes.LARGE.id), true))
            .with(PartTraits.SUPPORT, new Support(1)).with(PartTraits.SOLID).with(PartTraits.ROTATABLE));
    @Register
    public static final PartType FUNNEL = add(funnel("funnel", 6, 5, 6));
    @Register
    public static final PartType FILTER = add(glass("filter", 5, 4, 5, true)
            .with(ReagentTraits.FILTER, new Filter(50)));
    @Register
    public static final PartType TEST_TUBE_RACK = add(equipment("test_tube_rack", 16, 9, 4, false, false)
            .with(PartTraits.SOCKETS, new Sockets(List.of(new Sockets.Socket(1, 1), new Sockets.Socket(4, 1), new Sockets.Socket(7, 1),
                    new Sockets.Socket(10, 1), new Sockets.Socket(13, 1)), 2))
            .with(PartTraits.SUPPORT, new Support(9)).with(PartTraits.SOLID).with(PartTraits.ROTATABLE)
            .with(PartTraits.SHAPES, new Shapes(List.of(new AABB(0, 0, 0, 16, 2, 4), new AABB(0, 2, 0, 0.5, 9, 4),
                    new AABB(15.5, 2, 0, 16, 9, 4), new AABB(0, 8.5, 0, 16, 9, 4)))));
    @Register
    public static final PartType PIPET = add(glass("pipet", 3, 10, 3, false)
            .with(ReagentTraits.VESSEL, vessel("pipet.json", 3, 10, 3, Vessel.Mouth.DROPPER, Set.of(), true, false))
            .with(PartTraits.HANDHELD));
    @Register
    public static final PartType HOT_PLATE = add(heater("hot_plate", new HeaterSpec(350, 5, 20, 600, 25)));
    @Register
    public static final PartType BUNSEN_BURNER = add(equipment("bunsen_burner", 12, 13, 12, true, true)
            .with(PartTraits.SUPPORT, new Support(13)).with(PartTraits.SOLID).with(PartTraits.ROTATABLE).with(PartTraits.SNEAK_PICKUP)
            .with(ReagentTraits.HEATER, new HeaterSpec(900, 10, 40, 1500, 40))
            .with(PartTraits.SHAPES, new Shapes(List.of(new AABB(3, 0, 3, 9, 1, 9), new AABB(5, 0, 5, 7, 8, 7), new AABB(2, 12, 2, 10, 13, 10))))
            .with(PartTraits.CONTROLS, new Controls(List.of(
                    new Controls.Control("dial", Hitbox.of(new AABB(4.5, 2, 4.5, 7.5, 5, 7.5)), HeaterBehavior::knob)))));
    @Register
    public static final PartType EVAPORATING_DISH = add(glass("evaporating_dish", "glass_plate", 14, 1, 14, false)
            .with(ReagentTraits.VESSEL, vessel("glass_plate.json", 14, 1, 14, Vessel.Mouth.BROAD, FILM, false, false))
            .with(PartTraits.ROTATABLE));

    private GlasswareTypes() {
    }

    private static PartType.Builder heater(String name, HeaterSpec spec) {
        return equipment(name, 10, 2, 13, true, true)
                .with(PartTraits.SUPPORT, new Support(2)).with(PartTraits.SOLID).with(PartTraits.ROTATABLE).with(PartTraits.SNEAK_PICKUP)
                .with(ReagentTraits.HEATER, spec)
                .with(PartTraits.HITBOXES, Hitboxes.of(Hitbox.of(new AABB(0, 0, 3, 10, 2, 13)), Hitbox.of(new AABB(0, 0, 0, 10, 1, 3)),
                        panel(new AABB(0, -1, 0, 10, 0, PANEL_LENGTH))))
                .with(PartTraits.CONTROLS, new Controls(List.of(
                        new Controls.Control("dial", panel(new AABB(2.8, -0.05, 0.95, 9.2, 0.3, 2.2)), HeaterBehavior::dial),
                        new Controls.Control("button", panel(new AABB(0.8, -0.05, 0.95, 2.2, 0.3, 2.2)), HeaterBehavior::toggle))));
    }

    private static Hitbox panel(AABB box) {
        return Hitbox.tilted(box, 1, 0, PANEL_DEGREES);
    }

    public static List<PartType> all() {
        return Collections.unmodifiableList(ALL);
    }

    public static String modelFile(PartType type) {
        EmpiricModel model = type.model();
        String path = model == null ? type.id().getPath() : model.id().getPath();
        String name = path.substring(path.lastIndexOf('/') + 1);
        return model != null && model.isObj() ? name : name + ".json";
    }

    public static String name(PartType type) {
        return type.id().getPath();
    }

    private static PartType add(PartType.Builder builder) {
        PartType type = builder.build();
        ALL.add(type);
        return type;
    }

    private static PartType.Builder glass(String name, int width, int height, int depth, boolean obj) {
        return glass(name, name, width, height, depth, obj);
    }

    private static PartType.Builder glass(String name, String model, int width, int height, int depth, boolean obj) {
        ResourceLocation id = Constants.id(name);
        return PartType.builder(id, width, height, depth)
                .model(EmpiricModels.register(Constants.id("block/chemistry/" + model + (obj ? ".obj" : ""))).doubleSided())
                .cell(ReagentBlocks.GLASSWARE)
                .item(() -> ReagentItems.of(id))
                .particles(Blocks.GLASS::defaultBlockState)
                .with(ReagentTraits.TOOLTIP, EquipmentTooltip.INSTANCE);
    }

    private static PartType.Builder equipment(String name, int width, int height, int depth, boolean obj, boolean metal) {
        ResourceLocation id = Constants.id(name);
        return PartType.builder(id, width, height, depth)
                .model(EmpiricModels.register(Constants.id("block/chemistry/" + name + (obj ? ".obj" : ""))))
                .cell(metal ? ReagentBlocks.EQUIPMENT : ReagentBlocks.GLASSWARE)
                .item(() -> ReagentItems.of(id))
                .particles(metal ? Blocks.IRON_BLOCK::defaultBlockState : Blocks.OAK_PLANKS::defaultBlockState)
                .with(PartTraits.OPAQUE)
                .with(ReagentTraits.TOOLTIP, EquipmentTooltip.INSTANCE);
    }

    private static PartType.Builder funnel(String name, int width, int height, int depth) {
        List<ModelBoxes.Segment> segments = ModelBoxes.segments(name + ".obj");
        float bottomHalf = segments.isEmpty() ? 1 : segments.get(0).bottomHalf();
        float topHalf = segments.isEmpty() ? width / 2f : segments.get(segments.size() - 1).topHalf();
        List<AABB> rows = new ArrayList<>();
        for (int h = 0; h < height; h++) {
            double half = bottomHalf + (topHalf - bottomHalf) * (h + 0.5) / height;
            rows.add(new AABB(width / 2.0 - half, h, depth / 2.0 - half, width / 2.0 + half, h + 1, depth / 2.0 + half));
        }
        return glass(name, width, height, depth, true)
                .with(ReagentTraits.FUNNEL, new Funnel(bottomHalf, topHalf))
                .with(PartTraits.SHAPES, new Shapes(rows));
    }

    private static Vessel vessel(String modelFile, int width, int height, int depth, Vessel.Mouth mouth, Set<ResourceLocation> closures,
                                 boolean canDraw, boolean pourThroughFunnel) {
        InteriorProfile profile = InteriorProfile.fromModel(modelFile, InteriorProfile.square(width / 2f, 0.05f, height));
        return new Vessel(profile, capacityOf(profile, width, depth), mouth, closures, canDraw, pourThroughFunnel);
    }

    private static double capacityOf(InteriorProfile profile, int width, int depth) {
        double ml = LiquidGeometry.capacity(profile, width, depth) * ML_PER_CUBIC_PIXEL;
        double step = ml > 100 ? 25 : 5;
        return Math.max(step, Math.round(ml / step) * step);
    }
}
