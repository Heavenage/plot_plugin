package com.heavenage.profile.events;

import com.heavenage.profile.managers.IslandManager;
import com.heavenage.profile.managers.LazyManager;
import com.heavenage.profile.providers.IslandWorldGenProvider;
import com.hypixel.hytale.math.vector.Transform;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.event.events.player.PlayerReadyEvent;
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport;
import com.hypixel.hytale.server.core.universe.Universe;

import java.util.concurrent.CompletableFuture;

public class TeleportToAssignedIslandEvent {
    /// Телепортируем игрока на выделенный остров, если игрок находится в мире островов
    public static void onPlayerReady(PlayerReadyEvent event, LazyManager<IslandManager> manager){
        var playerRef = event.getPlayerRef();
        var store = playerRef.getStore();
        UUIDComponent uuidComponent = store.getComponent(playerRef, UUIDComponent.getComponentType());
        Player player = store.getComponent(playerRef, Player.getComponentType());
        var playerWorld = player.getWorld();
        var islandWorld = Universe.get().getWorld(IslandWorldGenProvider.ID);

        if (!playerWorld.getName().equals(islandWorld.getName())) return;

        CompletableFuture.runAsync(() -> {
            var playerUuid = uuidComponent.getUuid();
            var allocatedSlot = manager.get().getPlayerSlot(playerUuid);

            Teleport teleport = Teleport.createForPlayer(islandWorld, new Transform(allocatedSlot.getChunkX() * 32, 65, allocatedSlot.getChunkZ() * 32));
            store.addComponent(playerRef, Teleport.getComponentType(), teleport);
        }, islandWorld);
    }
}
