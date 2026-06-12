package com.heavenage.plots.events;

import com.heavenage.minions.MinionApi;
import com.heavenage.plots.providers.IslandWorldGenProvider;
import com.hypixel.hytale.server.core.event.events.player.PlayerReadyEvent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;

public class AssignMinionsOnIslandReadyEvent {
    public static void onPlayerReady(PlayerReadyEvent event){
        var ref = event.getPlayerRef();
        var store = ref.getStore();

        var playerRef = store.getComponent(ref, PlayerRef.getComponentType());
        var islandWorld = Universe.get().getWorld(IslandWorldGenProvider.ID);

        islandWorld.execute(() -> {
            MinionApi.getRuntimeEntityService().spawnPlayerMinions(
                    playerRef,
                    islandWorld,
                    store
            );
        });
    }
}
