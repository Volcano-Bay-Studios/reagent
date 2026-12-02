package xyz.volcanobay.reagent.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;
import xyz.volcanobay.empiric.api.model.EmpiricModel;
import xyz.volcanobay.empiric.api.network.PacketTarget;
import xyz.volcanobay.empiric.api.oct.OctLevel;
import xyz.volcanobay.empiric.api.part.Workspace;
import xyz.volcanobay.empiric.api.part.PartType;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.reagent.client.renderer.GlasswareRenderer;
import xyz.volcanobay.reagent.client.renderer.LiquidRenderer;
import xyz.volcanobay.reagent.system.glass.Closures;
import xyz.volcanobay.reagent.system.glass.traits.Funnel;
import xyz.volcanobay.reagent.item.GlasswareItem;
import xyz.volcanobay.reagent.system.glass.Liquids;
import xyz.volcanobay.reagent.system.glass.Pouring;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;
import xyz.volcanobay.reagent.system.glass.render.InteriorProfile;
import xyz.volcanobay.reagent.system.glass.render.LiquidGeometry;
import xyz.volcanobay.reagent.networking.packet.PourC2SPacket;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PourSession {

    private static final Object HELD = new Object();
    private static final double FULL_TRAVEL_DEGREES = 40;
    private static final double DEGREES_PER_UNIT = 0.15;
    private static final double REACH_SQR = 6 * 6;
    private static final double MIN_POUR_SECONDS = 0.3;
    private static final double MAX_POUR_SECONDS = 4;
    private static final double RETURN_SECONDS = 0.45;
    private static final double LIP_ABOVE_FUNNEL = 0.06;
    private static final double FREEHAND_STEP = 1;
    private static final double SEND_SECONDS = 0.1;
    private static final float POUR_EXTRA = (float) Math.toRadians(8);
    private static final float MAX_TILT = (float) Math.toRadians(160);
    private static final int STREAM_POINTS = 14;

    private enum Phase {
        IDLE, TUNING, POURING, RETURNING
    }

    private static Phase phase = Phase.IDLE;
    private static boolean wasDown;
    private static BlockPos host = BlockPos.ZERO;
    private static UUID pieceId = new UUID(0, 0);
    private static InteractionHand hand = InteractionHand.MAIN_HAND;
    private static int slot;
    private static double value;
    private static double shown;
    private static double enter;
    private static long lastFrame;

    private static double pourMl;
    private static double pourSeconds;
    private static double pourTime;
    private static double heldStart;
    private static double targetStart;
    private static double flow;
    private static double sentMl;
    private static double sinceSend;
    private static PartType heldType;
    private static PartType pourTargetType;
    private static float releaseTilt;
    private static float lastTilt;
    private static double returnTime;

    private static final Map<Integer, Float> LIP_ANGLES = new HashMap<>();
    private static PartType lipType;

    private PourSession() {
    }

    public static double steer(double pitch) {
        if (phase == Phase.TUNING) {
            value += pitch * DEGREES_PER_UNIT / FULL_TRAVEL_DEGREES;
            return 0;
        }
        return phase == Phase.POURING ? 0 : pitch;
    }

    public static boolean locked() {
        return phase == Phase.TUNING || phase == Phase.POURING;
    }

    public static boolean hides(InteractionHand other) {
        return phase != Phase.IDLE && other == hand;
    }

    static void frame(Vec3 camera) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null) {
            finish();
            return;
        }
        boolean down = minecraft.options.keyUse.isDown() && minecraft.screen == null;
        boolean pressed = down && !wasDown;
        wasDown = down;
        if (phase == Phase.IDLE && pressed) {
            start(minecraft, player, level);
        }
        if (phase == Phase.IDLE) {
            return;
        }

        OctLevel oct = OctLevel.get(level);
        Piece owner = Workspace.of(oct, host).find(pieceId);
        ItemStack held = player.getItemInHand(hand);
        GlasswareItem item = held.getItem() instanceof GlasswareItem glassware ? glassware : null;
        boolean reachable = player.distanceToSqr(Vec3.atCenterOf(host)) <= REACH_SQR && player.getInventory().selected == slot;
        if (owner == null || item == null || !Vessel.holds(item.type()) || !reachable) {
            if (phase == Phase.POURING) {
                report(player, sentMl);
            }
            finish();
            return;
        }
        PartType type = item.type();
        long now = System.nanoTime();
        double seconds = Math.min(0.1, (now - lastFrame) / 1.0E9);
        lastFrame = now;
        double heldMl = Liquids.liquidMl(held);
        double targetMl = Liquids.liquidMl(owner.stack);

        if (phase == Phase.TUNING) {
            boolean draws = Vessel.of(type).canDraw;
            double capacity = Vessel.capacityMl(type);
            double maxPour = Math.max(0, Math.min(heldMl, Vessel.capacityMl(owner.type) - targetMl));
            double maxDraw = draws ? Math.max(0, Math.min(capacity - heldMl, targetMl)) : 0;
            value = Mth.clamp(value, -maxDraw / capacity, maxPour / capacity);
            boolean freehand = minecraft.options.keySprint.isDown();
            double ml = amount(value * capacity, Pouring.step(type), maxPour, maxDraw, freehand);
            if (!down) {
                if (ml != 0) {
                    if (ml > 0 && targetMl <= 0.01) {
                        LiquidLevels.setColor(pieceId, LiquidLevels.color(HELD, held, heldMl));
                    } else if (ml < 0 && heldMl <= 0.01) {
                        LiquidLevels.setColor(HELD, Liquids.color(owner.stack));
                    }
                    beginPour(type, owner.type, ml, heldMl, LiquidLevels.shown(pieceId, targetMl));
                } else {
                    beginReturn();
                }
            } else {
                message(player, type, owner, targetMl, ml, freehand, heldMl, maxPour, maxDraw);
                shown += (value - shown) * Math.min(1, seconds * 16);
                enter = Math.min(1, enter + seconds * 5);
            }
        } else if (phase == Phase.POURING) {
            pourTime += seconds;
            sinceSend += seconds;
            if (pourTime >= pourSeconds) {
                send(pourMl - sentMl);
                report(player, pourMl);
                LiquidLevels.set(pieceId, targetStart + pourMl, flow);
                LiquidLevels.release(pieceId);
                beginReturn();
            } else {
                LiquidLevels.set(pieceId, targetStart + pourMl * pourTime / pourSeconds, flow);
                if (sinceSend >= SEND_SECONDS) {
                    send(pourMl * pourTime / pourSeconds - sentMl);
                }
            }
        } else if (phase == Phase.RETURNING) {
            returnTime += seconds;
            if (returnTime >= RETURN_SECONDS) {
                finish();
                return;
            }
        }
        if (minecraft.options.getCameraType().isFirstPerson()) {
            draw(player, camera, type, held, owner, heldMl);
        }
    }

    private static void start(Minecraft minecraft, LocalPlayer player, ClientLevel level) {
        if (!(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        ItemStack held = player.getMainHandItem();
        if (player.isShiftKeyDown() || !(held.getItem() instanceof GlasswareItem item)) {
            return;
        }
        Piece target = Pouring.target(OctLevel.get(level), hit.getBlockPos(), player, item.type(), hit);
        if (target == null || !Pouring.open(held, target)) {
            return;
        }
        phase = Phase.TUNING;
        host = hit.getBlockPos();
        pieceId = target.id;
        hand = InteractionHand.MAIN_HAND;
        slot = player.getInventory().selected;
        value = 0;
        shown = 0;
        enter = 0;
        pourMl = 0;
        lastTilt = 0;
        lastFrame = System.nanoTime();
    }

    private static void send(double ml) {
        sinceSend = 0;
        if (Math.abs(ml) < 1.0E-3) {
            return;
        }
        PacketTarget.server().send(new PourC2SPacket(host, pieceId, hand == InteractionHand.OFF_HAND, ml));
        sentMl += ml;
    }

    private static void report(LocalPlayer player, double ml) {
        if (Math.abs(ml) < 0.05) {
            return;
        }
        double now = ml > 0 ? targetStart + ml : heldStart - ml;
        PartType into = ml > 0 ? pourTargetType : heldType;
        player.displayClientMessage(Component.translatable("message.reagent.moved", String.format("%.1f", Math.abs(ml)),
                Liquids.describe(now, into)), true);
    }

    private static void beginPour(PartType type, PartType targetType, double ml, double heldMl, double targetMl) {
        double rate = Vessel.of(type).mouth.pourMlPerSecond;
        phase = Phase.POURING;
        pourMl = ml;
        pourSeconds = Mth.clamp(Math.abs(ml) / rate, MIN_POUR_SECONDS, MAX_POUR_SECONDS);
        flow = Math.abs(ml) / pourSeconds;
        pourTime = 0;
        heldStart = heldMl;
        targetStart = targetMl;
        heldType = type;
        pourTargetType = targetType;
        sentMl = 0;
        sinceSend = 0;
        releaseTilt = lastTilt;
        enter = 1;
    }

    private static void beginReturn() {
        phase = Phase.RETURNING;
        returnTime = 0;
        releaseTilt = lastTilt;
    }

    private static void finish() {
        if (phase == Phase.POURING) {
            LiquidLevels.release(pieceId);
        }
        if (phase != Phase.IDLE) {
            Minecraft.getInstance().gameRenderer.itemInHandRenderer.itemUsed(hand);
        }
        phase = Phase.IDLE;
    }

    /**
     * @return In millilitres, negative to draw
     */
    private static double amount(double raw, double step, double maxPour, double maxDraw, boolean freehand) {
        double limit = raw >= 0 ? maxPour : maxDraw;
        double size = Math.abs(raw);
        double snap = freehand ? FREEHAND_STEP : step;
        size = Math.round(size / snap) * snap;
        if (limit - size < snap / 2) {
            size = limit;
        }
        size = Math.min(size, limit);
        if (size < 0.05) {
            return 0;
        }
        return raw >= 0 ? size : -size;
    }

    private static void message(LocalPlayer player, PartType type, Piece owner, double targetMl, double ml, boolean freehand,
                                double heldMl, double maxPour, double maxDraw) {
        Component text;
        if (ml == 0) {
            text = Component.translatable(idleKey(type, heldMl, maxPour, maxDraw));
        } else {
            double size = Math.abs(ml);
            String amount = Math.abs(size - Math.round(size)) < 0.05 ? String.format("%.0f", size) : String.format("%.1f", size);
            String key = (ml > 0 ? "message.reagent.pour.pouring" : "message.reagent.pour.drawing") + (freehand ? "_free" : "");
            text = Component.translatable(key, amount)
                    .append(" -> " + Liquids.describe(targetMl + ml, owner.type));
        }
        player.displayClientMessage(text, true);
    }

    private static String idleKey(PartType type, double heldMl, double maxPour, double maxDraw) {
        if (Vessel.of(type).canDraw) {
            return maxPour <= 0 && maxDraw <= 0 ? "message.reagent.pour.nothing_pipet" : "message.reagent.pour.idle_pipet";
        }
        if (heldMl <= 0) {
            return "message.reagent.pour.empty";
        }
        return maxPour <= 0 ? "message.reagent.pour.full" : "message.reagent.pour.idle";
    }

    private static double ease(double t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static double heldShown(double heldMl) {
        return switch (phase) {
            case POURING -> Math.max(0, heldStart - pourMl * pourTime / pourSeconds);
            case RETURNING -> pourMl != 0 ? Math.max(0, heldStart - pourMl) : heldMl;
            default -> heldMl;
        };
    }

    private static float lipAngle(PartType type, double fraction, Vector3f axis) {
        InteriorProfile profile = Vessel.profile(type);
        if (profile == null) {
            return MAX_TILT;
        }
        if (lipType != type) {
            LIP_ANGLES.clear();
            lipType = type;
        }
        int key = (int) Math.round(Mth.clamp(fraction, 0, 1) * 200) * 4 + (Math.abs(axis.x) > Math.abs(axis.z) ? 0 : 1);
        return LIP_ANGLES.computeIfAbsent(key, ignored ->
                LiquidGeometry.lipAngle(profile, type.width(), type.depth(), Mth.clamp(fraction, 0, 1), Math.abs(axis.x) > Math.abs(axis.z)
                        ? new Vector3f(1, 0, 0) : new Vector3f(0, 0, 1)));
    }

    private static void draw(LocalPlayer player, Vec3 camera, PartType type, ItemStack held, Piece target, double heldMl) {
        Piece funnel = Funnel.on(Workspace.of(OctLevel.get(player.level()), host), target);
        int rimY = funnel != null ? funnel.maxY() : target.maxY();
        Vector3d top = new Vector3d(host.getX() + (target.x + target.width() / 2.0) / 16, host.getY() + rimY / 16.0,
                host.getZ() + (target.z + target.depth() / 2.0) / 16);
        Vec3 eyePosition = player.getEyePosition();
        Vector3d eye = new Vector3d(eyePosition.x, eyePosition.y, eyePosition.z);
        Vec3 viewVector = player.getViewVector(1.0f);
        Vector3d look = new Vector3d(viewVector.x, viewVector.y, viewVector.z);
        Vector3d direction = new Vector3d(top.x - eye.x, 0, top.z - eye.z);
        if (direction.lengthSquared() < 1.0E-4) {
            direction.set(look.x, 0, look.z);
        }
        direction.normalize();
        float width = type.width() / 16f;
        float height = type.height() / 16f;
        float depth = type.depth() / 16f;
        Vector3d right = look.cross(0, 1, 0, new Vector3d());
        if (right.lengthSquared() < 1.0E-6) {
            right.set(1, 0, 0);
        } else {
            right.normalize();
        }
        Vector3d handPosition = new Vector3d(eye).fma(0.6, look).fma(0.3, right).add(0, -0.35, 0);
        double entering = ease(enter);
        if (phase == Phase.RETURNING) {
            handPosition.add(0, -0.6, 0);
            entering = 1 - ease((returnTime / RETURN_SECONDS - 0.35) / 0.65);
        }
        int light = LevelRenderer.getLightColor(player.level(), BlockPos.containing(top.x, top.y + 0.1, top.z));
        double inVessel = heldShown(heldMl);
        double capacity = Vessel.capacityMl(type);
        double fraction = capacity > 0 ? Math.min(1, inVessel / capacity) : 0;
        PoseStack pose = new PoseStack();
        Quaternionf tilt = new Quaternionf();
        boolean pouring = phase == Phase.POURING && pourMl > 0;
        if (Vessel.of(type).canDraw) {
            double dip = phase == Phase.TUNING ? shown : pourMl / capacity;
            Vector3d above = new Vector3d(top.x, top.y + 0.10 - dip * 0.14, top.z);
            Vector3d tip = new Vector3d(handPosition).add(0, -height / 2, 0).lerp(above, entering);
            pose.translate(tip.x - camera.x - width / 2, tip.y - camera.y, tip.z - camera.z - depth / 2);
            if (pouring) {
                Vector3f from = new Vector3f((float) (tip.x - camera.x), (float) (tip.y - camera.y), (float) (tip.z - camera.z));
                stream(camera, from, target, light, held, 0.3f / 16);
            }
        } else {
            double reach = Math.max(target.width(), target.depth()) / 32.0;
            boolean mainHand = hand == InteractionHand.MAIN_HAND;
            double sign = mainHand == (player.getMainArm() == HumanoidArm.RIGHT) ? 1 : -1;
            Vector3d lateral = new Vector3d(-direction.z, 0, direction.x).mul(sign);
            Vector3f axis = new Vector3f(0, 1, 0).cross((float) -lateral.x, 0, (float) -lateral.z).normalize();
            float angle = tiltAngle(type, fraction, axis);
            lastTilt = angle;
            double over = phase == Phase.TUNING ? ease(Math.max(0, shown) * 3) : phase == Phase.POURING ? 1 : 1 - ease(returnTime / RETURN_SECONDS * 2);
            Vector3d beside = new Vector3d(top).fma(reach + width / 2 + 0.10, lateral).add(0, height + 0.05, 0);
            Vector3d overTarget = new Vector3d(top).fma(reach - 0.03, lateral).add(0, 0.05, 0);
            if (Vessel.of(type).pourThroughFunnel && Vessel.profile(type) != null) {
                Vector3f offset = lipOffset(type, angle, axis);
                overTarget = new Vector3d(top).add(0, LIP_ABOVE_FUNNEL, 0).sub(offset.x, offset.y, offset.z);
            }
            Vector3d rim = new Vector3d(beside).lerp(overTarget, over).add(0, 0.04 * Math.sin(Math.PI * over), 0);
            rim = new Vector3d(handPosition).add(0, height / 2, 0).lerp(rim, entering);
            tilt.rotationAxis(angle, axis);
            pose.translate(rim.x - camera.x, rim.y - camera.y, rim.z - camera.z);
            pose.mulPose(tilt);
            pose.translate(-width / 2, -height, -depth / 2);
            if (pouring) {
                Quaternionf worldToVessel = new Quaternionf(tilt).conjugate();
                Vector3f lip = LiquidRenderer.lip(type, worldToVessel);
                if (lip != null) {
                    Vector3f from = pose.last().pose().transformPosition(lip.x / 16, lip.y / 16, lip.z / 16, new Vector3f());
                    float sheet = (float) (0.4 + 1.2 * Math.min(1, flow / Vessel.Mouth.WIDE.pourMlPerSecond)) / 16;
                    stream(camera, from, target, light, held, sheet);
                }
            }
        }
        GlasswareRenderer.render(type, inVessel, LiquidLevels.color(HELD, held, Liquids.liquidMl(held)), Closures.get(held), pose, light, OverlayTexture.NO_OVERLAY, new Quaternionf(tilt).conjugate(), EmpiricModel.NO_TINT,
                LiquidLevels.motion(HELD, 0));
    }

    private static Vector3f lipOffset(PartType type, float angle, Vector3f axis) {
        Quaternionf probe = new Quaternionf().rotationAxis(0.3f, axis);
        Vector3f lowest = null;
        for (Vector3f side : List.of(new Vector3f(1, 0, 0), new Vector3f(-1, 0, 0), new Vector3f(0, 0, 1), new Vector3f(0, 0, -1))) {
            if (lowest == null || probe.transform(new Vector3f(side)).y < probe.transform(new Vector3f(lowest)).y) {
                lowest = side;
            }
        }
        float mouth = Vessel.profile(type).mouthHalf() / 16;
        return new Quaternionf().rotationAxis(angle, axis).transform(new Vector3f(lowest).mul(mouth));
    }

    private static float tiltAngle(PartType type, double fraction, Vector3f axis) {
        return switch (phase) {
            case TUNING -> {
                double chosen = Math.max(0, shown);
                InteriorProfile profile = Vessel.profile(type);
                float out = profile == null ? 0 : Math.min(MAX_TILT, LiquidGeometry.pourTilt(profile, type.width(), type.depth(), fraction, chosen,
                        Math.abs(axis.x) > Math.abs(axis.z) ? new Vector3f(1, 0, 0) : new Vector3f(0, 0, 1)));
                yield (float) (out * ease(chosen * 8));
            }
            case POURING -> {
                float pouring = Math.max(releaseTilt, Math.min(MAX_TILT, lipAngle(type, fraction, axis) + POUR_EXTRA));
                yield (float) Mth.lerp(ease(pourTime / 0.15), releaseTilt, pouring);
            }
            case RETURNING -> (float) (releaseTilt * (1 - ease(returnTime / RETURN_SECONDS * 2)));
            case IDLE -> 0;
        };
    }

    private static void stream(Vec3 camera, Vector3f from, Piece target, int light, ItemStack held, float width) {
        double targetMl = LiquidLevels.shown(pieceId, Liquids.liquidMl(target.stack));
        InteriorProfile profile = Vessel.profile(target.type);
        double surface = profile == null ? 0.5 : profile.heightForFraction(targetMl / Vessel.capacityMl(target.type));
        Vector3f centre = new Vector3f((float) (host.getX() + (target.x + target.width() / 2.0) / 16 - camera.x),
                (float) (host.getY() + target.y / 16.0 + target.height() / 32.0 - camera.y),
                (float) (host.getZ() + (target.z + target.depth() / 2.0) / 16 - camera.z));
        float landY = (float) (host.getY() + (target.y + surface) / 16.0 - camera.y);
        Vector3f land = new Vector3f(centre.x + (from.x - centre.x) * 0.3f, landY, centre.z + (from.z - centre.z) * 0.3f);
        if (land.y >= from.y) {
            return;
        }
        List<Vector3f> path = new ArrayList<>();
        for (int i = 0; i < STREAM_POINTS; i++) {
            float s = i / (STREAM_POINTS - 1f);
            path.add(new Vector3f(Mth.lerp(s, from.x, land.x), from.y + (land.y - from.y) * s * s, Mth.lerp(s, from.z, land.z)));
        }
        LiquidRenderer.queueStream(path, width, LiquidLevels.color(HELD, held, Liquids.liquidMl(held)), light, centre);
    }
}
