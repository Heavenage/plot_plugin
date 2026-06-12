package com.heavenage.plots.events;

import com.heavenage.minions.MinionApi;
import com.heavenage.plots.managers.IslandManager;
import com.heavenage.plots.managers.IslandTemplateManager;
import com.heavenage.plots.managers.LazyManager;
import com.heavenage.plots.providers.IslandWorldGenProvider;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.event.events.player.PlayerConnectEvent;
import com.hypixel.hytale.server.core.universe.Universe;

import java.util.concurrent.CompletableFuture;

public class AssignIslandOnJoinEvent {
    /// Выделяем остров игроку, когда он заходит в сеть
    public static void onPlayerSetup(PlayerConnectEvent event, LazyManager<IslandManager> manager){
        var playerRef = event.getPlayerRef();

        CompletableFuture.runAsync(() -> {
            var playerUuid = playerRef.getUuid();

            HytaleLogger.getLogger().atWarning().log(String.format("Player connecting and allocating island: %s", playerUuid));
            manager.get().allocateSlot(playerUuid); // Аллокация слота происходит раньше, чем генерация чанков
            manager.get().loadChunksFromDb(playerUuid);
        }).join();
    }
}
