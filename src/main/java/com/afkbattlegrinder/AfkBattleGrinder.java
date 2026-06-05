package com.afkbattlegrinder;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common mod initializer. Minimal — this is a client-side only mod.
 * The common entrypoint exists just to satisfy Fabric's mod loading.
 */
public class AfkBattleGrinder implements ModInitializer {

    public static final String MOD_ID = "afk_battle_grinder";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("[Autobattle Mod] Common initializer loaded.");
    }
}
