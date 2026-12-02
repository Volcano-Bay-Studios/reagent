package xyz.volcanobay.reagent.system.glass.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import xyz.volcanobay.reagent.core.Constants;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class ModelBoxes {

    private static final double EPSILON = 1.0E-4;

    private ModelBoxes() {
    }

    public record Segment(float bottom, float bottomHalf, float top, float topHalf) {
    }

    /**
     * @param file A file in {@code models/block/chemistry/}
     */
    public static List<Segment> segments(String file) {
        List<Segment> segments = new ArrayList<>();
        for (List<Vector3f> mesh : groups(file)) {
            float bottom = Float.MAX_VALUE;
            float top = -Float.MAX_VALUE;
            for (Vector3f point : mesh) {
                bottom = Math.min(bottom, point.y);
                top = Math.max(top, point.y);
            }
            if (top - bottom > EPSILON) {
                segments.add(new Segment(bottom, halfAt(mesh, bottom), top, halfAt(mesh, top)));
            }
        }
        segments.sort(Comparator.comparingDouble(Segment::bottom));
        return segments;
    }

    /**
     * @return In model pixels, or null if it can't be read
     */
    public static @Nullable AABB bounds(String file) {
        Vector3f min = new Vector3f(Float.MAX_VALUE);
        Vector3f max = new Vector3f(-Float.MAX_VALUE);
        boolean any = false;
        for (List<Vector3f> mesh : groups(file)) {
            for (Vector3f point : mesh) {
                min.min(point);
                max.max(point);
                any = true;
            }
        }
        if (!any) {
            return null;
        }
        return new AABB(min.x, min.y, min.z, max.x, max.y, max.z);
    }

    private static float halfAt(List<Vector3f> mesh, float y) {
        float minX = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float minZ = Float.MAX_VALUE;
        float maxZ = -Float.MAX_VALUE;
        for (Vector3f point : mesh) {
            if (Math.abs(point.y - y) < EPSILON) {
                minX = Math.min(minX, point.x);
                maxX = Math.max(maxX, point.x);
                minZ = Math.min(minZ, point.z);
                maxZ = Math.max(maxZ, point.z);
            }
        }
        return Math.min(maxX - minX, maxZ - minZ) / 2;
    }

    private static List<List<Vector3f>> groups(String file) {
        String path = "/assets/" + Constants.MOD_ID + "/models/block/chemistry/" + file;
        try (InputStream in = ModelBoxes.class.getResourceAsStream(path)) {
            if (in == null) {
                return List.of();
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            return file.endsWith(".obj") ? obj(reader) : json(reader);
        } catch (Exception e) {
            Constants.LOG.warn("Couldn't read the shape of model {}", file, e);
            return List.of();
        }
    }

    private static List<List<Vector3f>> json(BufferedReader reader) {
        List<List<Vector3f>> groups = new ArrayList<>();
        JsonObject model = JsonParser.parseReader(reader).getAsJsonObject();
        if (!model.has("elements")) {
            return groups;
        }
        for (JsonElement element : model.getAsJsonArray("elements")) {
            JsonObject object = element.getAsJsonObject();
            Vector3f from = vector(object.get("from"));
            Vector3f to = vector(object.get("to"));
            List<Vector3f> corners = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                corners.add(new Vector3f((i & 1) == 0 ? from.x : to.x, (i & 2) == 0 ? from.y : to.y, (i & 4) == 0 ? from.z : to.z));
            }
            groups.add(corners);
        }
        return groups;
    }

    private static List<List<Vector3f>> obj(BufferedReader reader) throws java.io.IOException {
        List<List<Vector3f>> groups = new ArrayList<>();
        List<Vector3f> current = null;
        String line;
        while ((line = reader.readLine()) != null) {
            String[] tokens = line.trim().split("\\s+");
            if (tokens[0].equals("o") || tokens[0].equals("g")) {
                current = null;
            } else if (tokens[0].equals("v") && tokens.length >= 4) {
                if (current == null) {
                    current = new ArrayList<>();
                    groups.add(current);
                }
                current.add(new Vector3f(Float.parseFloat(tokens[1]) * 16, Float.parseFloat(tokens[2]) * 16, Float.parseFloat(tokens[3]) * 16));
            }
        }
        return groups;
    }

    private static Vector3f vector(JsonElement element) {
        JsonArray array = element.getAsJsonArray();
        return new Vector3f(array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat());
    }
}
