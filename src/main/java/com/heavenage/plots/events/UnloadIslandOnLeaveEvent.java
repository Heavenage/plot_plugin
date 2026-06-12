package com.heavenage.plots.events;

import com.heavenage.minions.MinionApi;
import com.heavenage.plots.managers.IslandManager;
import com.heavenage.plots.managers.LazyManager;
import com.heavenage.plots.models.IslandSlot;
import com.heavenage.plots.providers.IslandWorldGenProvider;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.event.events.player.PlayerDisconnectEvent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.npc.NPCPlugin;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public class UnloadIslandOnLeaveEvent {
    /// Выгружаем остров игрока, когда он выходит из сети
    public static void onPlayerDisconnect(PlayerDisconnectEvent event, LazyManager<IslandManager> manager){
        PlayerRef playerRef = event.getPlayerRef();
        var playerUuid = playerRef.getUuid();
        var islandWorld = Universe.get().getWorld(IslandWorldGenProvider.ID);


//        1. MVP: delay before island snapshot after runtime entity despawn.
//        2. Позже: runtime entity filter в chunk save pipeline.
//        3. Ещё позже: Postgres storage для PlayerMinion, а NPC всегда пересоздаётся из него.
        CompletableFuture.runAsync(() -> {
            MinionApi.getRuntimeEntityService().despawnPlayerMinions(playerUuid);
        }, islandWorld).thenCompose(v -> CompletableFuture.runAsync(() -> {
            IslandSlot slot = manager.get().getPlayerSlot(playerUuid);

            if (slot != null) {
                manager.get().unloadIsland(playerUuid, slot);
                HytaleLogger.getLogger()
                        .atInfo()
                        .log("Unloaded island of player " + playerUuid);
            }
        }, CompletableFuture.delayedExecutor(
                1,
                TimeUnit.SECONDS,
                islandWorld
        )));
    }
}
