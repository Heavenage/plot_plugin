package my.plugin.events;

import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.event.events.player.PlayerReadyEvent;
import com.hypixel.hytale.server.core.permissions.PermissionsModule;

public class SetPlayerPermsEvent {

    public static void onPlayerReady(PlayerReadyEvent event) {
        Player player = event.getPlayer();
        UUIDComponent uuid = event.getPlayerRef().getStore().getComponent(event.getPlayerRef(), UUIDComponent.getComponentType());
        PermissionsModule.get().addUserToGroup(uuid.getUuid(), "Player");
    }
}
