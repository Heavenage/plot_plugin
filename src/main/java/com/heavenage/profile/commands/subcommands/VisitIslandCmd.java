package com.heavenage.profile.commands.subcommands;

import com.heavenage.profile.managers.IslandManager;
import com.heavenage.profile.managers.LazyManager;
import com.heavenage.profile.providers.IslandWorldGenProvider;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Transform;
import com.hypixel.hytale.math.vector.Vector3d;
import com.hypixel.hytale.math.vector.Vector3f;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractAsyncCommand;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;
import org.jspecify.annotations.NonNull;

import java.util.concurrent.CompletableFuture;

public class VisitIslandCmd extends AbstractAsyncCommand {
    private final LazyManager<IslandManager> manager;

    public VisitIslandCmd(@NonNullDecl String name, @NonNullDecl String description, LazyManager<IslandManager> manager) {
        super(name, description);
        this.manager = manager;
    }

    @Override
    protected @NonNull CompletableFuture<Void> executeAsync(@NonNull CommandContext commandContext) {
        if (!(commandContext.sender() instanceof Player player))
            return CompletableFuture.completedFuture(null);

        Ref<EntityStore> ref = player.getReference();
        Store<EntityStore> store = ref.getStore();
        var currentWorld = store.getExternalData().getWorld();
        var targetWorld = Universe.get().getWorld(IslandWorldGenProvider.ID);

        return CompletableFuture.runAsync(() -> {
            PlayerRef playerRef = store.getComponent(ref, PlayerRef.getComponentType());
            var playerUuid = playerRef.getUuid();
            var allocatedSlot = manager.get().getPlayerSlot(playerUuid);

            Teleport teleport = Teleport.createForPlayer(
                    targetWorld,
                    new Transform(allocatedSlot.getChunkX() * 32, 65, allocatedSlot.getChunkZ() * 32)
            );

            store.addComponent(ref, Teleport.getComponentType(), teleport);
        }, currentWorld);
    }
}
