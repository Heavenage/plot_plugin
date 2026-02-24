package com.heavenage.plots.managers;

import com.google.gson.reflect.TypeToken;
import com.heavenage.plots.models.IslandTemplate;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.asset.AssetModule;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static com.heavenage.database.databases.utils.GsonUtils.GSON;

public class IslandTemplateManager {
    private static List<IslandTemplate> templates = new ArrayList<>();

    public static void loadTemplates() {
        Path templatePath = AssetModule.get().getAssetPacks().stream()
            .filter(pack -> pack.getName().equals("com.heavenage:Plots"))
            .findFirst()
            .map(pack -> pack.getRoot().resolve("Server/Prefabs/island_templates.json"))
            .orElse(null);

        if (templatePath != null && Files.exists(templatePath)) {
            try {
                String json = Files.readString(templatePath);
                // Используй Gson или другой JSON-парсер
                templates = GSON.fromJson(json, new TypeToken<List<IslandTemplate>>(){}.getType());
            } catch (IOException e) {
                HytaleLogger.getLogger().atSevere().withCause(e).log("Failed to load island templates");
            }
        }
    }

    public static List<IslandTemplate> getTemplates() {
        return templates;
    }
}