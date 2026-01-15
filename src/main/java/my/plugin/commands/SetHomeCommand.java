package my.plugin.commands;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.ItemWithAllMetadata;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.data.PlayerConfigData;
import com.hypixel.hytale.server.core.entity.entities.player.data.PlayerRespawnPointData;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.util.NotificationUtil;
import my.plugin.storages.HomeData;
import my.plugin.storages.HomeDesc;
import my.plugin.storages.HomeStorage;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;

public class SetHomeCommand extends AbstractPlayerCommand {

    public SetHomeCommand() {
        super("sethome", "Сохранить позицию дома", false);
        requirePermission("homeplugin.home.set");
    }

    @Override
    protected void execute(
            @NonNullDecl CommandContext commandContext,
            @NonNullDecl Store<EntityStore> store,
            @NonNullDecl Ref<EntityStore> ref,
            @NonNullDecl PlayerRef playerRef,
            @NonNullDecl World world
    ) {
        Player player = store.getComponent(ref, Player.getComponentType());
        TransformComponent transform = store.getComponent(ref, TransformComponent.getComponentType());
        UUIDComponent uuid = store.getComponent(ref, UUIDComponent.getComponentType());

        var pos = transform.getPosition();
        var worldName = world.getName();

        HomeData homeData = new HomeData();
        homeData.MainHome = new HomeDesc((int)pos.x, (int)pos.y, (int)pos.z, worldName);
        HomeStorage.setHome(uuid.getUuid(), homeData);

        PlayerConfigData playerConfigData = player.getPlayerConfigData();
        PlayerRespawnPointData[] homeSpawnPoint = new PlayerRespawnPointData[]{
                new PlayerRespawnPointData(pos.toVector3i(), pos.clone(), "home")
        };
        playerConfigData.getPerWorldData(worldName).setRespawnPoints(homeSpawnPoint);

        // Good looking Message
        var packetHandler = playerRef.getPacketHandler();
        var primaryMessage = Message.raw("Дом установлен!").color("#00FF00");
        var icon = new ItemStack("Furniture_Village_Bed", 1).toPacket();
        NotificationUtil.sendNotification(
                packetHandler,
                primaryMessage,
                null,
                (ItemWithAllMetadata) icon);

        player.sendMessage(Message.raw("Дом установлен. Используйте /home для телепортации домой"));

        HomeStorage.save();
    }
}
