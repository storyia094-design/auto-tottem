package com.autototem.config;

import com.autototem.AutoTotemMod;
import com.autototem.module.Module;
import com.autototem.module.ModuleManager;
import com.autototem.setting.Setting;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Persists module states and settings to config/autototem.json. */
public final class ConfigManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private ConfigManager() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("autototem.json");
    }

    public static void load() {
        Path path = file();
        if (!Files.exists(path)) {
            save();
            return;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonObject root = GSON.fromJson(reader, JsonObject.class);
            if (root == null || !root.has("modules") || !root.get("modules").isJsonObject()) return;
            JsonObject modules = root.getAsJsonObject("modules");

            for (Module module : ModuleManager.all()) {
                JsonElement element = modules.get(module.id);
                if (element == null || !element.isJsonObject()) continue;
                JsonObject data = element.getAsJsonObject();

                try {
                    if (data.has("enabled")) module.loadEnabled(data.get("enabled").getAsBoolean());
                } catch (RuntimeException ignored) {
                    // malformed value: keep default
                }

                if (!data.has("settings") || !data.get("settings").isJsonObject()) continue;
                JsonObject settings = data.getAsJsonObject("settings");
                for (Setting<?> setting : module.settings()) {
                    if (!settings.has(setting.name)) continue;
                    try {
                        setting.fromJson(settings.get(setting.name));
                    } catch (RuntimeException ignored) {
                        // malformed value: keep default
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            AutoTotemMod.LOGGER.warn("Could not read {}; using defaults", path, e);
        }
    }

    public static void save() {
        JsonObject root = new JsonObject();
        root.addProperty("version", 1);
        JsonObject modules = new JsonObject();

        for (Module module : ModuleManager.all()) {
            JsonObject data = new JsonObject();
            if (module.isTogglable()) data.addProperty("enabled", module.isEnabled());
            JsonObject settings = new JsonObject();
            for (Setting<?> setting : module.settings()) {
                settings.add(setting.name, setting.toJson());
            }
            data.add("settings", settings);
            modules.add(module.id, data);
        }
        root.add("modules", modules);

        Path path = file();
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException e) {
            AutoTotemMod.LOGGER.warn("Could not write {}", path, e);
        }
    }
}
