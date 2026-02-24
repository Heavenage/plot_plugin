package com.heavenage.plots.pages;

import com.heavenage.plots.managers.IslandManager;
import com.heavenage.plots.managers.IslandTemplateManager;
import com.heavenage.plots.managers.LazyManager;
import com.heavenage.plots.models.IslandTemplate;
import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage;
import com.hypixel.hytale.server.core.ui.PatchStyle;
import com.hypixel.hytale.server.core.ui.Value;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class CreateIslandPage extends InteractiveCustomUIPage<CreateIslandPage.SettingsEventData> {
    private int currentIndex = 0;
    private LazyManager<IslandManager> islandManager;
    private static List<IslandTemplate> AVAILABLE_ISLANDS = new ArrayList<>();

    public CreateIslandPage(PlayerRef playerRef, LazyManager<IslandManager> manager) {
        super(playerRef, CustomPageLifetime.CanDismiss, SettingsEventData.CODEC);
        islandManager = manager;
        AVAILABLE_ISLANDS = IslandTemplateManager.getTemplates();
    }

    @Override
    public void build(Ref<EntityStore> ref, UICommandBuilder commands,
                      UIEventBuilder events, Store<EntityStore> store) {

        commands.append("Pages/SettingsPage.ui");
        PatchStyle style = new PatchStyle(); // TODO: вынести повторения кода
        style.setTexturePath(Value.of(AVAILABLE_ISLANDS.getFirst().previewTexture));
        style.setBorder(Value.of(8));

        commands.setObject(
                "#IslandImage.Background",
                style
        );

        events.addEventBinding(
                CustomUIEventBindingType.Activating,
                "#PreviousButton",
                EventData.of("Action", "previous")
        );

        events.addEventBinding(
                CustomUIEventBindingType.Activating,
                "#ConfirmButton",
                EventData.of("Action", "confirm")
        );

        events.addEventBinding(
                CustomUIEventBindingType.Activating,
                "#NextButton",
                EventData.of("Action", "next")
        );

    }

    @Override
    public void handleDataEvent(Ref<EntityStore> ref, Store<EntityStore> store,
                                SettingsEventData data) {
        var update = new UICommandBuilder();
        PatchStyle style = new PatchStyle();


        switch (data.action){
            case "previous":
                style.setTexturePath(Value.of(AVAILABLE_ISLANDS.get(--currentIndex % AVAILABLE_ISLANDS.size()).previewTexture));
                style.setBorder(Value.of(8));

                update.setObject(
                        "#IslandImage.Background",
                        style
                );

                sendUpdate(update, false);
                break;
            case "next":
                style.setTexturePath(Value.of(AVAILABLE_ISLANDS.get(++currentIndex % AVAILABLE_ISLANDS.size()).previewTexture));
                style.setBorder(Value.of(8));

                update.setObject(
                        "#IslandImage.Background",
                        style
                );

                sendUpdate(update, false);
                break;
            case "confirm":
                islandManager.get().createIsland(playerRef.getUuid(), AVAILABLE_ISLANDS.get(currentIndex % AVAILABLE_ISLANDS.size()));
                playerRef.sendMessage(Message.translation("commands.island.islandCreatedSuccessfully"));
                this.close();
                break;
        }
    }

    public static class SettingsEventData {
        public static final BuilderCodec<SettingsEventData> CODEC =
                BuilderCodec.builder(SettingsEventData.class, SettingsEventData::new)
                        .append(new KeyedCodec<>("Action", Codec.STRING),
                                (d, v) -> d.action = v, d -> d.action).add()
                        .append(new KeyedCodec<>("Index", Codec.INTEGER),
                                (d, v) -> d.index = v, d -> d.index).add()
                        .build();

        public String action;
        public Integer index;
    }
}
