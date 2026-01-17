package my.plugin.config;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import my.plugin.utils.ConfigCodecBuilder;

public class HomeConfig {

    public static final BuilderCodec<HomeConfig> CODEC =
            new ConfigCodecBuilder<>(HomeConfig.class, HomeConfig::new)
                    .requiredField(
                            "WelcomeMessage",
                            Codec.STRING,
                            (c, v) -> c.WelcomeMessage = v,
                            c -> c.WelcomeMessage
                    )
                    .build();

    String WelcomeMessage;
    public String WelcomeMessage() { return WelcomeMessage; }
}
