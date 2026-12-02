package xyz.volcanobay.reagent.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import xyz.volcanobay.empiric.core.registry.Register;
import xyz.volcanobay.reagent.system.glass.ClosureType;
import xyz.volcanobay.reagent.system.glass.Closures;

public final class ReagentComponents {

    @Register("closure")
    public static final DataComponentType<ClosureType> CLOSURE = DataComponentType.<ClosureType>builder()
            .persistent(Closures.CODEC)
            .networkSynchronized(Closures.STREAM_CODEC)
            .build();

    @Register("heater")
    public static final DataComponentType<Heater> HEATER = DataComponentType.<Heater>builder()
            .persistent(Heater.CODEC)
            .networkSynchronized(Heater.STREAM_CODEC)
            .build();

    @Register("solid")
    public static final DataComponentType<Solid> SOLID = DataComponentType.<Solid>builder()
            .persistent(Solid.CODEC)
            .networkSynchronized(Solid.STREAM_CODEC)
            .build();

    private ReagentComponents() {
    }

    public record Solid(String chemical, double moles, String form) {
        public static final Codec<Solid> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("chemical").forGetter(Solid::chemical),
                Codec.DOUBLE.fieldOf("moles").forGetter(Solid::moles),
                Codec.STRING.fieldOf("form").forGetter(Solid::form)
        ).apply(instance, Solid::new));
        public static final StreamCodec<ByteBuf, Solid> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Solid::chemical,
                ByteBufCodecs.DOUBLE, Solid::moles,
                ByteBufCodecs.STRING_UTF8, Solid::form,
                Solid::new);
    }

    public record Heater(boolean on, int setpointC) {
        public static final Heater DEFAULT = new Heater(false, 100);
        public static final Codec<Heater> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.BOOL.fieldOf("on").forGetter(Heater::on),
                Codec.INT.fieldOf("setpoint").forGetter(Heater::setpointC)
        ).apply(instance, Heater::new));
        public static final StreamCodec<ByteBuf, Heater> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Heater::on,
                ByteBufCodecs.VAR_INT, Heater::setpointC,
                Heater::new);
    }
}
