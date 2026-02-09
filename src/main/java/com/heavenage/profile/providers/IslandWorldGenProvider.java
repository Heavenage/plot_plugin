package com.heavenage.profile.providers;

import com.heavenage.profile.utils.ConfigCodecBuilder;
import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.math.vector.Transform;
import com.hypixel.hytale.protocol.Color;
import com.hypixel.hytale.server.core.asset.type.environment.config.Environment;
import com.hypixel.hytale.server.core.asset.util.ColorParseUtil;
import com.hypixel.hytale.server.core.codec.ProtocolCodecs;
import com.hypixel.hytale.server.core.universe.world.worldgen.*;
import com.hypixel.hytale.server.core.universe.world.worldgen.provider.IWorldGenProvider;
import org.jspecify.annotations.Nullable;

import javax.annotation.Nonnull;
import java.util.concurrent.CompletableFuture;
import java.util.function.LongPredicate;

public class IslandWorldGenProvider implements IWorldGenProvider {
    public static final String ID = "Island_World";
    public static final BuilderCodec<IslandWorldGenProvider> CODEC;
    private Color tint;
    private String environment;

    public IslandWorldGenProvider() {}

    public IslandWorldGenProvider(Color tint, String environment) {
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
        return new IslandWorldGen(127, envIndex);
    }

    @Override
    public String toString() {
        return "IslandWorldGenProvider{environment='" + environment + "'}";
    }

    static {
        CODEC = new ConfigCodecBuilder<>(IslandWorldGenProvider.class, IslandWorldGenProvider::new)
                .field("Tint", ProtocolCodecs.COLOR,
                        (config, color) -> config.tint = color,
                        config -> config.tint)
                .field("Environment", Codec.STRING,
                        (config, env) -> config.environment = env,
                        config -> config.environment)
                .build();
    }
}
