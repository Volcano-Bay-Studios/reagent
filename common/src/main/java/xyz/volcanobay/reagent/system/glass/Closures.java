package xyz.volcanobay.reagent.system.glass;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.empiric.api.part.PartTraits;
import xyz.volcanobay.empiric.api.part.PartType;
import xyz.volcanobay.reagent.core.Constants;
import xyz.volcanobay.reagent.core.ReagentComponents;
import xyz.volcanobay.reagent.core.ReagentItems;
import xyz.volcanobay.reagent.core.ReagentModels;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;

import java.util.LinkedHashMap;
import java.util.Map;

public final class Closures {

    private static final Map<ResourceLocation, ClosureType> TYPES = new LinkedHashMap<>();

    public static final ClosureType FILM = register(new ClosureType(Constants.id("film"), 25, -40, 90, null, null,
            SoundEvents.WOOL_PLACE, SoundEvents.WOOL_BREAK, SoundEvents.WOOL_BREAK, false));
    public static final ClosureType CORK = register(new ClosureType(Constants.id("cork"), 150, Double.NEGATIVE_INFINITY, 300, ReagentItems.CORK,
            ReagentModels.CORK, SoundEvents.WOOD_PLACE, SoundEvents.BOTTLE_EMPTY, SoundEvents.FIREWORK_ROCKET_BLAST, false));
    public static final ClosureType TUBE = register(new ClosureType(Constants.id("tube"), 150, Double.NEGATIVE_INFINITY, 300, ReagentItems.DELIVERY_CORK,
            ReagentModels.CORK, SoundEvents.WOOD_PLACE, SoundEvents.BOTTLE_EMPTY, SoundEvents.FIREWORK_ROCKET_BLAST, true));

    public static final double STRAIN = 0.8;

    public static final Codec<ClosureType> CODEC = Codec.STRING.comapFlatMap(name -> {
        ClosureType type = byName(name);
        return type != null ? DataResult.success(type) : DataResult.error(() -> "Unknown closure " + name);
    }, type -> type.id.toString());
    public static final StreamCodec<ByteBuf, ClosureType> STREAM_CODEC = ResourceLocation.STREAM_CODEC.map(id -> {
        ClosureType type = get(id);
        if (type == null) {
            throw new DecoderException("Unknown closure " + id);
        }
        return type;
    }, type -> type.id);

    private Closures() {
    }

    public static synchronized ClosureType register(ClosureType type) {
        if (TYPES.containsKey(type.id)) {
            throw new IllegalArgumentException("Closure " + type.id + " is already registered");
        }
        TYPES.put(type.id, type);
        return type;
    }

    public static synchronized @Nullable ClosureType get(ResourceLocation id) {
        return TYPES.get(id);
    }

    private static @Nullable ClosureType byName(String name) {
        ResourceLocation id = name.indexOf(':') < 0 ? Constants.id(name) : ResourceLocation.tryParse(name);
        return id == null ? null : get(id);
    }

    public static @Nullable ClosureType get(ItemStack stack) {
        return stack.get(ReagentComponents.CLOSURE);
    }

    public static boolean sealed(ItemStack stack) {
        return get(stack) != null;
    }

    public static boolean fits(PartType type, ClosureType closure) {
        Vessel vessel = Vessel.of(type);
        return vessel != null && !type.has(PartTraits.HANDHELD) && vessel.closures.contains(closure.id);
    }

    public static boolean apply(ItemStack vessel, PartType type, ClosureType closure) {
        if (sealed(vessel) || !fits(type, closure)) {
            return false;
        }
        vessel.set(ReagentComponents.CLOSURE, closure);
        return true;
    }

    public static @Nullable ClosureType remove(ItemStack vessel) {
        return vessel.remove(ReagentComponents.CLOSURE);
    }
}
