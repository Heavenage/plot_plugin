package com.heavenage.profile;

import com.heavenage.profile.commands.ProfileCmd;
import com.heavenage.profile.commands.ProfilesCmd;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;

import javax.annotation.Nonnull;

public class Main extends JavaPlugin {

//    public static Config<HomeConfig> CONFIG;

    public Main(@Nonnull JavaPluginInit init) {
        super(init);
//        CONFIG = withConfig("Home", HomeConfig.CODEC);
    }

    @Override
    protected void setup() {
//        HomeStorage.load();
//        CONFIG.save();

        // Commands
        this.getCommandRegistry().registerCommand(new ProfileCmd("profileCreate", "open profiles page"));
        this.getCommandRegistry().registerCommand(new ProfilesCmd("profile", "open profiles page"));

        // Events
//        this.getEventRegistry().registerGlobal(PlayerReadyEvent.class, SetPlayerPermsEvent::onPlayerReady);
    }

    @Override
    protected void shutdown() {
//        HomeStorage.save();
    }
}