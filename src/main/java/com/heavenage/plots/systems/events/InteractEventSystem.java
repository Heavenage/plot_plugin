package com.heavenage.plots.systems.events;

import com.heavenage.plots.managers.IslandManager;
import com.heavenage.plots.managers.LazyManager;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.dependency.Dependency;
import com.hypixel.hytale.component.dependency.RootDependency;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.event.events.ecs.UseBlockEvent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Collections;
import java.util.Set;

/// Запрещаем интерактив не на своем острове
public class InteractEventSystem extends EntityEventSystem<EntityStore, UseBlockEvent.Pre> {
    private final LazyManager<IslandManager> manager;

    public InteractEventSystem(LazyManager<IslandManager> manager) {
        super(UseBlockEvent.Pre.class);
        this.manager = manager;
    }

    @Override
    public void handle(
            final int index,
            @Nonnull final ArchetypeChunk<EntityStore> archetypeChunk,
            @Nonnull final Store<EntityStore> store,
            @Nonnull final CommandBuffer<EntityStore> commandBuffer,
            @Nonnull final UseBlockEvent.Pre event) {
        Ref<EntityStore> ref = archetypeChunk.getReferenceTo(index);
        PlayerRef playerRef = store.getComponent(ref, PlayerRef.getComponentType());
        World currentWorld = Universe.get().getWorld(playerRef.getWorldUuid());

        var playerSlot = manager.get().getPlayerSlot(playerRef.getUuid());

        if (!playerSlot.containsBlock(event.getTargetBlock().x, event.getTargetBlock().z)){
            if (currentWorld.getName().equals("Island_World") || currentWorld.getName().equals("default")) //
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
