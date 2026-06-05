package com.afkbattlegrinder.mixin;

import com.afkbattlegrinder.AfkBattleGrinderClient;
import com.afkbattlegrinder.util.DelayHelper;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleTargetSelection;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleTargetSelection.TargetTile;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Mixin into BattleTargetSelection (target picker for doubles/triples).
 *
 * Pattern from cobblemon_autobattle's BattleTargetSelectionMixin:
 * Auto-select the first selectable target.
 *
 * From decompiled source:
 * - targetTiles = list of TargetTile
 * - TargetTile.getSelectable() = whether it can be targeted
 * - TargetTile.onClick() sends the action
 */
@Mixin(BattleTargetSelection.class)
public abstract class BattleTargetSelectionMixin {

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void afkGrinder_injectInit(CallbackInfo ci) {
        if (!AfkBattleGrinderClient.stateMachine.isActive()) {
            return;
        }

        BattleTargetSelection self = (BattleTargetSelection) (Object) this;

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

                List<TargetTile> tiles = self.getTargetTiles().stream()
                        .filter(TargetTile::getSelectable)
                        .toList();

                if (!tiles.isEmpty()) {
                    // Pick first selectable target
                    tiles.get(0).onClick();
                } else {
                    // No valid targets — go back
                    self.playDownSound(MinecraftClient.getInstance().getSoundManager());
                    self.getBattleGUI().changeActionSelection(null);
                }
            });
        }).start();
    }
}
