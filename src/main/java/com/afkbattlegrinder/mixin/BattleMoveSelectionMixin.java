package com.afkbattlegrinder.mixin;

import com.afkbattlegrinder.AfkBattleGrinderClient;
import com.afkbattlegrinder.config.ModConfig;
import com.afkbattlegrinder.util.DelayHelper;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleMoveSelection;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleMoveSelection.MoveTile;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleTargetSelection;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Mixin into BattleMoveSelection (the move picker screen).
 *
 * Pattern from cobblemon_autobattle's BattleMoveSelectionMixin:
 * When the move selection is constructed, we auto-pick a move from
 * the configured allowed slots and call tile.onClick().
 *
 * Key differences from Auto Battle mod:
 * 1. We filter by allowedMoveSlots from config (not purely random)
 * 2. We use our own isActive() flag
 * 3. Falls back to any selectable move if allowed slots are all disabled/empty
 *
 * From Cobblemon source (BattleMoveSelection.kt):
 * - moveTiles is a list of MoveTile objects
 * - MoveTile.selectable = !move.disabled
 * - MoveTile.onClick() calls battleGUI.selectAction(request, response)
 * - For singles (pokemonPerSide == 1), onClick() is sufficient
 * - For doubles/triples, we need to go through BattleTargetSelection
 */
@Mixin(BattleMoveSelection.class)
public abstract class BattleMoveSelectionMixin {

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void afkGrinder_injectInit(CallbackInfo ci) {
        if (!AfkBattleGrinderClient.stateMachine.isActive()) {
            return;
        }

        BattleMoveSelection self = (BattleMoveSelection) (Object) this;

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

                List<MoveTile> allTiles = self.getMoveTiles();
                List<Integer> allowedSlots = ModConfig.get().allowedMoveSlots;

                // Build list of candidate tiles:
                // 1. First try: selectable tiles whose index is in allowedMoveSlots
                // 2. Fallback: any selectable tile (in case allowed slots are all disabled)
                List<MoveTile> candidates = new ArrayList<>();

                if (allowedSlots != null && !allowedSlots.isEmpty()) {
                    for (int slotIndex : allowedSlots) {
                        if (slotIndex >= 0 && slotIndex < allTiles.size()) {
                            MoveTile tile = allTiles.get(slotIndex);
                            if (tile.getSelectable()) {
                                candidates.add(tile);
                            }
                        }
                    }
                }

                // Fallback: if no allowed slots matched, use any selectable tile
                if (candidates.isEmpty()) {
                    for (MoveTile tile : allTiles) {
                        if (tile.getSelectable()) {
                            candidates.add(tile);
                        }
                    }
                }

                if (!candidates.isEmpty()) {
                    // Pick randomly from candidates
                    MoveTile chosen = candidates.get(
                            ThreadLocalRandom.current().nextInt(candidates.size())
                    );

                    // For singles: onClick() is enough (handles response + action)
                    // For doubles/triples: need target selection first
                    if (self.getRequest().getActivePokemon().getFormat()
                            .getBattleType().getPokemonPerSide() == 1) {
                        chosen.onClick();
                    } else {
                        // Multi-battle: open target selection screen
                        self.playDownSound(MinecraftClient.getInstance().getSoundManager());
                        self.getBattleGUI().changeActionSelection(
                                new BattleTargetSelection(
                                        self.getBattleGUI(),
                                        self.getRequest(),
                                        chosen.getMove(),
                                        null,
                                        null
                                )
                        );
                    }
                } else {
                    // No selectable moves at all — struggle/pass
                    self.playDownSound(MinecraftClient.getInstance().getSoundManager());
                    self.getBattleGUI().changeActionSelection(null);
                }
            });
        }).start();
    }
}
