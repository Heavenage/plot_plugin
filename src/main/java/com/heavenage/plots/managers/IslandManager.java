package com.heavenage.plots.managers;

import com.heavenage.database.databases.DatabaseManager;
import com.heavenage.database.databases.models.plots.ModelChunkCachePart;
import com.heavenage.database.databases.models.plots.QueryModelChunkCachePart;
import com.heavenage.plots.models.ChunkCachePart;
import com.heavenage.plots.models.IslandSlot;
import com.heavenage.plots.models.IslandTemplate;
import com.heavenage.plots.providers.IslandWorldGenProvider;
import com.heavenage.plots.providers.chunks.PostgresqlChunkStorageProvider;
import com.heavenage.plots.serializers.ByteArraySerializer;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.RemoveReason;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.math.vector.Transform;
import com.hypixel.hytale.math.vector.Vector3d;
import com.hypixel.hytale.math.vector.Vector3i;
import com.hypixel.hytale.server.core.Constants;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.player.ChunkTracker;
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport;
import com.hypixel.hytale.server.core.prefab.PrefabStore;
import com.hypixel.hytale.server.core.prefab.selection.mask.BlockMask;
import com.hypixel.hytale.server.core.prefab.selection.standard.BlockSelection;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.WorldConfig;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.IChunkLoader;
import com.hypixel.hytale.server.core.universe.world.storage.IChunkSaver;
import com.hypixel.hytale.server.core.universe.world.storage.provider.IChunkStorageProvider;
import com.hypixel.hytale.server.core.universe.world.worldgen.provider.IWorldGenProvider;
import com.hypixel.hytale.server.core.util.PrefabUtil;
import io.ebean.Transaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class IslandManager {
    private static final String WORLD_ID = IslandWorldGenProvider.ID;

    private static final Integer ASSET_HEIGHT = 64;

    private static final Integer ISLAND_CHUNK_SIZE = 2;

    private static final HytaleLogger logger = HytaleLogger.getLogger();
    private static final Logger log = LoggerFactory.getLogger(IslandManager.class);

    private final Map<UUID, Object> playerLocks = new ConcurrentHashMap<>();

    private final Map<UUID, List<ChunkCachePart>> islandStateMap = new ConcurrentHashMap<>();
    private final Map<Long, UUID> chunkToPlayer = new ConcurrentHashMap<>();

    private final IslandObjectPool islandObjectPool = new IslandObjectPool(10);
    private final Map<UUID, IslandSlot> playerToSlot = new ConcurrentHashMap<>();

    private final World islandWorld;

    public IslandManager(World islandWorld) {
        this.islandWorld = islandWorld;
    }

    /// Lock для предотвращения гонки состояний для определенного игрока
    private Object getPlayerLock(UUID playerUuid){
        return playerLocks.computeIfAbsent(playerUuid, k -> new Object());
    }

    public UUID getPlayerForChunk(int chunkX, int chunkZ) {
        return chunkToPlayer.get(ChunkUtil.indexChunk(chunkX, chunkZ));
    }

    public List<ChunkCachePart> getPlayerChunks(UUID playerUuid){
        return islandStateMap.get(playerUuid);
    }

    public IslandSlot getPlayerSlot(UUID playerUuid){
        return playerToSlot.get(playerUuid);
    }

    public boolean isChunkBelongsToPlayer(int chunkX, int chunkZ) {
        UUID player = chunkToPlayer.get(ChunkUtil.indexChunk(chunkX, chunkZ));
        return player != null;
    }

    /// Выделение слота для острова пользователя
    public IslandSlot allocateSlot(UUID playerUuid) {
        IslandSlot slot = islandObjectPool.acquire();
        slot.setOwner(playerUuid);
        playerToSlot.put(playerUuid, slot);

        registerSlot(playerUuid, slot);

        return slot;
    }

    /// Очищение данных об острове и освобождение обратно в пул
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

    /// Пометка чанков слота владельцем
    public void registerSlot(UUID playerUuid, IslandSlot slot) {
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
                String serializedData = ByteArraySerializer.serializeToBase64(part.data);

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
    public List<ChunkCachePart> loadChunksFromDb(UUID playerUuid) {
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
                    part.data = ByteArraySerializer.deserializeFromBase64(entity.Data);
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
        return parts;
    }

    /// Проверка существования локальных данных об острове игрока
    public boolean isCacheForPlayerExists(UUID playerUuid){
        synchronized (getPlayerLock(playerUuid)){
            return islandStateMap.containsKey(playerUuid) && !islandStateMap.get(playerUuid).isEmpty();
        }
    }

    private ByteBuffer getChunkBufferSync(int chunkX, int chunkZ) {
        try {
            IChunkLoader loader = islandWorld.getChunkStore().getLoader();
            if (loader instanceof PostgresqlChunkStorageProvider.DatabaseChunkLoader indexedLoader) {
                return indexedLoader.loadBuffer(chunkX, chunkZ).get();
            }
        } catch (Exception e) {
            logger.atWarning().withCause(e).log("Failed to get chunk buffer");
        }
        return null;
    }

    /// Создание острова по умолчанию
    public void createIsland(UUID playerUuid, IslandTemplate template){
        // -- OFFSET MAP FILLING -- //
        var slot = playerToSlot.get(playerUuid);

        logger.atWarning().log(
                String.format(
                        "[ISLAND MANAGER] Creating new island for %s on (%d, %d) using template %d",
                        playerUuid,
                        slot.getChunkX(),
                        slot.getChunkZ(),
                        template.id
                )
        );

        // -- ASSET GETTING -- //
        Path foundPath = PrefabStore.get().findAssetPrefabPath(template.prefabPath);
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

                    ChunkCachePart part = new ChunkCachePart();

                    var data= getChunkBufferSync(chunkX, chunkZ);
                    if (data == null) continue;
                    part.data = data.array();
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

    /// Выгрузка острова пользователя и последующее сохранение в БД
    public void unloadIsland(UUID playerUuid, IslandSlot slot){
        if (slot == null) return;
        kickPlayersFromIsland(playerUuid);
        CompletableFuture.runAsync(() -> {
            List<ChunkCachePart> parts = new ArrayList<>();
            for (int dx = -ISLAND_CHUNK_SIZE; dx <= ISLAND_CHUNK_SIZE; dx++) {
                for (int dz = -ISLAND_CHUNK_SIZE; dz <= ISLAND_CHUNK_SIZE; dz++) {
                    // dx, dz - относительные координаты острова
                    // slot.getChunkX(), slot.getChunkZ() - абсолютные центральные координаты слота
                    // chunkX, chunkZ - абсолютные координаты острова

                    int chunkX = slot.getChunkX() + dx;
                    int chunkZ = slot.getChunkZ() + dz;
                    ChunkCachePart part = new ChunkCachePart();

                    var data= getChunkBufferSync(chunkX, chunkZ);

                    if (data == null){
                        logger.atWarning().log(String.format("Chunk buffer is null for (%d, %d)", chunkX, chunkZ));
                        continue;
                    }
                    part.data = data.array();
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
        BuilderCodec<? extends IChunkStorageProvider> chunkStorageProviderCodec = (BuilderCodec) IChunkStorageProvider.CODEC.getCodecFor(PostgresqlChunkStorageProvider.ID);
        IChunkStorageProvider chunkStorageProvider = (IChunkStorageProvider) chunkStorageProviderCodec.getDefaultValue();
        worldConfig.setChunkStorageProvider(chunkStorageProvider);

        worldConfig.setCanSaveChunks(true);
        worldConfig.setCanUnloadChunks(true);
        worldConfig.setSaveNewChunks(true);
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

    private void kickPlayersFromIsland(UUID ownerUuid) {
        var slot = getPlayerSlot(ownerUuid);

        // Получаем все ссылки на игроков
        var playerRefs = islandWorld.getPlayerRefs();
        if (playerRefs.isEmpty()) return;

        for (var ref : playerRefs) {
            // Получаем UUID игрока
            var store = islandWorld.getEntityStore().getStore();
            var playerRef = ref.getReference();

            var playerUuid = store.getComponent(playerRef, UUIDComponent.getComponentType()).getUuid();
            var transform = store.getComponent(playerRef, TransformComponent.getComponentType()).getTransform();

            if (playerUuid == null || playerUuid.equals(ownerUuid)) {
                continue; // владелец или неизвестный — пропускаем
            }

            // Получаем позицию игрока
            Vector3d position = transform.getPosition();
            if (position == null) continue;

            int blockX = (int) Math.floor(position.x);
            int blockZ = (int) Math.floor(position.z);

            // Проверяем, находится ли игрок внутри острова
            if (slot.containsBlock(blockX, blockZ)) {
                logger.atInfo().log("Kicking non-owner player %s from island of %s", playerUuid, ownerUuid);

                CompletableFuture.runAsync(() -> {
                    var allocatedSlot = getPlayerSlot(playerUuid);
                    Teleport teleport = Teleport.createForPlayer(islandWorld, new Transform(allocatedSlot.getChunkX() * 32, 65, allocatedSlot.getChunkZ() * 32));
                    store.addComponent(playerRef, Teleport.getComponentType(), teleport);
                }, islandWorld);
            }
        }
    }
}
