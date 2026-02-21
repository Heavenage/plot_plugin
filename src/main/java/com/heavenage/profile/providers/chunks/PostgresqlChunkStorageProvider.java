package com.heavenage.profile.providers.chunks;

import com.heavenage.profile.managers.IslandManager;
import com.heavenage.profile.managers.LazyManager;
import com.heavenage.profile.models.ChunkCachePart;
import com.heavenage.profile.models.IslandSlot;
import com.heavenage.profile.registries.LazyIslandManagerRegistry;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.server.core.universe.world.storage.*;
import com.hypixel.hytale.server.core.universe.world.storage.provider.IChunkStorageProvider;
import com.hypixel.hytale.server.core.util.BsonUtil;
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
        // 1. Инициализируем новый кэш (пустой)
        DatabaseCache newData = this.initialize(store);

        // 2. Получаем старый провайдер и его данные
        OtherData oldData = other.initialize(store);
        IChunkLoader oldLoader = other.getLoader(oldData, store);

        try {
            // 3. Загружаем все чанки из старого провайдера
            LongSet indexes = oldLoader.getIndexes();
            HytaleLogger logger = HytaleLogger.getLogger();
            logger.atInfo().log("Migrating %d chunks to PostgreSQL", indexes.size());

            for (long index : indexes.toLongArray()) {
                int x = ChunkUtil.xOfChunkIndex(index);
                int z = ChunkUtil.zOfChunkIndex(index);

                // Загружаем как ByteBuffer
                Holder<ChunkStore> holder = oldLoader.loadHolder(x, z).join();
                if (holder == null) continue;

                // Сериализуем в ByteBuffer
                BsonDocument doc = ChunkStore.REGISTRY.serialize(holder);
                byte[] data = BsonUtil.writeToBytes(doc);

                newData.put(x, z, data);
                newData.markAsLoaded(x, z);

                // Определяем владельца чанка (если это остров)
                if (manager != null) {
                    UUID playerUuid = manager.get().getPlayerForChunk(x, z);
                    // TODO: пофиксить бы как-то, в идеале сравнение делать по бд сразу, т.к. getPlayerForChunk работает исключительно для игроков в сети
                    if (playerUuid != null) {
                        // Сохраняем в БД через IslandManager
                        IslandSlot slot = manager.get().getPlayerSlot(playerUuid);
                        if (slot != null) {
                            int relX = x - slot.getChunkX();
                            int relZ = z - slot.getChunkZ();

                            // Создаём временный ChunkCachePart
                            ChunkCachePart part = new ChunkCachePart();
                            part.chunkX = relX;
                            part.chunkZ = relZ;
                            part.data = data;

                            // Сохраняем в БД
                            List<ChunkCachePart> parts = new ArrayList<>();
                            parts.add(part);
                            manager.get().saveChunksToDb(playerUuid, parts);
                        }
                    }
                }
            }

            logger.atInfo().log("Finished migrating %d chunks to PostgreSQL", indexes.size());

        } finally {
            other.close(oldData, store);
        }

        return newData;
    }

    @Override
    public DatabaseCache initialize(Store<ChunkStore> store) {
        return new DatabaseCache();
    }

    @Override
    public void close(DatabaseCache cache, Store<ChunkStore> store){
    }

    @Override
    public IChunkLoader getLoader(DatabaseCache cache, Store<ChunkStore> store) {
        return new DatabaseChunkLoader(store, cache);
    }

    @Override
    public IChunkSaver getSaver(DatabaseCache cache, Store<ChunkStore> store) {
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

        public LongSet getIndexes() {
            LongOpenHashSet set = new LongOpenHashSet();
            set.addAll(cache.keySet());
            return set;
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
                    HytaleLogger.getLogger().atWarning().log("Loading 1 (%d, %d) ", x, z); // поломанный чанк берется из кэша
                    return ByteBuffer.wrap(cached);
                }

                HytaleLogger.getLogger().atWarning().log("Loading 2 (%d, %d) ", x, z);

                // 3. Ленивая загрузка из БД
                if (!cache.isLoaded(x, z)) {
                    UUID playerUuid = manager.get().getPlayerForChunk(x, z);
                    if (playerUuid != null) {
                        var parts = manager.get().getPlayerChunks(playerUuid);
                        for (ChunkCachePart part : parts) {
                            int absX = manager.get().getPlayerSlot(playerUuid).getChunkX() + part.chunkX;
                            int absZ = manager.get().getPlayerSlot(playerUuid).getChunkZ() + part.chunkZ;

                            if (cache.isLoaded(absX, absZ)) continue;

                            HytaleLogger.getLogger().atWarning().log("Loading chunk (%d, %d) ", absX, absZ);
                            cache.put(absX, absZ, part.data);
                            cache.markAsLoaded(absX, absZ);
                        }
                    }
                }

                byte[] data = cache.get(x, z);
                return data != null ? ByteBuffer.wrap(data) : null;
            });
        }

        @Override
        public LongSet getIndexes() {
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

        @Override
        public LongSet getIndexes() {
            return cache.getIndexes();
        }

        @Override
        public void close() {}
    }
}
