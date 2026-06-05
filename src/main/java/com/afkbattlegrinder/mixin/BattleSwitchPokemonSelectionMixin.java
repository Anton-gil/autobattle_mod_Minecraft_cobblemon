package com.afkbattlegrinder.mixin;

import com.afkbattlegrinder.AfkBattleGrinderClient;
import com.afkbattlegrinder.util.DelayHelper;
import com.cobblemon.mod.common.battles.SwitchActionResponse;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleSwitchPokemonSelection;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleSwitchPokemonSelection.SwitchTile;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Mixin into BattleSwitchPokemonSelection (forced switch after fainting).
 *
 * Pattern from cobblemon_autobattle's BattleSwitchPokemonSelectionMixin:
 * When a forced switch is needed, auto-pick the first available pokemon.
 *
 * From decompiled source:
 * - tiles = list of SwitchTile objects
 * - SwitchTile.isFainted() / .isCurrentlyInBattle()
 * - For forced switch (fainted): pick any non-fainted, non-in-battle tile
 * - For reviving: pick any fainted tile
 * - Response: SwitchActionResponse(tile.getPokemon().getUuid())
 */
@Mixin(BattleSwitchPokemonSelection.class)
public abstract class BattleSwitchPokemonSelectionMixin {

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void afkGrinder_injectInit(CallbackInfo ci) {
        if (!AfkBattleGrinderClient.stateMachine.isActive()) {
            return;
        }

        BattleSwitchPokemonSelection self = (BattleSwitchPokemonSelection) (Object) this;

        if (self.getRequest().getResponse() != null) {
            return;
        }

        long delay = DelayHelper.moveSelectionDelayMs();
        new Thread(() -> {
            try {
                Thread.sleep(delay);
            } catch (InterruptedException ignored) {}

            MinecraftClient.getInstance().execute(() -> {
                if (self.getBattleGUI().getCurrentActionSelection() != self
                        || self.getRequest().getResponse() != null) {
                    return;
                }

                // Filter tiles based on whether we're reviving or switching
                List<SwitchTile> tiles = self.getTiles().stream()
                        .filter(t -> self.isReviving()
                                ? t.isFainted()
                                : !t.isFainted() && !t.isCurrentlyInBattle())
                        .toList();

                self.playDownSound(MinecraftClient.getInstance().getSoundManager());

                if (!tiles.isEmpty()) {
                    // Pick first available (not random — prefer order for grinding reliability)
                    SwitchTile tile = tiles.get(0);
                    self.getBattleGUI().selectAction(
                            self.getRequest(),
                            new SwitchActionResponse(tile.getPokemon().getUuid())
                    );
                } else {
                    // No valid switch target — cancel
                    self.getBattleGUI().changeActionSelection(null);
                }
            });
        }).start();
    }
}
