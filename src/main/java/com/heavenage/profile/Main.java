package com.heavenage.profile;

import com.heavenage.profile.commands.CreateIsland;
import com.heavenage.profile.commands.IslandCmd;
import com.heavenage.profile.providers.UserIslandWorldGenProvider;
import com.hypixel.hytale.codec.lookup.Priority;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.universe.world.worldgen.provider.IWorldGenProvider;

import javax.annotation.Nonnull;

public class Main extends JavaPlugin {
//    public static Config<HomeConfig> CONFIG;

    public Main(@Nonnull JavaPluginInit init) {
        super(init);
//        CONFIG = withConfig("Home", HomeConfig.CODEC);
    }

    @Override
    protected void setup() {
        IWorldGenProvider.CODEC.register(
                Priority.DEFAULT,
                UserIslandWorldGenProvider.ID,
                UserIslandWorldGenProvider.class,
                UserIslandWorldGenProvider.CODEC
        );
//        HomeStorage.load();
//        CONFIG.save();

        // Commands
        this.getCommandRegistry().registerCommand(new CreateIsland("createisland", ""));
        this.getCommandRegistry().registerCommand(new IslandCmd("island", ""));


        // Events
//        this.getEventRegistry().registerGlobal(PlayerReadyEvent.class, SetPlayerPermsEvent::onPlayerReady);
    }

    @Override
    protected void shutdown() {
//        HomeStorage.save();
    }
}