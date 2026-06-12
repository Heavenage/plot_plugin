package com.heavenage.plots.commands.subcommands;

import com.heavenage.plots.managers.IslandManager;
import com.heavenage.plots.managers.LazyManager;
import com.heavenage.plots.pages.CreateIslandPage;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractAsyncCommand;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;
import org.jspecify.annotations.NonNull;

import java.util.concurrent.CompletableFuture;

public class CreateIslandCmd extends AbstractAsyncCommand {
    private final LazyManager<IslandManager> manager;

    public CreateIslandCmd(@NonNullDecl String name, @NonNullDecl String description, LazyManager<IslandManager> manager) {
        super(name, description);
        this.manager = manager;
    }

    @Override
    protected @NonNull CompletableFuture<Void> executeAsync(@NonNull CommandContext commandContext) {
        if (!commandContext.isPlayer())
            return CompletableFuture.completedFuture(null);

        var ref = commandContext.senderAsPlayerRef();
        var store = ref.getStore();
        var currentWorld = store.getExternalData().getWorld();

        return CompletableFuture.runAsync(() -> {
            PlayerRef playerRef = store.getComponent(ref, PlayerRef.getComponentType());
            Player player = store.getComponent(ref, Player.getComponentType());

            if (manager.get().isCacheForPlayerExists(playerRef.getUuid())) {
                playerRef.sendMessage(Message.translation("commands.island.islandAlreadyExistsWarning"));
                return;
            }

            var pageManager = player.getPageManager();

            pageManager.openCustomPage(ref, store, new CreateIslandPage(playerRef, manager));
        }, currentWorld);
    }
}
