package com.heavenage.profile.commands;

import com.heavenage.profile.managers.IslandManager;
import com.heavenage.profile.managers.LazyManager;
import com.heavenage.profile.providers.IslandWorldGenProvider;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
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

public class IslandCmd extends AbstractAsyncCommand {
    private final LazyManager<IslandManager> manager;

    public IslandCmd(@NonNullDecl String name, @NonNullDecl String description, LazyManager<IslandManager> manager) {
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

        return CompletableFuture.runAsync(() -> {
            PlayerRef playerRef = store.getComponent(ref, PlayerRef.getComponentType());
            var playerUuid = playerRef.getUuid().toString();
            // -- PLAYER TELEPORTING -- //
            World targetWorld = Universe.get().getWorld(IslandWorldGenProvider.ID);
            Teleport teleport = Teleport.createForPlayer(targetWorld,
                    new Vector3d(0 ,65, 0), // Target position
                    new Vector3f(0, 0, 0)  // Target rotation (pitch, yaw, roll)
            );
            store.addComponent(ref, Teleport.getComponentType(), teleport);
        }, currentWorld);
    }
}
