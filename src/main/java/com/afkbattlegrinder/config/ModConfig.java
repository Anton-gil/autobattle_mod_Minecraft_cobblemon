package com.afkbattlegrinder.config;

import com.afkbattlegrinder.AfkBattleGrinder;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Simple JSON-based configuration.
 * Saved to config/afk_battle_grinder.json
 *
 * All fields are public and directly editable.
 * Changes take effect on next mod toggle or restart.
 */
public class ModConfig {

    private static ModConfig INSTANCE = new ModConfig();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // ── Configurable Fields ──────────────────────────────────────────────

    /** Display name of the Battle Clone NPC to target. Case-insensitive match. */
    public String targetName = "no2";

    /**
     * List of move slot indices the mod is allowed to use (0-indexed).
     * e.g. [0, 1] = first two moves only.
     * If empty, any selectable move is fair game.
     */
    public List<Integer> allowedMoveSlots = List.of(0, 1);

    /**
     * How many battles to complete before attempting a heal.
     * Both this counter AND heal_cooldown_ms must be satisfied before healing.
     */
    public int battlesBeforeHeal = 2;

    /**
     * Minimum milliseconds between two heal attempts.
     * The mod does NOT wait for this — it keeps battling and only heals
     * once this time has elapsed since the last heal.
     */
    public long healCooldownMs = 60000;

    // ── Internal ─────────────────────────────────────────────────────────

    public static ModConfig get() {
        return INSTANCE;
    }

    /** Load config from disk, or create default if missing. */
    public static void load() {
        Path configPath = getConfigPath();
        if (Files.exists(configPath)) {
            try {
                String json = Files.readString(configPath);
                INSTANCE = GSON.fromJson(json, ModConfig.class);
                AfkBattleGrinder.LOGGER.info("[Autobattle Mod] Config loaded from {}", configPath);
            } catch (Exception e) {
                AfkBattleGrinder.LOGGER.error("[Autobattle Mod] Failed to load config, using defaults.", e);
                INSTANCE = new ModConfig();
                save(); // Overwrite corrupted file
            }
        } else {
            AfkBattleGrinder.LOGGER.info("[Autobattle Mod] No config found, creating default at {}", configPath);
            INSTANCE = new ModConfig();
            save();
        }
    }

    /** Save current config to disk. */
    public static void save() {
        Path configPath = getConfigPath();
        try {
            Files.createDirectories(configPath.getParent());
            Files.writeString(configPath, GSON.toJson(INSTANCE));
        } catch (IOException e) {
            AfkBattleGrinder.LOGGER.error("[Autobattle Mod] Failed to save config.", e);
        }
    }

    private static Path getConfigPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("afk_battle_grinder.json");
    }
}
