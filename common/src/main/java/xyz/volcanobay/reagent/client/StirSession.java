package xyz.volcanobay.reagent.client;

import com.mojang.blaze3d.vertex.PoseStack;
import xyz.volcanobay.empiric.api.network.PacketTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import xyz.volcanobay.empiric.api.model.EmpiricModel;
import xyz.volcanobay.empiric.api.oct.OctLevel;
import xyz.volcanobay.empiric.api.part.Workspace;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.reagent.item.StirStickItem;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;
import xyz.volcanobay.reagent.system.glass.VesselState;
import xyz.volcanobay.reagent.system.glass.render.InteriorProfile;
import xyz.volcanobay.reagent.system.glass.render.ModelBoxes;
import xyz.volcanobay.reagent.networking.packet.StirC2SPacket;
import xyz.volcanobay.reagent.core.ReagentModels;

import java.util.UUID;

public final class StirSession {

    private static final double PUSH = 1.5;
    private static final double DRAG = 3;
    private static final double FULL_SPIN = 900;
    private static final double MAX_SPIN = 1440;
    private static final double SEND_SECONDS = 0.2;
    private static final double REACH_SQR = 6 * 6;
    private static final double SEEN_SPEED = 300;
    private static final float SEEN_STIR = 0.6f;
    private static final long STOP_HOLD_NANOS = 1_500_000_000L;
    private static final float WALL_GAP = 0.7f;
    private static final double MAX_LEAN = Math.toRadians(25);

    private static boolean active;
    private static boolean wasDown;
    private static BlockPos host;
    private static UUID pieceId;
    private static int slot;
    private static double spin;
    private static double omega;
    private static double moved;
    private static double sinceSend;
    private static float lastSent;
    private static long lastFrame;
    private static @Nullable UUID stoppedId;
    private static long stoppedAt;
    private static @Nullable Vector3f rodSize;

    private StirSession() {
    }

    public static double steer(double yaw) {
        if (!active) {
            return yaw;
        }
        moved += Math.abs(yaw);
        return 0;
    }

    public static double steerPitch(double pitch) {
        if (!active) {
            return pitch;
        }
        moved += Math.abs(pitch);
        return 0;
    }

    public static boolean locked() {
        return active;
    }

    public static boolean hides(InteractionHand hand) {
        return active && hand == InteractionHand.MAIN_HAND;
    }

    static void frame() {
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
        if (!active && pressed) {
            start(minecraft, player, level);
        }
        if (!active) {
            return;
        }
        Piece piece = Workspace.of(OctLevel.get(level), host).find(pieceId);
        boolean valid = down && piece != null && StirStickItem.stirrable(piece) && player.getMainHandItem().getItem() instanceof StirStickItem
                && player.getInventory().selected == slot && player.distanceToSqr(Vec3.atCenterOf(host)) <= REACH_SQR;
        if (!valid) {
            finish();
            return;
        }
        long now = System.nanoTime();
        double seconds = Math.max(1.0E-4, Math.min(0.1, (now - lastFrame) / 1.0E9));
        lastFrame = now;
        omega = Math.min(MAX_SPIN, omega * Math.exp(-seconds * DRAG) + moved * PUSH);
        moved = 0;
        spin = (spin + omega * seconds) % 360;
        float strength = strength();
        sinceSend += seconds;
        if (sinceSend >= SEND_SECONDS && (strength > 0.01f || lastSent > 0.01f)) {
            PacketTarget.server().send(new StirC2SPacket(host, pieceId, strength));
            lastSent = strength;
            sinceSend = 0;
        }
        player.displayClientMessage(Component.translatable("message.reagent.stir", Math.round(strength * 100)), true);
    }

    private static float strength() {
        return (float) Math.min(1, omega / FULL_SPIN);
    }

    /**
     * @return 0 to 1
     */
    public static float strength(Piece piece) {
        if (active && piece.id.equals(pieceId)) {
            return strength();
        }
        return isSeenStirring(piece) ? SEEN_STIR : 0;
    }

    private static boolean isSeenStirring(Piece piece) {
        boolean stopped = piece.id.equals(stoppedId) && System.nanoTime() - stoppedAt < STOP_HOLD_NANOS;
        return piece.runtime.has(VesselState.STIRRING) && !stopped;
    }

    private static void start(Minecraft minecraft, LocalPlayer player, ClientLevel level) {
        if (!(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        if (!(player.getMainHandItem().getItem() instanceof StirStickItem)) {
            return;
        }
        Piece target = StirStickItem.target(OctLevel.get(level), hit.getBlockPos(), player, hit);
        if (target == null) {
            return;
        }
        active = true;
        host = hit.getBlockPos();
        pieceId = target.id;
        slot = player.getInventory().selected;
        omega = 0;
        moved = 0;
        sinceSend = SEND_SECONDS;
        lastSent = 0;
        lastFrame = System.nanoTime();
    }

    private static void finish() {
        if (active) {
            if (lastSent > 0.01f) {
                PacketTarget.server().send(new StirC2SPacket(host, pieceId, 0));
            }
            stoppedId = pieceId;
            stoppedAt = System.nanoTime();
        }
        active = false;
        omega = 0;
        moved = 0;
    }

    /**
     * @param pose At the piece's own unrotated corner
     */
    public static void render(Piece piece, PoseStack pose, int light) {
        double angle;
        if (active && piece.id.equals(pieceId)) {
            angle = spin;
        } else if (isSeenStirring(piece)) {
            angle = (System.nanoTime() / 1.0E9 * SEEN_SPEED + (piece.id.hashCode() & 0xff)) % 360;
        } else {
            return;
        }
        InteriorProfile profile = Vessel.profile(piece.type);
        if (profile == null) {
            return;
        }
        Vector3f size = rodSize();
        float bottom = profile.bottom() + 0.3f;
        float mouth = profile.top();
        double reach = Math.max(0, profile.halfAt(bottom) - WALL_GAP);
        reach = Math.min(reach, (mouth - bottom) * Math.tan(MAX_LEAN));
        double radians = Math.toRadians(angle);
        Vector3f tip = new Vector3f((float) (piece.type.width() / 2.0 + reach * Math.cos(radians)), bottom,
                (float) (piece.type.depth() / 2.0 + reach * Math.sin(radians)));
        Vector3f pivot = new Vector3f(piece.type.width() / 2f, mouth, piece.type.depth() / 2f);
        Vector3f along = new Vector3f(pivot).sub(tip).normalize();
        pose.pushPose();
        pose.translate(tip.x / 16, tip.y / 16, tip.z / 16);
        pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, along.x, along.y, along.z));
        pose.translate(-size.x / 32, 0, -size.z / 32);
        ReagentModels.STIR_STICK.get().render(pose, light, OverlayTexture.NO_OVERLAY, EmpiricModel.NO_TINT);
        pose.popPose();
    }

    public static Vector3f rodSize() {
        if (rodSize == null) {
            AABB size = ModelBoxes.bounds("stir_stick.json");
            rodSize = size != null && size.getXsize() > 0 && size.getYsize() > 0 && size.getZsize() > 0
                    ? new Vector3f((float) size.getXsize(), (float) size.getYsize(), (float) size.getZsize()) : new Vector3f(1, 12, 1);
        }
        return rodSize;
    }
}
