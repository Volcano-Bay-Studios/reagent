package xyz.volcanobay.reagent.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.empiric.api.network.PacketTarget;
import xyz.volcanobay.empiric.api.oct.OctLevel;
import xyz.volcanobay.empiric.api.part.Workspace;
import xyz.volcanobay.empiric.api.part.PartContext;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.empiric.api.part.trait.Controls;
import xyz.volcanobay.reagent.system.glass.traits.HeaterSpec;
import xyz.volcanobay.reagent.system.glass.ReagentTraits;
import xyz.volcanobay.reagent.system.glass.sim.HeaterBehavior;
import xyz.volcanobay.reagent.networking.packet.SetpointC2SPacket;
import xyz.volcanobay.reagent.core.ReagentComponents.Heater;

import java.util.UUID;

public final class DialSession {

    private static final double REACH_SQR = 6 * 6;
    private static final double SEND_SECONDS = 0.1;
    private static final double FULL_RANGE = 300;
    private static final double CLICK_MOVEMENT = 3;
    private static final double CLICK_SECONDS = 0.35;

    private static boolean active;
    private static BlockPos host = BlockPos.ZERO;
    private static UUID pieceId = new UUID(0, 0);
    private static @Nullable Controls.Control control;
    private static boolean toggles;
    private static int slot;
    private static int sent;
    private static int chosen;
    private static int start;
    private static double drag;
    private static double minDrag;
    private static double maxDrag;
    private static double moved;
    private static long pressed;
    private static long lastSend;

    private DialSession() {
    }

    static void grab(PartContext context, Controls.Control grabbed, boolean clickToggles) {
        if (active || context.player() == null) {
            return;
        }
        Heater heater = HeaterBehavior.settings(context.piece().stack);
        active = true;
        host = context.pos();
        pieceId = context.piece().id;
        control = grabbed;
        toggles = clickToggles;
        slot = context.player().getInventory().selected;
        start = heater.setpointC();
        sent = start;
        chosen = start;
        drag = 0;
        double along = start / (double) Math.max(1, context.piece().type.get(ReagentTraits.HEATER).maxC);
        minDrag = -along * FULL_RANGE;
        maxDrag = (1 - along) * FULL_RANGE;
        moved = 0;
        pressed = System.nanoTime();
        lastSend = 0;
    }

    /**
     * @return Whether the movement was used up
     */
    public static boolean turn(double yaw, double pitch) {
        if (!active) {
            return false;
        }
        drag = Math.max(minDrag, Math.min(maxDrag, drag + yaw));
        moved += Math.abs(yaw) + Math.abs(pitch);
        return true;
    }

    static void frame() {
        if (!active) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        Piece piece = level == null ? null : Workspace.of(OctLevel.get(level), host).find(pieceId);
        HeaterSpec spec = piece == null ? null : piece.type.get(ReagentTraits.HEATER);
        boolean released = !minecraft.options.keyUse.isDown();
        if (player == null || spec == null || control == null || released || minecraft.screen != null
                || player.getInventory().selected != slot || player.distanceToSqr(Vec3.atCenterOf(host)) > REACH_SQR) {
            finish(released && player != null && spec != null);
            return;
        }
        chosen = HeaterBehavior.setpointAt(spec, start / (double) spec.maxC + drag / FULL_RANGE);
        player.displayClientMessage(HeaterBehavior.describe(new Heater(HeaterBehavior.settings(piece.stack).on(), chosen)), true);
        long now = System.nanoTime();
        if (chosen != sent && (now - lastSend) / 1.0E9 >= SEND_SECONDS) {
            send(chosen, now);
        }
    }

    private static void send(int setpoint, long now) {
        PacketTarget.server().send(new SetpointC2SPacket(host, pieceId, setpoint));
        sent = setpoint;
        lastSend = now;
    }

    private static void finish(boolean released) {
        long now = System.nanoTime();
        if (released && toggles && moved < CLICK_MOVEMENT && (now - pressed) / 1.0E9 < CLICK_SECONDS) {
            PacketTarget.server().send(new SetpointC2SPacket(host, pieceId, SetpointC2SPacket.TOGGLE));
        } else if (chosen != sent) {
            send(chosen, now);
        }
        active = false;
        control = null;
    }
}
