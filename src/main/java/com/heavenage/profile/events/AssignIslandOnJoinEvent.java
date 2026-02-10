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
            HytaleLogger.getLogger().atWarning().log(String.format("Player connecting and allocating island: %s", playerRef.getUuid()));
            manager.get().allocateSlot(playerRef.getUuid()); // Аллокация слота происходит раньше, чем генерация чанков
            // TODO: здесь же подгружать по UUID'у данные об острове игрока через БД
        });
    }
}
