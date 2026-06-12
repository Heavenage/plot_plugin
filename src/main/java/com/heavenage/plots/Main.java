package com.heavenage.plots;

import com.heavenage.plots.commands.IslandCommand;
import com.heavenage.plots.events.*;
import com.heavenage.plots.managers.IslandManager;
import com.heavenage.plots.managers.IslandTemplateManager;
import com.heavenage.plots.managers.LazyManager;
import com.heavenage.plots.providers.IslandWorldGenProvider;
import com.heavenage.plots.providers.chunks.PostgresqlChunkStorageProvider;
import com.heavenage.plots.registries.LazyIslandManagerRegistry;
import com.heavenage.plots.systems.events.*;
import com.hypixel.hytale.codec.lookup.Priority;
import com.hypixel.hytale.protocol.packets.asseteditor.AssetEditorActivateButton;
import com.hypixel.hytale.protocol.packets.asseteditor.AssetEditorAsset;
import com.hypixel.hytale.protocol.packets.asseteditor.AssetEditorCreateAsset;
import com.hypixel.hytale.server.core.asset.AssetModule;
import com.hypixel.hytale.server.core.asset.monitor.AssetMonitor;
import com.hypixel.hytale.server.core.event.events.player.*;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.storage.provider.IChunkStorageProvider;
import com.hypixel.hytale.server.core.universe.world.worldgen.provider.IWorldGenProvider;

import javax.annotation.Nonnull;

public class Main extends JavaPlugin {
    private LazyManager<IslandManager> manager = new LazyManager<>();

    public Main(@Nonnull JavaPluginInit init) {
        super(init);
    }

    @Override
    protected void setup() {
        LazyIslandManagerRegistry.setInstance(manager);

        // Register island worldgen provider
        IWorldGenProvider.CODEC.register(
                Priority.DEFAULT,
                IslandWorldGenProvider.ID,
                IslandWorldGenProvider.class,
                IslandWorldGenProvider.CODEC
        );

        getLogger().atFinest().log(IslandWorldGenProvider.ID + " world generation registered. ");

        // Register storage provider
        IChunkStorageProvider.CODEC.register(
                Priority.DEFAULT,
                PostgresqlChunkStorageProvider.ID,
                PostgresqlChunkStorageProvider.class,
                PostgresqlChunkStorageProvider.CODEC
        );

        getLogger().atFinest().log(PostgresqlChunkStorageProvider.ID + " storage provider registered. ");

        // Commands
        this.getCommandRegistry().registerCommand(new IslandCommand(manager));

        // Events
        this.getEventRegistry().registerGlobal(PlayerConnectEvent.class,
                event -> AssignIslandOnJoinEvent.onPlayerSetup(event, manager)
        );

        this.getEventRegistry().registerGlobal(PlayerReadyEvent.class,
                event -> AssignMinionsOnIslandReadyEvent.onPlayerReady(event)
        );

        this.getEventRegistry().registerGlobal(PlayerDisconnectEvent.class,
                event -> UnloadIslandOnLeaveEvent.onPlayerDisconnect(event, manager)
        );

        this.getEventRegistry().registerGlobal(PlayerReadyEvent.class,
                event -> TeleportToAssignedIslandEvent.onPlayerReady(event, manager)
        );

        // ECS Events
        this.getEntityStoreRegistry().registerSystem(new DamageBlockEventSystem(manager));
        this.getEntityStoreRegistry().registerSystem(new BreakBlockEventSystem(manager));
        this.getEntityStoreRegistry().registerSystem(new PlaceBlockEventSystem(manager));
        this.getEntityStoreRegistry().registerSystem(new InteractEventSystem(manager));
        this.getEntityStoreRegistry().registerSystem(new PickupInteractEventSystem(manager));
        this.getEntityStoreRegistry().registerSystem(new DeathPreventEventSystem(manager));
    }

    @Override
    protected void start() {
        IslandManager.initializeIslandWorldGen().whenComplete((world, throwable) -> {
            if (throwable != null) {
                getLogger().atWarning().log("Island init failed: " + throwable.getMessage());
                return;
            }
            manager.init(new IslandManager(world));
        });

        IslandTemplateManager.loadTemplates();
    }

    @Override
    protected void shutdown() {
        // TODO: unload active player islands into db on shutdown
    }
}