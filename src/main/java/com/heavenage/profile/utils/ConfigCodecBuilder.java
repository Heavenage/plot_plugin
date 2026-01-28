package com.heavenage.profile.utils;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.protocol.Color;
import com.hypixel.hytale.server.core.codec.ProtocolCodecs;

import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

public class ConfigCodecBuilder<T> {

    private final BuilderCodec.Builder<T> builder;

    public ConfigCodecBuilder(Class<T> type, Supplier<T> constructor) {
        this.builder = BuilderCodec.builder(type, constructor);
    }

    public <V> ConfigCodecBuilder<T> field(
            String key,
            Codec<V> codec,
            BiConsumer<T, V> setter,
            Function<T, V> getter
    ) {
        builder
                .append(new KeyedCodec<>(key, codec),
                        (obj, value, extra) -> setter.accept(obj, value),
                        (obj, extra) -> getter.apply(obj)
                )
                .add();

        return this;
    }

    public <V> ConfigCodecBuilder<T> requiredField(
            String key,
            Codec<V> codec,
            BiConsumer<T, V> setter,
            Function<T, V> getter
    ) {
        builder
                .append(new KeyedCodec<>(key, codec, true),
                        (obj, value, extra) -> setter.accept(obj, value),
                        (obj, extra) -> getter.apply(obj)
                )
                .add();

        return this;
    }

    /// .intField("MaxCount", (c,v)->c.MaxCount=v, c->c.MaxCount)
    public ConfigCodecBuilder<T> intField(
            String key,
            BiConsumer<T, Integer> setter,
            Function<T, Integer> getter
    ) {
        return field(key, Codec.INTEGER, setter, getter);
    }

    /// .boolField("AllowPvp", (c,v)->c.allowPvp=v, c->c.allowPvp);
    public ConfigCodecBuilder<T> boolField(
            String key,
            BiConsumer<T, Boolean> setter,
            Function<T, Boolean> getter
    ) {
        return field(key, Codec.BOOLEAN, setter, getter);
    }

    public ConfigCodecBuilder<T> colorField(
            String key,
            BiConsumer<T, Color> setter,
            Function<T, Color> getter
    ){
        return field(key, ProtocolCodecs.COLOR, setter, getter);
    }

    public BuilderCodec<T> build() {
        return builder.build();
    }
}


