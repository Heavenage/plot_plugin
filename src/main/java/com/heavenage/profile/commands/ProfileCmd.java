package com.heavenage.profile.commands;

import au.ellie.hyui.builders.*;
import au.ellie.hyui.elements.LayoutModeSupported;
import com.heavenage.profile.Locale;
import com.heavenage.profile.utils.UIResourceUtil;
import com.heavenage.profile.utils.UsernameSanitizer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.GameMode;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractAsyncCommand;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;

import javax.swing.*;
import java.util.concurrent.CompletableFuture;

public class ProfileCmd extends AbstractAsyncCommand {

    public ProfileCmd(@NonNullDecl String name, @NonNullDecl String description) {
        super(name, description);
        this.setPermissionGroup(GameMode.Adventure);
    }

    @NonNullDecl
    @Override
    protected CompletableFuture<Void> executeAsync(@NonNullDecl CommandContext commandContext) {
        var sender = commandContext.sender();
        if (!(sender instanceof Player player))
            return CompletableFuture.completedFuture(null);

//        player.getWorldMapTracker().tick(0); вроде как эта строка не делает нихуя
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

            PageBuilder createProfilePage = PageBuilder.detachedPage()
                    .withLifetime(CustomPageLifetime.CanDismiss)
                    .fromHtml(UIResourceUtil.LoadHtml("Common/NewProfile.html"));

            // Установка первого member'a как себя
            createProfilePage.getById("profileOwnerName", LabelBuilder.class).ifPresent(l -> {
                l.withText(playerRef.getUsername() + " (владелец)");
            });

            // Locales
            // TODO: в ui не даёт пропихнуть перевод, тк Message.Translation не записывает знаение сразу
//            playerRef.sendMessage(Locale.PROFILE_NEW_GAME_PROFILE);
//            _createProfilePage.getById("locNewGameProfile", LabelBuilder.class).ifPresent(l -> {
//                l.withText(Locale.PROFILE_NEW_GAME_PROFILE + " asdas");
//            });

            // Btn Create profile
            createProfilePage.addEventListener("createProfileBtn", CustomUIEventBindingType.Activating, (ignored, ctx) -> {
                ctx.getPage().ifPresent(HyUIPage::close);
            });

            // Какого-то хера значение addMemberField становится стандартным после нажатия кнопки, если нет этого бессмысленного эвента
            createProfilePage.addEventListener("addMemberField", CustomUIEventBindingType.ValueChanged, (ignored, ctx) -> {
                String value = ctx.getValue("addMemberField", String.class).orElse("");
                playerRef.sendMessage(Message.raw(value)); // TODO: remove line
            });
            createProfilePage.addEventListener("addMemberBtn", CustomUIEventBindingType.Activating, (ignored, ctx) -> {
                ctx.getById("membersList", GroupBuilder.class).ifPresent(list -> {

                    String username = ctx
                            .getValue("addMemberField", String.class)
                            .orElse("");
                    username = UsernameSanitizer.sanitize(username);
                    if (username.isEmpty())
                        return;

                    // TODO: нужно валидировать UUID игрока

                    playerRef.sendMessage(Message.raw(username));

                    var memberGroup = GroupBuilder.group()
                            .withId("memberGroup" + username)
                            .withLayoutMode(LayoutModeSupported.LayoutMode.Left)
                            .withAnchor(new HyUIAnchor().setBottom(10));
                    var deleteMemberBtn = ButtonBuilder.textButton()
                            .withId("removeMemberBtn" + username)
                            .withAnchor(new HyUIAnchor().setRight(16))
                            .withText("Удалить");
                    var memberUsernameLabel = LabelBuilder.label()
                            .withText(username);

                    memberGroup.addChild(deleteMemberBtn);
                    memberGroup.addChild(memberUsernameLabel);
                    list.addChild(memberGroup);

                    ctx.getPage().ifPresent(page -> page.updatePage(true));
                });
            });


            createProfilePage.open(playerRef, store);

//            player.getPageManager().openCustomPage(ref, store, new CreateProfileUI(playerRef, CustomPageLifetime.CanDismiss));
//            player.sendMessage(Message.raw("hehe removed"));

        }, world);
    }
}
