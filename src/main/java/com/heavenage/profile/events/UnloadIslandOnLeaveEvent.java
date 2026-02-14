package com.heavenage.profile.events;

import com.heavenage.profile.managers.IslandManager;
import com.heavenage.profile.managers.LazyManager;
import com.heavenage.profile.models.IslandSlot;
import com.heavenage.profile.providers.IslandWorldGenProvider;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.math.vector.Vector3i;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.event.events.player.PlayerDisconnectEvent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.concurrent.CompletableFuture;

public class UnloadIslandOnLeaveEvent {
    /// Выгружаем остров игрока, когда он выходит из сети
    public static void onPlayerDisconnect(PlayerDisconnectEvent event, LazyManager<IslandManager> manager){
        PlayerRef playerRef = event.getPlayerRef();
        var playerUuid = playerRef.getUuid();
        Ref<EntityStore> ref = playerRef.getReference();
        var islandWorld = Universe.get().getWorld(IslandWorldGenProvider.ID);

        CompletableFuture.runAsync(() -> {
            IslandSlot slot = manager.get().getPlayerSlot(playerUuid);
            if (slot != null){
                manager.get().unloadIsland(playerUuid, slot);
                HytaleLogger.getLogger().atInfo().log("Unloaded island of player " + playerUuid);
            }

        }, islandWorld);
    }
}
