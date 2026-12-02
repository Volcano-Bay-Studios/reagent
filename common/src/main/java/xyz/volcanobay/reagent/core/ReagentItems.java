package xyz.volcanobay.reagent.core;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import xyz.volcanobay.empiric.api.part.PartType;
import xyz.volcanobay.empiric.core.registry.Ref;
import xyz.volcanobay.empiric.core.registry.Register;
import xyz.volcanobay.empiric.core.registry.RegisterCallback;
import xyz.volcanobay.empiric.core.registry.RegistrationContext;
import xyz.volcanobay.reagent.item.ChemicalSolidItem;
import xyz.volcanobay.reagent.item.ClosureItem;
import xyz.volcanobay.reagent.item.GlasswareItem;
import xyz.volcanobay.reagent.item.StirStickItem;
import xyz.volcanobay.reagent.system.glass.Closures;
import xyz.volcanobay.reagent.system.glass.GlasswareTypes;
import xyz.volcanobay.reagent.system.glass.ReagentTraits;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ReagentItems {

    private static final Map<ResourceLocation, Ref<GlasswareItem>> BY_TYPE = new LinkedHashMap<>();

    @Register("sealing_film")
    public static final Ref<ClosureItem> SEALING_FILM = Ref.of(() -> new ClosureItem(() -> Closures.FILM, new Item.Properties()));
    @Register("cork")
    public static final Ref<ClosureItem> CORK = Ref.of(() -> new ClosureItem(() -> Closures.CORK, new Item.Properties()));
    @Register("delivery_cork")
    public static final Ref<ClosureItem> DELIVERY_CORK = Ref.of(() -> new ClosureItem(() -> Closures.TUBE, new Item.Properties()));
    @Register("stir_stick")
    public static final Ref<StirStickItem> STIR_STICK = Ref.of(() -> new StirStickItem(new Item.Properties().stacksTo(1)));
    @Register("chemical_solid")
    public static final Ref<ChemicalSolidItem> CHEMICAL_SOLID = Ref.of(() -> new ChemicalSolidItem(new Item.Properties()));

    private ReagentItems() {
    }

    @RegisterCallback
    static void registerGlassware(RegistrationContext context) {
        for (PartType type : GlasswareTypes.all()) {
            boolean single = Vessel.holds(type) || type.has(ReagentTraits.HEATER) || type.has(ReagentTraits.FILTER);
            Item.Properties properties = new Item.Properties().stacksTo(single ? 1 : 16);
            Ref<GlasswareItem> item = context.register("minecraft:item", type.id().getPath(), () -> new GlasswareItem(() -> type, properties));
            BY_TYPE.put(type.id(), item);
        }
    }

    public static GlasswareItem of(PartType type) {
        return of(type.id());
    }

    public static GlasswareItem of(ResourceLocation type) {
        return BY_TYPE.get(type).get();
    }

    public static void fillTab(CreativeModeTab.ItemDisplayParameters parameters, CreativeModeTab.Output output) {
        for (Ref<GlasswareItem> item : BY_TYPE.values()) {
            output.accept(item.get());
        }
        output.accept(STIR_STICK.get());
        output.accept(SEALING_FILM.get());
        output.accept(CORK.get());
        output.accept(DELIVERY_CORK.get());
    }
}
