package com.heavenage.profile.events;

import com.heavenage.profile.managers.IslandManager;
import com.heavenage.profile.managers.LazyManager;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.math.vector.Vector3i;
import com.hypixel.hytale.server.core.event.events.player.PlayerDisconnectEvent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.concurrent.CompletableFuture;

public class UnloadIslandOnLeaveEvent {
    public static void onPlayerDisconnect(PlayerDisconnectEvent event, LazyManager<IslandManager> manager){
        PlayerRef playerRef = event.getPlayerRef();
        var playerUuid = playerRef.getUuid();
        Ref<EntityStore> ref = playerRef.getReference();
        Store<EntityStore> store = ref.getStore();
        var currentWorld = store.getExternalData().getWorld();

        CompletableFuture.runAsync(() -> {

            manager.get().unloadIsland(playerUuid, new Vector3i(1, 63, 1)); // TODO: switch to real position or remove it
            HytaleLogger.getLogger().atInfo().log("Unloaded island of player: " + playerUuid);
        }, currentWorld);
    }
}
