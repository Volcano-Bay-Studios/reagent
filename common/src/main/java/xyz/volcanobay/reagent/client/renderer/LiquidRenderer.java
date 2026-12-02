package xyz.volcanobay.reagent.client.renderer;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.shader.program.ShaderProgram;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import xyz.volcanobay.empiric.api.model.TranslucentDraw;
import xyz.volcanobay.reagent.core.Constants;
import xyz.volcanobay.empiric.api.part.PartType;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;
import xyz.volcanobay.reagent.system.glass.render.InteriorProfile;
import xyz.volcanobay.reagent.system.glass.render.LiquidGeometry;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class LiquidRenderer {

    public static final int LAYER_LIQUID = 1;
    public static final int LAYER_STREAM = 2;
    public static final float ALPHA = 0.72f;
    public static final float STREAM_ALPHA = 0.85f;
    public static final Quaternionfc UPRIGHT = new Quaternionf();

    private static final ResourceLocation SHADER = Constants.id("liquid");
    private static final int CACHE_SIZE = 256;
    private static final Map<Key, LiquidGeometry.Shape> SHAPES = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, LiquidGeometry.Shape> eldest) {
            return size() > CACHE_SIZE;
        }
    };
    @Nullable
    private static ByteBufferBuilder bytes;
    @Nullable
    private static VertexBuffer buffer;

    private LiquidRenderer() {
    }

    /**
     * @param pose      At the vessel's minimum corner, one block to a unit, relative to the camera
     * @param sortPoint Relative to the camera
     */
    public static void queue(PartType type, double ml, int color, Matrix4fc pose, Quaternionfc worldToVessel, int light, Vector3fc sortPoint,
                             Motion motion) {
        LiquidGeometry.Shape shape = shape(type, ml, worldToVessel);
        if (shape.isEmpty()) {
            return;
        }
        Matrix4f matrix = new Matrix4f(pose).scale(1 / 16f);
        TranslucentDraw.queue(new Vector3f(sortPoint), LAYER_LIQUID, context -> draw(context, type, shape, matrix, color, ALPHA, light, motion));
    }

    public static void drawNow(PartType type, double ml, int color, Matrix4fc pose, int light) {
        LiquidGeometry.Shape shape = shape(type, ml, UPRIGHT);
        if (!shape.isEmpty()) {
            draw(TranslucentDraw.immediate(), type, shape, new Matrix4f(pose).scale(1 / 16f), color, ALPHA, light, Motion.idle());
        }
    }

    /**
     * @return In the vessel's own pixels
     */
    public static @Nullable Vector3f lip(PartType type, Quaternionfc worldToVessel) {
        InteriorProfile profile = Vessel.profile(type);
        return profile == null ? null : LiquidGeometry.lip(profile, type.width(), type.depth(), worldToVessel);
    }

    public static void queueStream(List<Vector3f> path, float width, int color, int light, Vector3fc sortPoint) {
        if (path.size() < 2) {
            return;
        }
        List<Vector3f> points = List.copyOf(path);
        TranslucentDraw.queue(new Vector3f(sortPoint), LAYER_STREAM, context -> drawStream(context, points, width, color, light));
    }

    /**
     * @param positions Triangle corners, three floats each, relative to the camera
     * @param sortPoint Relative to the camera
     */
    public static void queueMesh(float[] positions, float[] normals, int argb, int light, Vector3fc sortPoint) {
        TranslucentDraw.queue(new Vector3f(sortPoint), LAYER_STREAM, context -> drawMesh(context, positions, normals, argb, light));
    }

    public static LiquidGeometry.Shape shape(PartType type, double ml, Quaternionfc worldToVessel) {
        InteriorProfile profile = Vessel.profile(type);
        if (profile == null || ml <= 0.01 || Vessel.capacityMl(type) <= 0) {
            return LiquidGeometry.Shape.EMPTY;
        }
        double fraction = Math.min(1, ml / Vessel.capacityMl(type));
        Key key = new Key(type, (int) Math.round(fraction * 1000), quantise(worldToVessel.x()), quantise(worldToVessel.y()),
                quantise(worldToVessel.z()), quantise(worldToVessel.w()));
        return SHAPES.computeIfAbsent(key, ignored -> LiquidGeometry.build(profile, type.width(), type.depth(), fraction, worldToVessel));
    }

    private static int quantise(float value) {
        return Math.round(value * 500);
    }

    private static void draw(TranslucentDraw.Context context, PartType type, LiquidGeometry.Shape shape, Matrix4f pose, int color, float alpha,
                             int light, Motion motion) {
        ShaderProgram shader = VeilRenderSystem.renderer().getShaderManager().getShader(SHADER);
        if (shader == null) {
            return;
        }
        BufferBuilder builder = begin();
        Matrix3f normalMatrix = new Matrix3f(pose).normal();
        float[] positions = shape.positions();
        float[] normals = shape.normals();
        Vector3f point = new Vector3f();
        Vector3f normal = new Vector3f();
        Vector3f surfaceNormal = new Vector3f();
        for (int t = 0; t < shape.triangles(); t++) {
            normalMatrix.transform(normals[t * 3], normals[t * 3 + 1], normals[t * 3 + 2], normal).normalize();
            if (shape.surface()[t]) {
                surfaceNormal.set(normal);
            }
            float lift = shape.surface()[t] ? 1.12f : 1f;
            int argb = shade(color, lift, opacity(color, alpha));
            for (int v = 0; v < 3; v++) {
                int i = t * 9 + v * 3;
                pose.transformPosition(positions[i], positions[i + 1], positions[i + 2], point);
                builder.addVertex(point.x, point.y, point.z).setColor(argb).setNormal(normal.x, normal.y, normal.z);
            }
        }
        Matrix4f local = new Matrix4f(pose).invert();
        submit(context, shader, builder, light, true, true, program -> {
            program.getUniformSafe("LocalMat").setMatrix(local);
            program.getUniformSafe("Centre").setVector(type.width() / 2f, type.depth() / 2f);
            program.getUniformSafe("SurfaceNormal").setVector(surfaceNormal);
            program.getUniformSafe("Phase").setFloat(motion.phase());
            program.getUniformSafe("Swirl").setFloat(motion.swirl());
            program.getUniformSafe("Stir").setFloat(motion.stir());
        });
    }

    private static void drawStream(TranslucentDraw.Context context, List<Vector3f> points, float width, int color, int light) {
        ShaderProgram shader = VeilRenderSystem.renderer().getShaderManager().getShader(SHADER);
        if (shader == null) {
            return;
        }
        BufferBuilder builder = begin();
        int argb = shade(color, 1.05f, Math.min(1, opacity(color, ALPHA) * STREAM_ALPHA / ALPHA));
        Vector3f[] left = new Vector3f[points.size()];
        Vector3f[] right = new Vector3f[points.size()];
        Vector3f[] normals = new Vector3f[points.size()];
        for (int i = 0; i < points.size(); i++) {
            Vector3f before = points.get(Math.max(0, i - 1));
            Vector3f after = points.get(Math.min(points.size() - 1, i + 1));
            Vector3f tangent = new Vector3f(after).sub(before).normalize();
            Vector3f toCamera = new Vector3f(points.get(i)).negate().normalize();
            Vector3f side = new Vector3f(tangent).cross(toCamera);
            if (side.lengthSquared() < 1.0E-6f) {
                side.set(1, 0, 0);
            }
            side.normalize().mul(width / 2);
            left[i] = new Vector3f(points.get(i)).sub(side);
            right[i] = new Vector3f(points.get(i)).add(side);
            normals[i] = new Vector3f(side).cross(tangent).normalize();
        }
        for (int i = 0; i + 1 < points.size(); i++) {
            vertex(builder, left[i], normals[i], argb);
            vertex(builder, right[i], normals[i], argb);
            vertex(builder, right[i + 1], normals[i + 1], argb);
            vertex(builder, left[i], normals[i], argb);
            vertex(builder, right[i + 1], normals[i + 1], argb);
            vertex(builder, left[i + 1], normals[i + 1], argb);
        }
        submit(context, shader, builder, light, false, false, program -> {
            program.getUniformSafe("LocalMat").setMatrix(new Matrix4f());
            program.getUniformSafe("SurfaceNormal").setVector(0, 0, 0);
            program.getUniformSafe("Stir").setFloat(0);
        });
    }

    private static void drawMesh(TranslucentDraw.Context context, float[] positions, float[] normals, int argb, int light) {
        ShaderProgram shader = VeilRenderSystem.renderer().getShaderManager().getShader(SHADER);
        if (shader == null) {
            return;
        }
        BufferBuilder builder = begin();
        for (int i = 0; i + 2 < positions.length; i += 3) {
            builder.addVertex(positions[i], positions[i + 1], positions[i + 2]).setColor(argb).setNormal(normals[i], normals[i + 1], normals[i + 2]);
        }
        submit(context, shader, builder, light, false, false, program -> {
            program.getUniformSafe("LocalMat").setMatrix(new Matrix4f());
            program.getUniformSafe("SurfaceNormal").setVector(0, 0, 0);
            program.getUniformSafe("Stir").setFloat(0);
            program.getUniformSafe("Fresnel").setFloat(0);
        });
    }

    private static void vertex(BufferBuilder builder, Vector3f at, Vector3f normal, int argb) {
        builder.addVertex(at.x, at.y, at.z).setColor(argb).setNormal(normal.x, normal.y, normal.z);
    }

    private static BufferBuilder begin() {
        if (bytes == null) {
            bytes = new ByteBufferBuilder(DefaultVertexFormat.POSITION_COLOR_NORMAL.getVertexSize() * 3 * 512);
        }
        return new BufferBuilder(bytes, VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR_NORMAL);
    }

    private static void submit(TranslucentDraw.Context context, ShaderProgram shader, BufferBuilder builder, int light, boolean cull, boolean writeDepth,
                               Consumer<ShaderProgram> uniforms) {
        MeshData mesh = builder.build();
        if (mesh == null) {
            return;
        }
        if (buffer == null) {
            buffer = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        }
        buffer.bind();
        buffer.upload(mesh);
        context.begin(shader);
        shader.getUniformSafe("LightBlock").setFloat(light & 0xFFFF);
        shader.getUniformSafe("LightSky").setFloat(light >>> 16 & 0xFFFF);
        shader.getUniformSafe("Fresnel").setFloat(1);
        uniforms.accept(shader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(writeDepth);
        if (cull) {
            RenderSystem.enableCull();
        } else {
            RenderSystem.disableCull();
        }
        buffer.draw();
        VertexBuffer.unbind();
        ShaderProgram.unbind();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static float opacity(int color, float fallback) {
        int alpha = color >>> 24;
        return alpha == 0 ? fallback : alpha / 255f;
    }

    private static int shade(int color, float lift, float alpha) {
        int red = Math.min(255, (int) ((color >> 16 & 0xff) * lift));
        int green = Math.min(255, (int) ((color >> 8 & 0xff) * lift));
        int blue = Math.min(255, (int) ((color & 0xff) * lift));
        return (int) (alpha * 255) << 24 | red << 16 | green << 8 | blue;
    }

    /**
     * @param phase In radians
     * @param swirl In radians
     * @param stir  0 to 1
     */
    public record Motion(float phase, float swirl, float stir) {

        public static final double PHASE_PERIOD = Math.PI * 20;
        public static final double IDLE_RATE = 1.2;

        public static double idlePhase() {
            return System.nanoTime() / 1.0E9 * IDLE_RATE % PHASE_PERIOD;
        }

        public static Motion idle() {
            return new Motion((float) idlePhase(), 0, 0);
        }
    }

    public static void clear() {
        SHAPES.clear();
    }

    private record Key(PartType type, int fill, int x, int y, int z, int w) {
    }
}
