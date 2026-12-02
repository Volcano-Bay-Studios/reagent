package xyz.volcanobay.reagent.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.reagent.core.Constants;

import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ShiftedTextures {

    private static final int CACHE_SIZE = 256;
    private static final Map<Key, ResourceLocation> CACHE = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, ResourceLocation> eldest) {
            if (size() > CACHE_SIZE) {
                Minecraft.getInstance().getTextureManager().release(eldest.getValue());
                return true;
            }
            return false;
        }
    };

    private ShiftedTextures() {
    }

    /**
     * @param color 0xRRGGBB
     * @return Null if the base can't be read
     */
    public static @Nullable ResourceLocation get(ResourceLocation base, int color) {
        Key key = new Key(base, color & 0xFFFFFF);
        ResourceLocation cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        NativeImage image = read(base);
        if (image == null) {
            return null;
        }
        int[] pixels = image.getPixelsRGBA();
        int reference = ColorShift.average(pixels);
        for (int i = 0; i < pixels.length; i++) {
            int pixel = pixels[i];
            if (pixel >>> 24 != 0) {
                int shifted = ColorShift.shift(swap(pixel), reference, key.color);
                image.setPixelRGBA(i % image.getWidth(), i / image.getWidth(), pixel & 0xFF000000 | swap(shifted));
            }
        }
        ResourceLocation location = Constants.id("shifted/" + base.getNamespace() + "/" + base.getPath() + "_" + Integer.toHexString(key.color));
        Minecraft.getInstance().getTextureManager().register(location, new DynamicTexture(image));
        CACHE.put(key, location);
        return location;
    }

    public static void clear() {
        CACHE.values().forEach(Minecraft.getInstance().getTextureManager()::release);
        CACHE.clear();
    }

    private static int swap(int color) {
        return (color & 0xff) << 16 | color & 0xFF00 | color >> 16 & 0xff;
    }

    private static @Nullable NativeImage read(ResourceLocation base) {
        ResourceLocation file = base.withPath("textures/" + base.getPath() + ".png");
        try (InputStream stream = Minecraft.getInstance().getResourceManager().open(file)) {
            return NativeImage.read(stream);
        } catch (IOException exception) {
            return null;
        }
    }

    private record Key(ResourceLocation base, int color) {
    }
}
