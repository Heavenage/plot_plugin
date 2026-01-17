package my.plugin.events;

import com.hypixel.hytale.server.core.event.events.player.PlayerReadyEvent;
import fi.sulku.hytale.TinyMsg;
import my.plugin.HomePlugin;

public class WelcomeMessageEvent {

    public static void onPlayerReady(PlayerReadyEvent playerReadyEvent) {
        var player = playerReadyEvent.getPlayer();
        var message = TinyMsg.parse(HomePlugin.CONFIG.get().WelcomeMessage());
        player.sendMessage(message);
    }

}
