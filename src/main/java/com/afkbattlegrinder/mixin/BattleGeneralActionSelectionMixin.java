package com.afkbattlegrinder.mixin;

import com.afkbattlegrinder.AfkBattleGrinderClient;
import com.afkbattlegrinder.util.DelayHelper;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleGeneralActionSelection;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleMoveSelection;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleSwitchPokemonSelection;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin into BattleGeneralActionSelection (the "Fight / Switch / Run" menu).
 *
 * Pattern copied from cobblemon_autobattle's BattleGeneralActionSelectionMixin:
 * When the selection screen is constructed, we auto-select "Fight" to open the
 * move selection screen. We always choose Fight (no random switching) because
 * this is a grinder — we want reliable, predictable behavior.
 *
 * Key difference from Auto Battle mod: we check our own isActive() flag
 * instead of ClientConfig.autobattle_enabled().
 */
@Mixin(BattleGeneralActionSelection.class)
public abstract class BattleGeneralActionSelectionMixin {

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void afkGrinder_injectInit(CallbackInfo ci) {
        // Only act when our grinder is active
        if (!AfkBattleGrinderClient.stateMachine.isActive()) {
            return;
        }

        BattleGeneralActionSelection self = (BattleGeneralActionSelection) (Object) this;

        // Don't act if response already set (another mod or player already chose)
        if (self.getRequest().getResponse() != null) {
            return;
        }

        // Schedule the action with a human-like delay, run on the main thread
        long delay = DelayHelper.moveSelectionDelayMs();
        new Thread(() -> {
            try {
                Thread.sleep(delay);
            } catch (InterruptedException ignored) {}

            MinecraftClient.getInstance().execute(() -> {
                // Re-validate: still the active selection and no response yet
                if (self.getBattleGUI().getCurrentActionSelection() == self
                        && self.getRequest().getResponse() == null) {

                    // Check if trapped (forced to use a move, can't switch)
                    boolean trapped = self.getRequest().getMoveSet() != null
                            && self.getRequest().getMoveSet().getTrapped();

                    // Close the current selection overlay
                    self.playDownSound(MinecraftClient.getInstance().getSoundManager());

                    // Always go to Fight (move selection) — no random switching for grinding
                    // If trapped, we must fight anyway
                    self.getBattleGUI().changeActionSelection(
                            new BattleMoveSelection(self.getBattleGUI(), self.getRequest())
                    );
                }
            });
        }).start();
    }
}
