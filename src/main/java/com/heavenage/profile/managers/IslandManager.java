package com.heavenage.profile.managers;

import com.heavenage.profile.models.ChunkCachePart;
import com.heavenage.profile.providers.IslandWorldGenProvider;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.RemoveReason;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.math.vector.Vector3i;
import com.hypixel.hytale.server.core.Constants;
import com.hypixel.hytale.server.core.modules.entity.player.ChunkTracker;
import com.hypixel.hytale.server.core.prefab.PrefabStore;
import com.hypixel.hytale.server.core.prefab.selection.mask.BlockMask;
import com.hypixel.hytale.server.core.prefab.selection.standard.BlockSelection;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.WorldConfig;
import com.hypixel.hytale.server.core.universe.world.chunk.WorldChunk;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.IChunkLoader;
import com.hypixel.hytale.server.core.universe.world.storage.IChunkSaver;
import com.hypixel.hytale.server.core.universe.world.storage.provider.DefaultChunkStorageProvider;
import com.hypixel.hytale.server.core.universe.world.storage.provider.IChunkStorageProvider;
import com.hypixel.hytale.server.core.universe.world.worldgen.*;
import com.hypixel.hytale.server.core.universe.world.worldgen.provider.IWorldGenProvider;
import com.hypixel.hytale.server.core.util.PrefabUtil;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class IslandManager {
    private static final String WORLD_ID = IslandWorldGenProvider.ID;
    private static final String ASSET_NAME = "Dungeon/Cursed_Crypt/Entrance/Crypt/Crypt_Entrance_001.prefab.json";
    private static final Integer ASSET_HEIGHT = 64;
    private static final Integer CHUNK_OFFSET = 32 * 8;
    private static final Integer MAX_ROW_COUNT = 4;

    private static final Integer ISLAND_CHUNK_SIZE = 2;

    private static final HytaleLogger logger = HytaleLogger.getLogger();

    private Map<UUID, Integer> offsetMap = new ConcurrentHashMap<>();
//    private Map<UUID, GeneratedChunk> islandStateMap = new ConcurrentHashMap<>();
    private Map<UUID, List<ChunkCachePart>> islandStateMap = new ConcurrentHashMap<>();
    private final Map<Long, UUID> chunkToPlayer = new ConcurrentHashMap<>();

    private int lastId;
    private int lastRowId; // для генерации сетки размещения
    private int lastColumnId;
    private final World islandWorld;

    public IslandManager(World islandWorld) {
        this.islandWorld = islandWorld;
        this.lastId = 0;
        this.lastRowId = 0;
        this.lastColumnId = 0;
    }

    public UUID getPlayerForChunk(int chunkX, int chunkZ) {
        return chunkToPlayer.get(ChunkUtil.indexChunk(chunkX, chunkZ));
    }

    public ChunkCachePart getCachedChunk(UUID playerUuid, int chunkX, int chunkZ) {
        List<ChunkCachePart> parts = islandStateMap.get(playerUuid);
        if (parts != null) {
            for (ChunkCachePart part : parts) {
                if (part.chunkX == chunkX && part.chunkZ == chunkZ) {
                    return part;
                }
            }
        }
        return null;
    }

    public void registerPlayerIsland(UUID playerUuid, List<ChunkCachePart> parts) {
        for (ChunkCachePart part : parts) {
            long chunkIndex = ChunkUtil.indexChunk(part.chunkX, part.chunkZ);
            chunkToPlayer.put(chunkIndex, playerUuid);
        }
    }

    public boolean isCacheForPlayerExists(UUID playerUuid){
        return islandStateMap.containsKey(playerUuid) && !islandStateMap.get(playerUuid).isEmpty();
    }


    public void createIsland(UUID playerUuid){
        // -- OFFSET MAP FILLING -- // TODO: change it later
        if (offsetMap.containsKey(playerUuid)) return;

        offsetMap.put(playerUuid, lastId);

        // -- ASSET GETTING -- //
        Path foundPath = PrefabStore.get().findAssetPrefabPath(ASSET_NAME);
        if (foundPath == null) return;
        BlockSelection selection = PrefabStore.get().getPrefab(foundPath);

        // -- ASSET PASTING -- //
        islandWorld.execute(() -> {
//            var position = new Vector3i(1 + (lastColumnId * CHUNK_OFFSET), ASSET_HEIGHT, 1 + (lastRowId * CHUNK_OFFSET)); // TODO: uncomment later
            var position = new Vector3i(1 + (0 * CHUNK_OFFSET), ASSET_HEIGHT, 1 + (0 * CHUNK_OFFSET));
//            var position = new Vector3i(0, 50, 0);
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

            BlockSelection before = selectionToPlace.place(null, islandWorld, Vector3i.ZERO, (BlockMask)null);
            before.setSelectionArea(pasteMin, pasteMax);
            selectionToPlace.setPrefabId(-1);
            selectionToPlace.setPosition(0, 0, 0);
            lastId += 1;
            lastColumnId += 1;
            if (lastId % MAX_ROW_COUNT == 0) {
                lastRowId += 1;
                lastColumnId = 0;
            }
        });
    }

    public void unloadIsland(UUID playerUuid, Vector3i islandPosition){
        CompletableFuture.runAsync(() -> {
            long startIndexChunk = ChunkUtil.indexChunkFromBlock(islandPosition.x, islandPosition.z);
            var xChunk = ChunkUtil.xOfChunkIndex(startIndexChunk);
            var zChunk = ChunkUtil.zOfChunkIndex(startIndexChunk);
//            var playerRef = Universe.get().getPlayer(playerUuid);

            for (int x = (xChunk - ISLAND_CHUNK_SIZE); x <= (xChunk + ISLAND_CHUNK_SIZE); x++){
                for (int z = (zChunk - ISLAND_CHUNK_SIZE); z <= (zChunk + ISLAND_CHUNK_SIZE); z++){
                    int finalZ = z;
                    int finalX = x;

                    var chunk = getChunkColumnForCache(x, z);
                    synchronized (islandStateMap){
                        if (!islandStateMap.containsKey(playerUuid))
                            islandStateMap.put(playerUuid, new ArrayList<>());
                        var cache = new ChunkCachePart();
                        cache.generatedChunk = chunk;
                        cache.chunkX = finalX;
                        cache.chunkZ = finalZ;
                        islandStateMap.get(playerUuid).add(cache);
                    }

                    clearChunk(x, z);
                    refreshPlayerOnChunk(x, z);
                }
            }
            registerPlayerIsland(playerUuid, islandStateMap.get(playerUuid));
            logger.atWarning().log("[ISLAND MANAGER] Player " + playerUuid + " island was registered!");
//            refreshClientChunks(playerRef);
        }, islandWorld);
    }

    /// Возвращает GeneratedChunk для кэширования
    /// chunkX - обычная координата X
    /// chunkZ - обычная координата Z
    private GeneratedChunk getChunkColumnForCache(int chunkX, int chunkZ){
        ChunkStore chunkStore = islandWorld.getChunkStore();
        long indexChunk = ChunkUtil.indexChunkFromBlock(chunkX << 5, chunkZ << 5);

        GeneratedBlockChunk generatedBlockChunk = new GeneratedBlockChunk(indexChunk, chunkX, chunkZ);
        GeneratedBlockStateChunk generatedBlockStateChunk = new GeneratedBlockStateChunk();

        Ref<ChunkStore> chunkRef = chunkStore.getChunkReference(indexChunk);
        Store<ChunkStore> store = chunkRef.getStore();

        var k = 0;

        if (chunkRef != null && store != null) {
            WorldChunk worldChunkComponent = (WorldChunk)store.getComponent(chunkRef, WorldChunk.getComponentType());
            var blockChunk = worldChunkComponent.getBlockChunk();

            for (int x = 0; x < 32; x++) {
                for (int z = 0; z < 32; z++) {
                    var tint = blockChunk.getTint(x, z);
                    generatedBlockChunk.setTint(x, z, tint);
                    for (int y = 0; y < 320; y++){
                        var blockId = blockChunk.getBlock(x, y, z);
                        var envId = blockChunk.getEnvironment(x, y, z);
                        var section = blockChunk.getSectionAtBlockY(y);
                        var rotation = section.getRotationIndex(x, y, z);
                        var filler = section.getFiller(x, y, z);

                        if (blockId != 0){
                            HytaleLogger.getLogger().atWarning().log("Cached non-empty block: " + blockId + " envId: " + envId + " rotation: " + rotation + " filler: " + filler);
                            k += 1;
                        }


                        Holder<ChunkStore> chunkStoreHolder = islandWorld.getBlockComponentHolder(x, y, z);
                        generatedBlockStateChunk.setState(x, y, z, chunkStoreHolder); // полная хуета, но пока работает (относительно), может холдер должен быть какой-то другой?
                        worldChunkComponent.getState(x, y, z);

                        if (envId != 0) {
                            generatedBlockChunk.setEnvironmentColumn(x, z, envId);
                        }

                        generatedBlockChunk.setBlock(x, y, z, blockId, rotation, filler);
                    }
                }
            }
        }

        HytaleLogger.getLogger().atWarning().log("Totally cached " + k + " blocks!");

        return new GeneratedChunk(
                generatedBlockChunk,
                generatedBlockStateChunk, // TODO: над пофиксить, какого-то хуя дюпает сундуки
                new GeneratedEntityChunk(), // TODO: need to fix somehow
                GeneratedChunk.makeSections()
        );
    }

    public static CompletableFuture<World> initializeIslandWorldGen(){
        var world = Universe.get().getWorld(WORLD_ID);
        if (world != null) return CompletableFuture.completedFuture(world);

        WorldConfig worldConfig = new WorldConfig();

        BuilderCodec<? extends IWorldGenProvider> worldGenProviderCodec = (BuilderCodec) IWorldGenProvider.CODEC.getCodecFor(WORLD_ID);
        IWorldGenProvider worldGenProvider = (IWorldGenProvider) worldGenProviderCodec.getDefaultValue();
        worldConfig.setWorldGenProvider(worldGenProvider);

        BuilderCodec<? extends IChunkStorageProvider> chunkStorageProviderCodec = (BuilderCodec) IChunkStorageProvider.CODEC.getCodecFor(DefaultChunkStorageProvider.ID);
        IChunkStorageProvider chunkStorageProvider = (IChunkStorageProvider) chunkStorageProviderCodec.getDefaultValue();
        worldConfig.setChunkStorageProvider(chunkStorageProvider);

        worldConfig.setCanSaveChunks(true);
        worldConfig.setCanUnloadChunks(true);

        // Fixed gametime
        worldConfig.setGameTime(Instant.ofEpochMilli(17 * 1000));
        worldConfig.setGameTimePaused(true);

        worldConfig.setSavingConfig(true);
        worldConfig.markChanged();

        var path = Constants.UNIVERSE_PATH.resolve("worlds").resolve(WORLD_ID);
        return Universe.get().makeWorld(WORLD_ID, path, worldConfig);
    }

    private void clearChunk(int chunkX, int chunkZ){
        try {
            ChunkStore chunkStore = islandWorld.getChunkStore();
            IChunkSaver saver = chunkStore.getSaver();
            if (saver == null)
                return;
            long chunkIndex = ChunkUtil.indexChunk(chunkX, chunkZ);
            try {
                chunkStore.remove(chunkStore.getChunkReference(chunkIndex), RemoveReason.UNLOAD);
            } catch (Exception exception) {}
            saver.removeHolder(chunkX, chunkZ).join();
            saver.flush();
        } catch (Exception e) {
            System.out.println("Error clearing chunk " + chunkX + "," + chunkZ + ": " + e.getMessage());
        }
    }

    private void refreshClientChunks(PlayerRef playerRef){
        /*
        Для отсутствия десинка над поправить GeneratedEntityChunk + вызывать этот рефреш для всех игроков в чанках острова

        Возможно GeneratedEntityChunk править необязательно, т.к. у игроков на чанках должен произойти рефреш
         */
        try{
            ChunkTracker tracker = (ChunkTracker)islandWorld.getEntityStore().getStore().getComponent(playerRef.getReference(), ChunkTracker.getComponentType());
            tracker.unloadAll(playerRef);
        } catch (Exception e) {}
    }

    private void refreshPlayerOnChunk(int chunkX, int chunkZ){ // maybe a bit laggy?
        var playerRefs = islandWorld.getPlayerRefs();

        for (var ref : playerRefs){
            ChunkTracker tracker = (ChunkTracker) islandWorld.getEntityStore().getStore().getComponent(ref.getReference(), ChunkTracker.getComponentType());
            var visibility = tracker.getChunkVisibility(ChunkUtil.indexChunk(chunkX, chunkZ));
            if (visibility != ChunkTracker.ChunkVisibility.NONE){
                tracker.unloadAll(ref);
            }
        }

    }
}
