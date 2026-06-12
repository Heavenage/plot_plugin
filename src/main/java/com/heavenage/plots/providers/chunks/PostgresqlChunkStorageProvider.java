package com.heavenage.plots.providers.chunks;

import com.heavenage.database.databases.DatabaseManager;
import com.heavenage.database.databases.models.plots.ModelChunkCachePart;
import com.heavenage.plots.managers.IslandManager;
import com.heavenage.plots.managers.IslandObjectPool;
import com.heavenage.plots.managers.LazyManager;
import com.heavenage.plots.models.ChunkCachePart;
import com.heavenage.plots.models.IslandSlot;
import com.heavenage.plots.registries.LazyIslandManagerRegistry;
import com.heavenage.plots.serializers.ByteArraySerializer;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.server.core.universe.world.storage.*;
import com.hypixel.hytale.server.core.universe.world.storage.provider.IChunkStorageProvider;
import com.hypixel.hytale.server.core.util.BsonUtil;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import org.bson.BsonDocument;

import javax.annotation.Nonnull;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class PostgresqlChunkStorageProvider implements IChunkStorageProvider<PostgresqlChunkStorageProvider.DatabaseCache> {
    public static final String ID = "PostgresqlChunkStorage";
    public static LazyManager<IslandManager> manager;

    private static final IslandObjectPool TEMP_ISLAND_POOL = new IslandObjectPool(10);
    private static final Map<UUID, IslandSlot> TEMP_MIGRATION_SLOTS = new ConcurrentHashMap<>();

    public PostgresqlChunkStorageProvider(){
        manager = LazyIslandManagerRegistry.getInstance();
    }

    @Nonnull
    public static final BuilderCodec<PostgresqlChunkStorageProvider> CODEC =
            BuilderCodec.<PostgresqlChunkStorageProvider>builder(PostgresqlChunkStorageProvider.class, PostgresqlChunkStorageProvider::new)
                    .documentation("Stores player personal chunk data in PostgreSQL with no disk persistence.")
                    .build();

    @Override
    public <OtherData> DatabaseCache migrateFrom(
            @Nonnull Store<ChunkStore> store,
            IChunkStorageProvider<OtherData> other
    ) throws IOException {
        HytaleLogger logger = HytaleLogger.getLogger();
        logger.atInfo().log("Starting migration to PostgreSQL");

        DatabaseCache newData = this.initialize(store);

        try {
            // 1. Мигрируем старые данные (если есть)
            OtherData oldData = other.initialize(store);
            IChunkLoader oldLoader = other.getLoader(oldData, store);
            LongList oldIndexes = oldLoader.getIndexes();

            for (long index : oldIndexes.toLongArray()) {
                int x = ChunkUtil.xOfChunkIndex(index);
                int z = ChunkUtil.zOfChunkIndex(index);
                Holder<ChunkStore> holder = oldLoader.loadHolder(x, z).join();
                if (holder == null) continue;

                BsonDocument doc = ChunkStore.REGISTRY.serialize(holder);
                byte[] data = BsonUtil.writeToBytes(doc);
                newData.put(x, z, data);
                newData.markAsLoaded(x, z);
            }
            oldLoader.close();
            other.close(oldData, store);

            logger.atInfo().log("Migrated %d chunks from old provider", oldIndexes.size());

            // 2. МИГРИРУЕМ ВСЕ ЧАНКИ ИЗ БД
            var db = DatabaseManager.GetSharedDatabase();
            List<ModelChunkCachePart> allChunks = db.find(ModelChunkCachePart.class).findList();
            logger.atInfo().log("Found %d chunks in database for migration", allChunks.size());

            // Группируем по игроку
            Map<UUID, List<ModelChunkCachePart>> chunksByPlayer = new HashMap<>();
            for (ModelChunkCachePart chunk : allChunks) {
                chunksByPlayer.computeIfAbsent(chunk.OwnerUUID, k -> new ArrayList<>()).add(chunk);
            }

            // Обрабатываем каждого игрока
            for (Map.Entry<UUID, List<ModelChunkCachePart>> entry : chunksByPlayer.entrySet()) {
                UUID playerUuid = entry.getKey();
                List<ModelChunkCachePart> chunks = entry.getValue();

                IslandSlot slot = TEMP_ISLAND_POOL.acquire();
                slot.setOwner(playerUuid);

                for (ModelChunkCachePart chunk : chunks) {
                    int absX = slot.getChunkX() + chunk.X;
                    int absZ = slot.getChunkZ() + chunk.Z;

                    BsonDocument doc = BsonUtil.readFromBytes(ByteArraySerializer.deserializeFromBase64(chunk.Data));
                    Holder<ChunkStore> holder = ChunkStore.REGISTRY.deserialize(doc);
                    if (holder != null) {
                        byte[] data = BsonUtil.writeToBytes(doc);
                        newData.put(absX, absZ, data);
                        newData.markAsLoaded(absX, absZ);
                    }
                }
            }

            logger.atInfo().log("Finished migrating all chunks from database");

            // 3. ОЧИЩАЕМ ВРЕМЕННЫЕ СЛОТЫ ПОСЛЕ МИГРАЦИИ
            for(var user : TEMP_MIGRATION_SLOTS.keySet()){
                TEMP_ISLAND_POOL.release(TEMP_MIGRATION_SLOTS.get(user));
                TEMP_MIGRATION_SLOTS.remove(user);
            }

            return newData;

        } catch (Exception e) {
            logger.atSevere().withCause(e).log("Failed to migrate chunks to PostgreSQL");

            for(var user : TEMP_MIGRATION_SLOTS.keySet()){
                TEMP_ISLAND_POOL.release(TEMP_MIGRATION_SLOTS.get(user));
                TEMP_MIGRATION_SLOTS.remove(user);
            }

            throw new IOException("Migration failed", e);
        }
    }

    @Override
    public DatabaseCache initialize(Store<ChunkStore> store) {
        return new DatabaseCache();
    }

    @Override
    public void delete(
            @Nonnull DatabaseCache cache,
            @Nonnull Store<ChunkStore> store
    ) throws IOException {
        cache.close();
    }

    @Override
    public void close(
            @Nonnull DatabaseCache cache,
            @Nonnull Store<ChunkStore> store
    ) throws IOException {
        cache.close();
    }

    @Nonnull
    @Override
    public IChunkLoader getLoader(
            @Nonnull DatabaseCache cache,
            @Nonnull Store<ChunkStore> store
    ) throws IOException {
        return new DatabaseChunkLoader(store, cache);
    }

    @Nonnull
    @Override
    public IChunkSaver getSaver(
            @Nonnull DatabaseCache cache,
            @Nonnull Store<ChunkStore> store
    ) throws IOException {
        return new DatabaseChunkSaver(store, cache);
    }

    public static class DatabaseCache {
        private final Map<Long, byte[]> cache = new ConcurrentHashMap<>();
        private final Set<Long> loadedFromDb = ConcurrentHashMap.newKeySet(); // чтобы не грузить дважды

        public byte[] get(int cx, int cz) {
            return cache.get(ChunkUtil.indexChunk(cx, cz));
        }

        public void put(int cx, int cz, byte[] value) {
            cache.put(ChunkUtil.indexChunk(cx, cz), value);
        }

        public boolean isLoaded(int cx, int cz) {
            return loadedFromDb.contains(ChunkUtil.indexChunk(cx, cz));
        }

        public void markAsLoaded(int cx, int cz) {
            loadedFromDb.add(ChunkUtil.indexChunk(cx, cz));
        }

        public LongList getIndexes() {
            LongArrayList list = new LongArrayList();
            list.addAll(cache.keySet());
            return list;
        }

        public void remove(int cx, int cz){
            cache.remove(ChunkUtil.indexChunk(cx, cz));
            loadedFromDb.remove(ChunkUtil.indexChunk(cx, cz));
        }

        public void close() {
            cache.clear();
            loadedFromDb.clear();
        }
    }

    public static class DatabaseChunkLoader extends BufferChunkLoader {
        private final DatabaseCache cache;

        public DatabaseChunkLoader(@Nonnull Store<ChunkStore> store, DatabaseCache cache) {
            super(store);
            this.cache = cache;
        }

        @Override
        public CompletableFuture<ByteBuffer> loadBuffer(int x, int z) {
            return CompletableFuture.supplyAsync(() -> {
                if (!manager.get().isChunkBelongsToPlayer(x, z)) {
                    return null; // Hytale сам сгенерирует
                }

                byte[] cached = cache.get(x, z);

                if (cached != null) {
                    return ByteBuffer.wrap(cached);
                }

                // 3. Ленивая загрузка из БД
                if (!cache.isLoaded(x, z)) {
                    UUID playerUuid = manager.get().getPlayerForChunk(x, z);
                    if (playerUuid != null) {
                        var parts = manager.get().getPlayerChunks(playerUuid);
                        for (ChunkCachePart part : parts) {
                            int absX = manager.get().getPlayerSlot(playerUuid).getChunkX() + part.chunkX;
                            int absZ = manager.get().getPlayerSlot(playerUuid).getChunkZ() + part.chunkZ;

                            if (cache.isLoaded(absX, absZ)) continue;

                            cache.put(absX, absZ, part.data);
                            cache.markAsLoaded(absX, absZ);
                        }
                    }
                }

                byte[] data = cache.get(x, z);
                return data != null ? ByteBuffer.wrap(data) : null;
            });
        }

        @Nonnull
        @Override
        public LongList getIndexes() {
            return cache.getIndexes();
        }

        @Override
        public void close() {}
    }

    public static class DatabaseChunkSaver extends BufferChunkSaver {
        private final DatabaseCache cache;

        public DatabaseChunkSaver(@Nonnull Store<ChunkStore> store, DatabaseCache cache) {
            super(store);
            this.cache = cache;
        }

        @Override
        public CompletableFuture<Void> saveBuffer(int x, int z, ByteBuffer buffer) {
            return CompletableFuture.runAsync(() -> {
                if (!manager.get().isChunkBelongsToPlayer(x, z)) {
                    return; // игнорируем
                }

                byte[] data = new byte[buffer.remaining()];
                buffer.get(data);
                cache.put(x, z, data);
                cache.markAsLoaded(x, z);
            });
        }

        @Override
        public CompletableFuture<Void> removeBuffer(int x, int z) {
            return CompletableFuture.runAsync(() -> {
                cache.remove(x, z);
            });
        }

        @Override
        public void flush() {
            // выгрузить кэш в бд?
        }

        @Nonnull
        @Override
        public LongList getIndexes() {
            return cache.getIndexes();
        }

        @Override
        public void close() {}
    }
}
