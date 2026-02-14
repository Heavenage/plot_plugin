package com.heavenage.profile.events;

import com.heavenage.profile.managers.IslandManager;
import com.heavenage.profile.managers.LazyManager;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.event.events.player.PlayerConnectEvent;

import java.util.concurrent.CompletableFuture;

public class AssignIslandOnJoinEvent {
    public static void onPlayerSetup(PlayerConnectEvent event, LazyManager<IslandManager> manager){
        var playerRef = event.getPlayerRef();

        CompletableFuture.runAsync(() -> {
            var playerUuid = playerRef.getUuid();

            HytaleLogger.getLogger().atWarning().log(String.format("Player connecting and allocating island: %s", playerUuid));
            manager.get().allocateSlot(playerUuid); // Аллокация слота происходит раньше, чем генерация чанков
            manager.get().loadChunksFromDb(playerUuid);
            // TODO: здесь же подгружать по UUID'у данные об острове игрока через БД
            // TODO: придумать где заспавнить игрока?
        }).join();
    }
}
