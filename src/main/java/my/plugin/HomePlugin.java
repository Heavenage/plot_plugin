package my.plugin;

import com.hypixel.hytale.server.core.event.events.player.PlayerReadyEvent;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.util.Config;
import my.plugin.commands.HomeCommand;
import my.plugin.commands.SetHomeCommand;
import my.plugin.config.HomeConfig;
import my.plugin.events.SetPlayerPermsEvent;
import my.plugin.events.WelcomeMessageEvent;
import my.plugin.storages.HomeStorage;

import javax.annotation.Nonnull;

public class HomePlugin extends JavaPlugin {

    public static Config<HomeConfig> CONFIG;

    public HomePlugin(@Nonnull JavaPluginInit init) {
        super(init);
        CONFIG = withConfig("Home", HomeConfig.CODEC);
    }

    @Override
    protected void setup() {
        HomeStorage.load();
        CONFIG.save();

        // Commands
        this.getCommandRegistry().registerCommand(new HomeCommand());
        this.getCommandRegistry().registerCommand(new SetHomeCommand());

        // Events
        this.getEventRegistry().registerGlobal(PlayerReadyEvent.class, SetPlayerPermsEvent::onPlayerReady);
        this.getEventRegistry().registerGlobal(PlayerReadyEvent.class, WelcomeMessageEvent::onPlayerReady);
    }

    @Override
    protected void shutdown() {
        HomeStorage.save();
    }
}