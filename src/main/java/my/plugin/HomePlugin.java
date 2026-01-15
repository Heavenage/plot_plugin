package my.plugin;

import com.hypixel.hytale.server.core.event.events.player.PlayerReadyEvent;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import my.plugin.commands.HomeCommand;
import my.plugin.commands.SetHomeCommand;
import my.plugin.events.SetPlayerPermsEvent;
import my.plugin.storages.HomeStorage;

import javax.annotation.Nonnull;

public class HomePlugin extends JavaPlugin {

    public HomePlugin(@Nonnull JavaPluginInit init) {
        super(init);
    }

    @Override
    protected void setup() {
        HomeStorage.load();

//        PermissionsModule.get().addGroupPermission("Player", Set.of("homeplugin.home.set", "homeplugin.home.use"));

        // Commands
        this.getCommandRegistry().registerCommand(new HomeCommand());
        this.getCommandRegistry().registerCommand(new SetHomeCommand());

        // Events
        this.getEventRegistry().registerGlobal(PlayerReadyEvent.class, SetPlayerPermsEvent::onPlayerReady);
    }

    @Override
    protected void shutdown() {
        HomeStorage.save();
    }
}