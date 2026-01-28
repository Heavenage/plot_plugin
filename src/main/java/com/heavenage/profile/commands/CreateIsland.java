package com.heavenage.profile.commands;

import com.heavenage.profile.providers.UserIslandWorldGenProvider;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Vector3i;
import com.hypixel.hytale.server.core.Constants;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractAsyncCommand;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.prefab.PrefabStore;
import com.hypixel.hytale.server.core.prefab.selection.mask.BlockMask;
import com.hypixel.hytale.server.core.prefab.selection.standard.BlockSelection;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.WorldConfig;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.universe.world.storage.provider.DefaultChunkStorageProvider;
import com.hypixel.hytale.server.core.universe.world.storage.provider.IChunkStorageProvider;
import com.hypixel.hytale.server.core.universe.world.worldgen.provider.IWorldGenProvider;
import com.hypixel.hytale.server.core.util.PrefabUtil;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;

import java.nio.file.Path;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;

public class CreateIsland extends AbstractAsyncCommand {

    public CreateIsland(@NonNullDecl String name, @NonNullDecl String description) {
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
        var currentWorld = store.getExternalData().getWorld();

        return CompletableFuture.runAsync(() -> {
            PlayerRef playerRef = store.getComponent(ref, PlayerRef.getComponentType());

            // -- WORLD CREATING -- //
            WorldConfig worldConfig = new WorldConfig();

            BuilderCodec<? extends IWorldGenProvider> worldGenProviderCodec = (BuilderCodec)IWorldGenProvider.CODEC.getCodecFor(UserIslandWorldGenProvider.ID);
            IWorldGenProvider worldGenProvider = (IWorldGenProvider)worldGenProviderCodec.getDefaultValue();
            worldConfig.setWorldGenProvider(worldGenProvider);

            BuilderCodec<? extends IChunkStorageProvider> chunkStorageProviderCodec = (BuilderCodec)IChunkStorageProvider.CODEC.getCodecFor(DefaultChunkStorageProvider.ID);
            IChunkStorageProvider chunkStorageProvider = (IChunkStorageProvider)chunkStorageProviderCodec.getDefaultValue();
            worldConfig.setChunkStorageProvider(chunkStorageProvider);

            worldConfig.setCanSaveChunks(true);
            worldConfig.setCanUnloadChunks(true);

            // Fixed gametime
            worldConfig.setGameTime(Instant.ofEpochMilli(17 * 1000));
            worldConfig.setGameTimePaused(true);

            worldConfig.setSavingConfig(true);
            worldConfig.markChanged();

            var playerUuid = playerRef.getUuid().toString();
            var path = Constants.UNIVERSE_PATH.resolve("worlds").resolve(playerUuid);
            var worldCompletableFuture = Universe.get().makeWorld(playerUuid, path, worldConfig);

            // -- ASSET GETTING -- //
            var assetName = "Dungeon/Cursed_Crypt/Entrance/Crypt/Crypt_Entrance_001.prefab.json";
            Path foundPath = PrefabStore.get().findAssetPrefabPath(assetName);
            BlockSelection selection = PrefabStore.get().getPrefab(foundPath);

            // -- ASSET PASTING -- //
            worldCompletableFuture
                    .thenCompose(world -> {
                        return CompletableFuture.runAsync(() -> {
                            var position = new Vector3i(0, 50, 0);
                            var x = position.x;
                            var y = position.y;
                            var z = position.z;

                            Vector3i selMin = selection.getSelectionMin();
                            Vector3i selMax = selection.getSelectionMax();
                            int origPosX = (selMin.x + selMax.x) / 2;
                            int origPosY = selMin.y;
                            int origPosZ = (selMin.z + selMax.z) / 2;
                            int offsetX = x - origPosX;
                            int offsetY = y - origPosY;
                            int offsetZ = z - origPosZ;

                            Vector3i pasteMin = new Vector3i(selMin.x + offsetX, selMin.y + offsetY, selMin.z + offsetZ);
                            Vector3i pasteMax = new Vector3i(selMax.x + offsetX, selMax.y + offsetY, selMax.z + offsetZ);

                            BlockSelection selectionToPlace = selection;
                            selectionToPlace.setPosition(x, y, z);

                            int prefabId = PrefabUtil.getNextPrefabId();
                            selectionToPlace.setPrefabId(prefabId);

                            BlockSelection before = selectionToPlace.place(commandContext.sender(), world, Vector3i.ZERO, (BlockMask)null);
                            before.setSelectionArea(pasteMin, pasteMax);
                            selectionToPlace.setPrefabId(-1);
                            selectionToPlace.setPosition(0, 0, 0);
                        }, world);
                    });
        }, currentWorld);
    }
}
