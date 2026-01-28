package com.heavenage.profile.providers;

import com.heavenage.profile.utils.ConfigCodecBuilder;
import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.math.vector.Transform;
import com.hypixel.hytale.protocol.Color;
import com.hypixel.hytale.server.core.asset.type.environment.config.Environment;
import com.hypixel.hytale.server.core.asset.util.ColorParseUtil;
import com.hypixel.hytale.server.core.codec.ProtocolCodecs;
import com.hypixel.hytale.server.core.universe.world.worldgen.*;
import com.hypixel.hytale.server.core.universe.world.worldgen.provider.IWorldGenProvider;
import com.hypixel.hytale.server.core.universe.world.worldgen.provider.VoidWorldGenProvider;
import org.jspecify.annotations.Nullable;

import javax.annotation.Nonnull;
import java.util.concurrent.CompletableFuture;
import java.util.function.LongPredicate;

public class UserIslandWorldGenProvider implements IWorldGenProvider {
    public static final String ID = "UserIsland";
    public static final BuilderCodec<UserIslandWorldGenProvider> CODEC;
    private Color tint;
    private String environment;

    public UserIslandWorldGenProvider() {}

    public UserIslandWorldGenProvider(Color tint, String environment) {
        this.tint = tint;
        this.environment = environment;
    }

    @Override
    @Nonnull
    public IWorldGen getGenerator() throws WorldGenLoadException {
        int tintId = this.tint == null ? 0 : ColorParseUtil.colorToARGBInt(this.tint);
        String envKey = this.environment != null ? this.environment : "Default";
        int envIndex = Environment.getAssetMap().getIndex(envKey);
        if (envIndex == Integer.MIN_VALUE) {
            HytaleLogger.getLogger().atWarning().log("Unknown env: " + envKey);
            throw new WorldGenLoadException("Unknown environment: " + envKey);
        }
        return new UserIslandWorldGen(tintId, envIndex);
    }

    @Override
    public String toString() {
        return "UserIslandWorldGenProvider{environment='" + environment + "'}";
    }

    static {
        CODEC = new ConfigCodecBuilder<>(UserIslandWorldGenProvider.class, UserIslandWorldGenProvider::new)
                .field("Tint", ProtocolCodecs.COLOR,
                        (config, color) -> config.tint = color,
                        config -> config.tint)
                .field("Environment", Codec.STRING,
                        (config, env) -> config.environment = env,
                        config -> config.environment)
                .build();
    }



    // Вложенный класс генератора
    public static class UserIslandWorldGen implements IWorldGen {
        private final int tintId;
        private final int environmentId;

        public UserIslandWorldGen(){
            this.tintId = 0;
            this.environmentId = 0;
        }

        public UserIslandWorldGen(@Nullable Color tint, @Nullable String environment) throws WorldGenLoadException {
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

        public UserIslandWorldGen(int tintId, int environmentId) {
            this.tintId = tintId;
            this.environmentId = environmentId;
        }

        @Override
        public @Nullable WorldGenTimingsCollector getTimings() {
            return null;
        }

        @Override
        public Transform[] getSpawnPoints(int seed) {
            return new Transform[]{new Transform((double)0.0F, (double)1.0F, (double)0.0F)};
        }

        @Override
        @Nonnull
        public CompletableFuture<GeneratedChunk> generate(
                int seed, long index, int cx, int cz, LongPredicate stillNeeded
        ) {
            GeneratedBlockChunk blockChunk = new GeneratedBlockChunk(index, cx, cz);

            // Устанавливаем тинт и окружение для всех колонок (32x32)
            for (int x = 0; x < 32; x++) {
                for (int z = 0; z < 32; z++) {
                    if (environmentId != 0) {
                        blockChunk.setEnvironmentColumn(x, z, environmentId);
                    }
                    blockChunk.setTint(x, z, tintId);
                }
            }

            // Возвращаем пустой чанк
            return CompletableFuture.completedFuture(
                    new GeneratedChunk(
                            blockChunk,
                            new GeneratedBlockStateChunk(),
                            new GeneratedEntityChunk(),
                            GeneratedChunk.makeSections()
                    )
            );
        }
    }
}
