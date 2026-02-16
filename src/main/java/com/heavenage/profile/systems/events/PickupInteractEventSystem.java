package com.heavenage.profile.systems.events;

import com.heavenage.profile.managers.IslandManager;
import com.heavenage.profile.managers.LazyManager;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.dependency.Dependency;
import com.hypixel.hytale.component.dependency.RootDependency;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.event.events.ecs.InteractivelyPickupItemEvent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Collections;
import java.util.Set;

public class PickupInteractEventSystem extends EntityEventSystem<EntityStore, InteractivelyPickupItemEvent> {
    private final LazyManager<IslandManager> manager;

    public PickupInteractEventSystem(LazyManager<IslandManager> manager) {
        super(InteractivelyPickupItemEvent.class);
        this.manager = manager;
    }

    @Override
    public void handle(
            final int index,
            @Nonnull final ArchetypeChunk<EntityStore> archetypeChunk,
            @Nonnull final Store<EntityStore> store,
            @Nonnull final CommandBuffer<EntityStore> commandBuffer,
            @Nonnull final InteractivelyPickupItemEvent event) {
        Ref<EntityStore> ref = archetypeChunk.getReferenceTo(index);

        PlayerRef playerRef = store.getComponent(ref, PlayerRef.getComponentType());
        var playerSlot = manager.get().getPlayerSlot(playerRef.getUuid());
        if (!playerSlot.containsBlock((int) playerRef.getTransform().getPosition().getX(), (int) playerRef.getTransform().getPosition().getZ())){
            event.setCancelled(true);
        }
    }

    @Nullable
    @Override
    public Query<EntityStore> getQuery() {
        return PlayerRef.getComponentType();
    }

    @NonNullDecl
    @Override
    public Set<Dependency<EntityStore>> getDependencies() {
        return Collections.singleton(RootDependency.first());
    }
}
