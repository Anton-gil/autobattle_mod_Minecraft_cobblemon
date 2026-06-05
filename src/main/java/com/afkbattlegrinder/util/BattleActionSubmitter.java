package com.afkbattlegrinder.util;

import com.afkbattlegrinder.AfkBattleGrinder;
import com.afkbattlegrinder.AfkBattleGrinderClient;
import com.cobblemon.mod.common.client.CobblemonClient;
import com.cobblemon.mod.common.client.battle.ClientBattle;
import com.cobblemon.mod.common.client.battle.SingleActionRequest;
import com.cobblemon.mod.common.client.gui.battle.BattleGUI;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleGeneralActionSelection;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleMoveSelection;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleSwitchPokemonSelection;
import net.minecraft.client.MinecraftClient;

/**
 * Submits battle actions WITHOUT touching mc.currentScreen.
 *
 * When the player presses ESC (or opens inventory, chat, etc.) during a
 * Cobblemon battle, the BattleGUI is closed but the battle continues on the
 * server (battle.minimised = true). Our screen-based mixins stop firing.
 *
 * This class detects that situation and submits actions by:
 * 1. Creating a hidden (never-displayed) BattleGUI as a throwaway API object
 * 2. Constructing the correct action subscreen on it — this triggers our mixins
 * 3. Setting it as the dummy GUI's currentActionSelection so the mixin guard passes
 * 4. The mixin's thread wakes up and calls onClick() → selectAction() → packet sent
 *
 * The player's screen is never changed. Zero flicker, zero conflict with ESC.
 */
public final class BattleActionSubmitter {

    private BattleActionSubmitter() {}

    /** True if we triggered submission for the current choice round. */
    private static boolean submissionScheduled = false;

    /** mustChoose state from last tick — detects new rounds. */
    private static boolean wasChoosing = false;

    /**
     * Call every client tick when grinder is active.
     * Handles headless submission when battle is minimized.
     */
    public static void tick(MinecraftClient mc) {
        if (!AfkBattleGrinderClient.stateMachine.isActive()) return;

        ClientBattle battle = CobblemonClient.INSTANCE.getBattle();
        if (battle == null) {
            submissionScheduled = false;
            wasChoosing = false;
            return;
        }

        boolean mustChoose = battle.getMustChoose();

        // New choice round began → allow fresh submission
        if (mustChoose && !wasChoosing) {
            submissionScheduled = false;
        }
        wasChoosing = mustChoose;

        if (!mustChoose) {
            submissionScheduled = false;
            return;
        }

        // BattleGUI is open — our screen mixins will handle it normally
        if (mc.currentScreen instanceof BattleGUI) {
            return;
        }

        // Battle needs input but screen is closed (player pressed ESC etc.)
        if (!submissionScheduled) {
            submissionScheduled = true;
            submitHeadless(battle);
        }
    }

    private static void submitHeadless(ClientBattle battle) {
        try {
            SingleActionRequest request = battle.getFirstUnansweredRequest();
            if (request == null || request.getResponse() != null) return;

            // Create a hidden BattleGUI — NEVER set as mc.currentScreen
            BattleGUI dummyGui = new BattleGUI();

            if (request.getForceSwitch()) {
                // Forced switch — trigger our BattleSwitchPokemonSelectionMixin
                BattleSwitchPokemonSelection switchSelection =
                        new BattleSwitchPokemonSelection(dummyGui, request);
                // Set as currentActionSelection so the mixin guard check passes
                dummyGui.changeActionSelection(switchSelection);
                AfkBattleGrinder.LOGGER.debug("[Autobattle] Headless: switch selection triggered.");

            } else if (request.getMoveSet() != null) {
                // Move turn — trigger our BattleMoveSelectionMixin directly
                BattleMoveSelection moveSelection =
                        new BattleMoveSelection(dummyGui, request);
                dummyGui.changeActionSelection(moveSelection);
                AfkBattleGrinder.LOGGER.debug("[Autobattle] Headless: move selection triggered.");

            } else {
                // Unknown/general — trigger BattleGeneralActionSelectionMixin
                // which will chain into BattleMoveSelectionMixin
                BattleGeneralActionSelection generalSelection =
                        new BattleGeneralActionSelection(dummyGui, request);
                dummyGui.changeActionSelection(generalSelection);
                AfkBattleGrinder.LOGGER.debug("[Autobattle] Headless: general action selection triggered.");
            }

        } catch (Exception e) {
            AfkBattleGrinder.LOGGER.error("[Autobattle] Headless submission error.", e);
            submissionScheduled = false; // allow retry
        }
    }

    /** Reset state — call on toggle-off or battle end. */
    public static void reset() {
        submissionScheduled = false;
        wasChoosing = false;
    }
}
