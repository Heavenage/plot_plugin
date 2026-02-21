package com.heavenage.plots.events;

import com.heavenage.plots.managers.IslandManager;
import com.heavenage.plots.managers.LazyManager;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.event.events.player.PlayerConnectEvent;

import java.util.concurrent.CompletableFuture;

public class AssignIslandOnJoinEvent {
    /// Выделяем остров игроку, когда он заходит в сеть
    public static void onPlayerSetup(PlayerConnectEvent event, LazyManager<IslandManager> manager){
        var playerRef = event.getPlayerRef();

        CompletableFuture.runAsync(() -> {
            var playerUuid = playerRef.getUuid();

            HytaleLogger.getLogger().atWarning().log(String.format("Player connecting and allocating island: %s", playerUuid));
            manager.get().allocateSlot(playerUuid); // Аллокация слота происходит раньше, чем генерация чанков
            if (manager.get().loadChunksFromDb(playerUuid).isEmpty())
                manager.get().createIsland(playerUuid);

        }).join();
    }
}
