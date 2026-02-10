package com.heavenage.profile.providers;

import com.heavenage.profile.managers.IslandManager;
import com.heavenage.profile.models.ChunkCachePart;
import com.heavenage.profile.registries.LazyIslandManagerRegistry;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.math.vector.Transform;
import com.hypixel.hytale.protocol.Color;
import com.hypixel.hytale.server.core.asset.type.environment.config.Environment;
import com.hypixel.hytale.server.core.asset.util.ColorParseUtil;
import com.hypixel.hytale.server.core.universe.world.worldgen.*;
import org.jspecify.annotations.Nullable;

import javax.annotation.Nonnull;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.LongPredicate;
import java.util.logging.Level;

// Вложенный класс генератора
public class IslandWorldGen implements IWorldGen {
    private final int tintId;
    private final int environmentId;

    public IslandWorldGen(){
        this.tintId = 0;
        this.environmentId = 0;
    }

    public IslandWorldGen(@Nullable Color tint, @Nullable String environment) throws WorldGenLoadException {
        int tintId = tint == null ? 0 : ColorParseUtil.colorToARGBInt(tint);
        this.tintId = tintId;
        String key = environment != null ? environment : "Default";
        int index = Environment.getAssetMap().getIndex(key);
        if (index == Integer.MIN_VALUE) {
            HytaleLogger.getLogger().atWarning().log("Unknown key: " + key);
            throw new WorldGenLoadException("Unknown key! " + key);
        } else {
            this.environmentId = index;
        }
    }

    public IslandWorldGen(int tintId, int environmentId) {
        this.tintId = tintId;
        this.environmentId = environmentId;
    }

    @Override
    public @Nullable WorldGenTimingsCollector getTimings() {
        return null;
    }

    @Override
    public Transform[] getSpawnPoints(int seed) {
        // TODO: set here user spawnpoint
        return new Transform[]{new Transform((double)0.0F, (double)1.0F, (double)0.0F)};
    }

    @Override
    @Nonnull
    public CompletableFuture<GeneratedChunk> generate(
            int seed, long index, int cx, int cz, LongPredicate stillNeeded
    ) {
        var manager = LazyIslandManagerRegistry.getInstance();

        if (manager == null) {
            return createEmptyChunk(cx, cz);
        }

        UUID playerUuid = manager.get().getPlayerForChunk(cx, cz);

        if (playerUuid == null) {
            HytaleLogger.getLogger().atWarning().log(String.format("Player is null, building empty chunk on (%d, %d)...", cx, cz));
            return createEmptyChunk(cx, cz);
        }

        if (!manager.get().isUserHaveAllocatedIsland(playerUuid)){
            HytaleLogger.getLogger().atWarning().log(String.format("Allocated island doesn't exists, building empty chunk on (%d, %d)...", cx, cz));
            manager.get().allocateSlot(playerUuid);
        }

        // Игрок найден — проверяем кэш
        if (manager.get().isCacheForPlayerExists(playerUuid)) {
            ChunkCachePart cached = manager.get().getCachedChunk(playerUuid, cx, cz);
            if (cached != null) {
                HytaleLogger.getLogger().atWarning().log(String.format("Built cached chunk (%d, %d)", cx, cz));
                var k = 0;
                for (int x = 0; x < 32; x++){
                    for (int z = 0; z < 32; z++){
                        for (int y = 0; y < 320; y++){
                            if (cached.generatedChunk.getBlockChunk().getBlock(x, y, z) != 0)
                                k += 1;
                        }
                    }
                }
                if (k != 0)
                    HytaleLogger.getLogger().atWarning().log(String.format("Total built blocks: %d", k));

                return CompletableFuture.completedFuture(cached.generatedChunk);
            }
        }

        return createEmptyChunk(cx, cz);
    }

    private CompletableFuture<GeneratedChunk> createEmptyChunk(int chunkX, int chunkZ) {
        long index = ChunkUtil.indexChunk(chunkX, chunkZ);
        return CompletableFuture.completedFuture(new GeneratedChunk(
                new GeneratedBlockChunk(index, chunkX, chunkZ),
                new GeneratedBlockStateChunk(),
                new GeneratedEntityChunk(),
                GeneratedChunk.makeSections()
        ));
    }
}
