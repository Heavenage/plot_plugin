package com.heavenage.profile.commands;

import au.ellie.hyui.builders.PageBuilder;
import com.heavenage.profile.utils.UIResourceUtil;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractAsyncCommand;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;

import java.util.concurrent.CompletableFuture;

public class ProfilesCmd extends AbstractAsyncCommand {

    public ProfilesCmd(@NonNullDecl String name, @NonNullDecl String description) {
        super(name, description);
    }

    @NonNullDecl
    @Override
    protected CompletableFuture<Void> executeAsync(@NonNullDecl CommandContext commandContext) {
        if (!(commandContext.sender() instanceof Player player))
            return CompletableFuture.completedFuture(null);

        Ref<EntityStore> ref = player.getReference();
        if (ref == null || !ref.isValid())
            return CompletableFuture.completedFuture(null);

        Store<EntityStore> store = ref.getStore();
        World world = store.getExternalData().getWorld();
        return CompletableFuture.runAsync(() ->
        {
            PlayerRef playerRef = store.getComponent(ref, PlayerRef.getComponentType());
            if (playerRef == null)
                return;

            PageBuilder profilesPage = PageBuilder.detachedPage()
                    .withLifetime(CustomPageLifetime.CanDismiss)
                    .fromHtml(UIResourceUtil.LoadHtml("Common/Profiles.html"));

            profilesPage.open(playerRef, store);
        }, world);
    }
}
