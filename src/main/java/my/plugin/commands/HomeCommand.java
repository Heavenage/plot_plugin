package my.plugin.commands;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Transform;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import my.plugin.storages.HomeStorage;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;

public class HomeCommand extends AbstractPlayerCommand {

    public HomeCommand() {
        super("home", "Телепортироваться домой");
        requirePermission("homeplugin.home.use");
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
        UUIDComponent uuid = store.getComponent(ref, UUIDComponent.getComponentType());

        var homeData = HomeStorage.getHome(uuid.getUuid());
        if (homeData == null) {
            player.sendMessage(Message.raw("Дом еще не установлен. Используйте /sethome для установки дома"));
            return;
        }

        var mainHome = homeData.MainHome;
        teleportPlayer(player, mainHome.X, mainHome.Y, mainHome.Z);
    }

    public static void teleportPlayer(Player player, int x, int y, int z) {
        World world = player.getWorld();
        if (world == null) return;
        world.execute(() -> {
            if (player.getReference() == null) return;
            Store<EntityStore> store = player.getReference().getStore();
            Teleport teleport = new Teleport(new Transform(x ,y, z));
            store.addComponent(player.getReference(), Teleport.getComponentType(), teleport);
        });
    }
}
