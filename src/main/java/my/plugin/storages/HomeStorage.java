package my.plugin.storages;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class HomeStorage {
    private static final Path HOME_FILE = Path.of("mods/my.plugin_HomePlugin/homes.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<UUID, HomeData> homes = new ConcurrentHashMap<>();

    public static void load() {
        try {
            Files.createDirectories(HOME_FILE.getParent());
            if (Files.exists(HOME_FILE)) {
                Type type = new TypeToken<Map<String, HomeData>>(){}.getType();
                Map<String, HomeData> data = GSON.fromJson(Files.readString(HOME_FILE), type);
                for (var entry : data.entrySet()) {
                    homes.put(UUID.fromString(entry.getKey()), entry.getValue());
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void save() {
        try {
            Map<String, HomeData> data = new HashMap<>();
            homes.forEach((uuid, home) -> data.put(uuid.toString(), home));
            Files.writeString(HOME_FILE, GSON.toJson(data));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void setHome(UUID player, HomeData home) {
        homes.put(player, home);
        save();
    }

    public static HomeData getHome(UUID player) {
        return homes.get(player);
    }
}
