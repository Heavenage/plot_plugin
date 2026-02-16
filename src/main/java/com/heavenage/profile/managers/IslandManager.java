package com.heavenage.profile.managers;

import com.heavenage.database.databases.DatabaseManager;
import com.heavenage.database.databases.models.plots.ModelChunkCachePart;
import com.heavenage.database.databases.models.plots.QueryModelChunkCachePart;
import com.heavenage.profile.models.ChunkCachePart;
import com.heavenage.profile.models.IslandSlot;
import com.heavenage.profile.models.SerializableGeneratedChunk;
import com.heavenage.profile.providers.IslandWorldGenProvider;
import com.heavenage.profile.serializers.ChunkSerializer;
import com.hypixel.hytale.codec.Codec;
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
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.WorldConfig;
import com.hypixel.hytale.server.core.universe.world.chunk.WorldChunk;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.IChunkLoader;
import com.hypixel.hytale.server.core.universe.world.storage.IChunkSaver;
import com.hypixel.hytale.server.core.universe.world.storage.provider.DefaultChunkStorageProvider;
import com.hypixel.hytale.server.core.universe.world.storage.provider.IChunkStorageProvider;
import com.hypixel.hytale.server.core.universe.world.storage.provider.IndexedStorageChunkStorageProvider;
import com.hypixel.hytale.server.core.universe.world.worldgen.*;
import com.hypixel.hytale.server.core.universe.world.worldgen.provider.IWorldGenProvider;
import com.hypixel.hytale.server.core.util.PrefabUtil;
import io.ebean.Transaction;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.nio.ByteBuffer;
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

    private static final Integer ISLAND_CHUNK_SIZE = 2;

    private static final HytaleLogger logger = HytaleLogger.getLogger();

    private final Map<UUID, Object> playerLocks = new ConcurrentHashMap<>();

    private final Map<UUID, List<ChunkCachePart>> islandStateMap = new ConcurrentHashMap<>(); // Подумать над гонкой состояний - первый чанк в списке ебланит при загрузке периодически
    private final Map<Long, UUID> chunkToPlayer = new ConcurrentHashMap<>();

    private final IslandObjectPool islandObjectPool = new IslandObjectPool(10);
    private final Map<UUID, IslandSlot> playerToSlot = new ConcurrentHashMap<>();

    private final World islandWorld;

    public IslandManager(World islandWorld) {
        this.islandWorld = islandWorld;
    }

    private Object getPlayerLock(UUID playerUuid){
        return playerLocks.computeIfAbsent(playerUuid, k -> new Object());
    }

    public UUID getPlayerForChunk(int chunkX, int chunkZ) {
        return chunkToPlayer.get(ChunkUtil.indexChunk(chunkX, chunkZ));
    }

    public IslandSlot getPlayerSlot(UUID playerUuid){
        return playerToSlot.get(playerUuid);
    }

    public ChunkCachePart getCachedChunk(UUID playerUuid, int chunkX, int chunkZ) {
        IslandSlot slot = playerToSlot.get(playerUuid);

        if (slot == null) return null;

        // Преобразуем абсолютные координаты в относительные
        int relX = chunkX - slot.getChunkX();
        int relZ = chunkZ - slot.getChunkZ();
        logger.atWarning().log(String.format("Default (%d, %d) Relative (%d, %d)",
                chunkX, chunkZ,
                relX, relZ));

        synchronized (getPlayerLock(playerUuid)){
            List<ChunkCachePart> parts = islandStateMap.get(playerUuid);
            if (parts != null) {
                for (ChunkCachePart part : parts) {
                    if (part.chunkX == relX && part.chunkZ == relZ) {
                        return part;
                    }
                }
            }
        }

        return null;
    }

    public IslandSlot allocateSlot(UUID playerUuid) {
        IslandSlot slot = islandObjectPool.acquire();
        slot.setOwner(playerUuid);
        playerToSlot.put(playerUuid, slot);

        registerSlot(playerUuid, slot);

        return slot;
    }

    public void releaseSlot(UUID playerUuid) {
        IslandSlot slot = playerToSlot.remove(playerUuid);
        if (slot != null) {
            for (int dx = -ISLAND_CHUNK_SIZE; dx <= ISLAND_CHUNK_SIZE; dx++) {
                for (int dz = -ISLAND_CHUNK_SIZE; dz <= ISLAND_CHUNK_SIZE; dz++) {
                    int absX = slot.getChunkX() + dx;
                    int absZ = slot.getChunkZ() + dz;
                    long chunkIndex = ChunkUtil.indexChunk(absX, absZ);
                    chunkToPlayer.remove(chunkIndex);
                }
            }
            slot.setOwner(null);
            islandObjectPool.release(slot);
            synchronized (getPlayerLock(playerUuid)){
                islandStateMap.remove(playerUuid);
            }
            playerLocks.remove(playerUuid);
        }
    }

    public void registerSlot(UUID playerUuid, IslandSlot slot) {
        // Регистрируем все чанки слота
        for (int dx = -ISLAND_CHUNK_SIZE; dx <= ISLAND_CHUNK_SIZE; dx++) {
            for (int dz = -ISLAND_CHUNK_SIZE; dz <= ISLAND_CHUNK_SIZE; dz++) {
                int absX = slot.getChunkX() + dx;
                int absZ = slot.getChunkZ() + dz;
                long chunkIndex = ChunkUtil.indexChunk(absX, absZ);
                chunkToPlayer.put(chunkIndex, playerUuid);
            }
        }
    }

    /// Сохранение острова игрока в БД
    public void saveChunksToDb(UUID playerUuid, List<ChunkCachePart> parts) {
        var db = DatabaseManager.GetSharedDatabase();
        logger.atWarning().log(String.format(
                "Saving chunks for player %s", playerUuid
        ));

        try (Transaction t = db.beginTransaction()) {

            for (var part : parts){
                part.serializableChunk = new SerializableGeneratedChunk(part.generatedChunk);
                String serializedData = ChunkSerializer.serializeToBase64(part.serializableChunk);

                int updated = db.update(ModelChunkCachePart.class)
                        .set("chunk_data", serializedData)
                        .where()
                        .eq("owner_uuid", playerUuid)
                        .eq("chunk_x", part.chunkX)
                        .eq("chunk_z", part.chunkZ)
                        .update();

                if (updated != 0) continue;

                var model = new ModelChunkCachePart();
                model.OwnerUUID = playerUuid;
                model.X = part.chunkX;
                model.Z = part.chunkZ;
                model.Data = serializedData;
                db.save(model);
            }

            t.commit();
        } catch (Exception e) {
            logger.atSevere().withCause(e).log("Failed to save chunks to DB");
        }
        logger.atWarning().log(String.format(
                "Saving chunks for player %s completed!", playerUuid
        ));
    }

    /// Загрузка острова игрока из БД
    public boolean loadChunksFromDb(UUID playerUuid) {
        var db = DatabaseManager.GetSharedDatabase();
        logger.atWarning().log(String.format(
                "Loading chunks for player %s", playerUuid
        ));

        List<ChunkCachePart> parts = new ArrayList<>();

        try (Transaction t = db.beginTransaction()) {
            List<ModelChunkCachePart> entities = new QueryModelChunkCachePart(db)
                    .where()
                    .eq(QueryModelChunkCachePart.OWNERUUID, playerUuid)
                    .findList();

            for (ModelChunkCachePart entity : entities) {
                try {
                    ChunkCachePart part = new ChunkCachePart();
                    part.chunkX = entity.X;
                    part.chunkZ = entity.Z;
                    part.serializableChunk = ChunkSerializer.deserializeFromBase64(entity.Data);
//                    part.ensureGeneratedChunk();
                    parts.add(part);
                } catch (Exception e) {
                    logger.atSevere().withCause(e).log("Failed to deserialize chunk");
                }
            }

            synchronized (getPlayerLock(playerUuid)){
                islandStateMap.put(playerUuid, parts);
            }
        }

        logger.atWarning().log(String.format(
                "Loading chunks for player %s completed!", playerUuid
        ));
        return !parts.isEmpty();
    }

    public boolean isCacheForPlayerExists(UUID playerUuid){
        synchronized (getPlayerLock(playerUuid)){
            return islandStateMap.containsKey(playerUuid) && !islandStateMap.get(playerUuid).isEmpty();
        }
    }

    public boolean isUserHaveAllocatedIsland(UUID playerUuid){
        return playerToSlot.getOrDefault(playerUuid, null) != null;
    }

    /// Создание острова по умолчанию
    public void createIsland(UUID playerUuid){
        // -- OFFSET MAP FILLING -- //
        var slot = playerToSlot.get(playerUuid);

        logger.atWarning().log(String.format("[ISLAND MANAGER] Creating new island for %s on (%d, %d)", playerUuid, slot.getChunkX(), slot.getChunkZ()));

        // -- ASSET GETTING -- //
        Path foundPath = PrefabStore.get().findAssetPrefabPath(ASSET_NAME);
        if (foundPath == null) return;
        BlockSelection selection = PrefabStore.get().getPrefab(foundPath);

        // -- ASSET PASTING -- //
        islandWorld.execute(() -> {
            Vector3i position = new Vector3i(
                    slot.getChunkX() * 32,  // chunkX → blockX
                    ASSET_HEIGHT,
                    slot.getChunkZ() * 32   // chunkZ → blockZ
            );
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


            List<ChunkCachePart> parts = new ArrayList<>();

            for (int dx = -ISLAND_CHUNK_SIZE; dx <= ISLAND_CHUNK_SIZE; dx++) {
                for (int dz = -ISLAND_CHUNK_SIZE; dz <= ISLAND_CHUNK_SIZE; dz++) {
                    // dx, dz - относительные координаты острова
                    // slot.getChunkX(), slot.getChunkZ() - абсолютные центральные координаты слота
                    // chunkX, chunkZ - абсолютные координаты острова

                    int chunkX = slot.getChunkX() + dx;
                    int chunkZ = slot.getChunkZ() + dz;

                    GeneratedChunk chunk = getChunkColumnForCache(chunkX, chunkZ);
                    ChunkCachePart part = new ChunkCachePart();

                    part.generatedChunk = chunk;
                    part.chunkX = dx;
                    part.chunkZ = dz;
                    parts.add(part);

                }
            }

            synchronized (getPlayerLock(playerUuid)){
                islandStateMap.put(playerUuid, parts);
                saveChunksToDb(playerUuid, parts);
            }
        });
    }

    public void unloadIsland(UUID playerUuid, IslandSlot slot){
        if (slot == null) return;

        CompletableFuture.runAsync(() -> {
            List<ChunkCachePart> parts = new ArrayList<>();

            for (int dx = -ISLAND_CHUNK_SIZE; dx <= ISLAND_CHUNK_SIZE; dx++) {
                for (int dz = -ISLAND_CHUNK_SIZE; dz <= ISLAND_CHUNK_SIZE; dz++) {
                    // dx, dz - относительные координаты острова
                    // slot.getChunkX(), slot.getChunkZ() - абсолютные центральные координаты слота
                    // chunkX, chunkZ - абсолютные координаты острова

                    int chunkX = slot.getChunkX() + dx;
                    int chunkZ = slot.getChunkZ() + dz;

                    GeneratedChunk chunk = getChunkColumnForCache(chunkX, chunkZ);
                    ChunkCachePart part = new ChunkCachePart();

                    part.generatedChunk = chunk;
                    part.chunkX = dx;
                    part.chunkZ = dz;
                    parts.add(part);

                    clearChunk(chunkX, chunkZ);
                    refreshPlayerOnChunk(chunkX, chunkZ);
                }
            }

            saveChunksToDb(playerUuid, parts);
            releaseSlot(playerUuid);
        }, islandWorld);
    }

    /// Инициализирует мир островов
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

        worldConfig.setCanSaveChunks(false);
        worldConfig.setCanUnloadChunks(true);
        // TODO: ограничить кол-во чанков для прогрузки

        // Fixed gametime
        worldConfig.setGameTime(Instant.ofEpochMilli(17 * 1000));
        worldConfig.setGameTimePaused(true);

        worldConfig.setSavingConfig(true);
        worldConfig.markChanged();

        var path = Constants.UNIVERSE_PATH.resolve("worlds").resolve(WORLD_ID);
        return Universe.get().makeWorld(WORLD_ID, path, worldConfig);
    }

    /// Очищает чанк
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
            saver.removeHolder(chunkX, chunkZ);
            saver.flush();
        } catch (Exception e) {
            System.out.println("Error clearing chunk " + chunkX + "," + chunkZ + ": " + e.getMessage());
        }
    }

    /// Обновляет информацию о чанке для игрока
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

        return new GeneratedChunk(
                generatedBlockChunk,
                generatedBlockStateChunk, // TODO: над пофиксить, какого-то хуя дюпает сундуки
                new GeneratedEntityChunk(), // TODO: need to fix somehow
                GeneratedChunk.makeSections()
        );
    }
}
