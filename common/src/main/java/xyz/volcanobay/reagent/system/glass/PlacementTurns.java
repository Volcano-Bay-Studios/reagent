package xyz.volcanobay.reagent.system.glass;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import xyz.volcanobay.empiric.api.part.Piece;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlacementTurns {

    public static final float STEP_DEGREES = 15;

    private static final Map<UUID, Float> TURNS = new ConcurrentHashMap<>();
    public static float clientTurn;

    private PlacementTurns() {
    }

    public static float of(Player player) {
        if (player.level().isClientSide) {
            return clientTurn;
        }
        return TURNS.getOrDefault(player.getUUID(), 0f);
    }

    public static void set(ServerPlayer player, float degrees) {
        TURNS.put(player.getUUID(), snap(degrees));
    }

    public static float snap(float degrees) {
        return Piece.normalizeTurn(Math.round(degrees / STEP_DEGREES) * STEP_DEGREES);
    }
}
