package com.heavenage.profile.systems.events;

import com.heavenage.profile.managers.IslandManager;
import com.heavenage.profile.managers.LazyManager;
import com.heavenage.profile.providers.IslandWorldGenProvider;
import com.hypixel.hytale.component.*;
import com.hypixel.hytale.component.dependency.Dependency;
import com.hypixel.hytale.component.dependency.RootDependency;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.tick.EntityTickingSystem;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.math.vector.Transform;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.*;
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;
import org.jspecify.annotations.NonNull;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class DeathPreventEventSystem extends EntityTickingSystem<EntityStore> {
    private final LazyManager<IslandManager> manager;

    public DeathPreventEventSystem(LazyManager<IslandManager> manager){
        super();
        this.manager = manager;
    }

    @Nullable
    @Override
    public Query<EntityStore> getQuery() {
        return Query.and(PlayerRef.getComponentType());
    }

    @NonNullDecl
    @Override
    public Set<Dependency<EntityStore>> getDependencies() {
        return Collections.singleton(RootDependency.first());
    }

    @Override
    public void tick(float v, int i, @NonNull ArchetypeChunk<EntityStore> archetypeChunk, @NonNull Store<EntityStore> store, @NonNull CommandBuffer<EntityStore> commandBuffer) {
        Ref<EntityStore> ref = archetypeChunk.getReferenceTo(i);
        Player player = store.getComponent(ref, Player.getComponentType());

        var playerWorld = player.getWorld();
        var islandWorld = Universe.get().getWorld(IslandWorldGenProvider.ID);

        if (!playerWorld.getName().equals(islandWorld.getName())) return;

        PlayerRef playerRef = store.getComponent(ref, PlayerRef.getComponentType());
        UUID playerUuid = store.getComponent(ref, UUIDComponent.getComponentType()).getUuid();
        TransformComponent transformComponent = store.getComponent(ref, TransformComponent.getComponentType());

        if (playerRef != null) {
            if (transformComponent.getTransform().getPosition().getY() > 0) return;

            CompletableFuture.runAsync(() -> {
                var allocatedSlot = manager.get().getPlayerSlot(playerUuid);

                Teleport teleport = Teleport.createForPlayer(islandWorld, new Transform(allocatedSlot.getChunkX() * 32, 65, allocatedSlot.getChunkZ() * 32));
                store.addComponent(ref, Teleport.getComponentType(), teleport);
            }, islandWorld);
        }
    }
}
