package com.afkbattlegrinder.state;

import com.afkbattlegrinder.AfkBattleGrinder;
import com.afkbattlegrinder.config.ModConfig;
import com.afkbattlegrinder.util.BattleActionSubmitter;
import com.afkbattlegrinder.util.DelayHelper;
import com.cobblemon.mod.common.client.CobblemonClient;
import com.cobblemon.mod.common.client.battle.ClientBattle;
import com.cobblemon.mod.common.client.gui.battle.BattleGUI;
import com.nbp.cobblemon_smartphone.network.packet.HealPokemonPacket;
import com.raguto.secretbasetrainer.client.screen.BattleCloneChallengeScreen;
import com.raguto.secretbasetrainer.entity.BattleCloneEntity;
import com.raguto.secretbasetrainer.entity.WalkingBattleCloneEntity;
import com.raguto.secretbasetrainer.network.StartCloneBattlePacket;
import com.raguto.secretbasetrainer.platform.NetworkHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;

public class GrinderStateMachine {

    private GrinderState state = GrinderState.IDLE;
    private boolean active = false;
    private int delayTicks = 0;
    private Entity targetEntity = null;
    private int battlesSinceHeal = 0;
    private long lastHealTimestamp = 0;
    private int totalBattles = 0;
    private int waitTicks = 0;
    private boolean wasInBattle = false;
    private int healRetries = 0;

    private static final int BATTLE_WAIT_TIMEOUT = 300;   // ~15s
    private static final int CHALLENGE_SCREEN_TIMEOUT = 160; // ~8s
    private static final int FIND_TARGET_TIMEOUT = 200;   // ~10s
    private static final double SCAN_RADIUS_SQ = 16.0 * 16.0; // 16 blocks

    // ── Public API ───────────────────────────────────────────────────────

    public boolean isActive() { return active; }

    public void toggle() {
        active = !active;
        if (active) {
            state = GrinderState.FIND_TARGET;
            delayTicks = DelayHelper.majorTransitionDelay();
            waitTicks = 0;
            targetEntity = null;
            wasInBattle = false;
            BattleActionSubmitter.reset();
            AfkBattleGrinder.LOGGER.info("[Autobattle] Enabled. Target: {}", ModConfig.get().targetName);
        } else {
            state = GrinderState.IDLE;
            delayTicks = 0;
            targetEntity = null;
            BattleActionSubmitter.reset();
            AfkBattleGrinder.LOGGER.info("[Autobattle] Disabled after {} battles.", totalBattles);
        }
    }

    public void tick(MinecraftClient mc) {
        if (!active || mc.player == null || mc.world == null) return;

        // ── HEADLESS ACTION SUBMITTER ─────────────────────────────────
        // Runs every tick regardless of state/delay.
        // When the battle is active but BattleGUI is not open (player pressed
        // ESC, opened inventory, tabbed out, etc.) and the battle needs input,
        // this submits the action silently via hidden subscreen objects.
        // Zero screen interference — the player stays wherever they are.
        BattleActionSubmitter.tick(mc);

        // Consume delay
        if (delayTicks > 0) { delayTicks--; return; }

        // Battle-end edge detection
        boolean currentlyInBattle = CobblemonClient.INSTANCE.getBattle() != null;
        if (wasInBattle && !currentlyInBattle && state == GrinderState.IN_BATTLE) {
            wasInBattle = false;
            transitionTo(GrinderState.BATTLE_ENDED, DelayHelper.postBattleDelay());
            return;
        }
        wasInBattle = currentlyInBattle;

        switch (state) {
            case IDLE -> {}
            case FIND_TARGET -> tickFindTarget(mc);
            case INTERACT -> tickInteract(mc);
            case WAIT_FOR_BATTLE -> tickWaitForBattle(mc);
            case HANDLE_CHALLENGE_SCREEN -> tickHandleChallengeScreen(mc);
            case IN_BATTLE -> tickInBattle(mc);
            case BATTLE_ENDED -> tickBattleEnded(mc);
            case HEAL -> tickHeal(mc);
        }
    }

    // ── State Handlers ────────────────────────────────────────────────────

    private void tickFindTarget(MinecraftClient mc) {
        waitTicks++;

        // Already in a battle (toggled on mid-battle)
        if (CobblemonClient.INSTANCE.getBattle() != null) {
            wasInBattle = true;
            transitionTo(GrinderState.IN_BATTLE, 0);
            return;
        }

        String targetName = ModConfig.get().targetName;
        Entity found = null;
        for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof BattleCloneEntity || entity instanceof WalkingBattleCloneEntity) {
                if (entity.getName().getString().equalsIgnoreCase(targetName)
                        && mc.player.squaredDistanceTo(entity) <= SCAN_RADIUS_SQ) {
                    found = entity;
                    break;
                }
            }
        }

        if (found != null) {
            targetEntity = found;
            waitTicks = 0;
            AfkBattleGrinder.LOGGER.debug("[Autobattle] Found target '{}'.", found.getName().getString());
            transitionTo(GrinderState.INTERACT, DelayHelper.interactionDelay());
        } else if (waitTicks >= FIND_TARGET_TIMEOUT) {
            waitTicks = 0;
            delayTicks = DelayHelper.majorTransitionDelay();
        }
    }

    private void tickInteract(MinecraftClient mc) {
        if (targetEntity == null || !targetEntity.isAlive() || mc.interactionManager == null) {
            targetEntity = null;
            transitionTo(GrinderState.FIND_TARGET, DelayHelper.majorTransitionDelay());
            return;
        }
        mc.interactionManager.interactEntity(mc.player, targetEntity, Hand.MAIN_HAND);
        AfkBattleGrinder.LOGGER.debug("[Autobattle] Interacted with clone.");
        transitionTo(GrinderState.WAIT_FOR_BATTLE, DelayHelper.minorActionDelay());
    }

    private void tickWaitForBattle(MinecraftClient mc) {
        waitTicks++;

        if (CobblemonClient.INSTANCE.getBattle() != null || mc.currentScreen instanceof BattleGUI) {
            waitTicks = 0;
            wasInBattle = true;
            transitionTo(GrinderState.IN_BATTLE, 0);
            return;
        }
        if (mc.currentScreen instanceof BattleCloneChallengeScreen) {
            waitTicks = 0;
            transitionTo(GrinderState.HANDLE_CHALLENGE_SCREEN, DelayHelper.minorActionDelay());
            return;
        }
        if (waitTicks >= BATTLE_WAIT_TIMEOUT) {
            AfkBattleGrinder.LOGGER.warn("[Autobattle] Battle wait timeout. Resetting.");
            waitTicks = 0;
            targetEntity = null;
            transitionTo(GrinderState.FIND_TARGET, DelayHelper.majorTransitionDelay());
        }
    }

    private void tickHandleChallengeScreen(MinecraftClient mc) {
        waitTicks++;
        if (mc.currentScreen instanceof BattleCloneChallengeScreen) {
            if (targetEntity != null) {
                NetworkHelper.sendToServer(new StartCloneBattlePacket(targetEntity.getId()));
                mc.setScreen(null);
            }
            waitTicks = 0;
            transitionTo(GrinderState.WAIT_FOR_BATTLE, DelayHelper.minorActionDelay());
            return;
        }
        if (CobblemonClient.INSTANCE.getBattle() != null) {
            waitTicks = 0;
            wasInBattle = true;
            transitionTo(GrinderState.IN_BATTLE, 0);
            return;
        }
        if (waitTicks >= CHALLENGE_SCREEN_TIMEOUT) {
            waitTicks = 0;
            targetEntity = null;
            mc.setScreen(null);
            transitionTo(GrinderState.FIND_TARGET, DelayHelper.majorTransitionDelay());
        }
    }

    private void tickInBattle(MinecraftClient mc) {
        // BattleActionSubmitter handles move submission (both normal and minimized).
        // This state just tracks wasInBattle for end detection.
        if (CobblemonClient.INSTANCE.getBattle() != null) wasInBattle = true;
    }

    private void tickBattleEnded(MinecraftClient mc) {
        totalBattles++;
        battlesSinceHeal++;
        healRetries = 0;
        BattleActionSubmitter.reset();

        ModConfig config = ModConfig.get();
        long now = System.currentTimeMillis();
        boolean counterReached = battlesSinceHeal >= config.battlesBeforeHeal;
        boolean cooldownElapsed = (now - lastHealTimestamp) >= config.healCooldownMs;

        AfkBattleGrinder.LOGGER.info("[Autobattle] Battle #{} done. Since heal: {}/{}.",
                totalBattles, battlesSinceHeal, config.battlesBeforeHeal);

        mc.player.sendMessage(
                Text.literal("[Autobattle] ").formatted(Formatting.GOLD)
                        .append(Text.literal("Battle #" + totalBattles + " done!").formatted(Formatting.GREEN)),
                true);

        if (counterReached && cooldownElapsed) {
            transitionTo(GrinderState.HEAL, DelayHelper.minorActionDelay());
        } else {
            if (counterReached) battlesSinceHeal = 0;
            transitionTo(GrinderState.FIND_TARGET, DelayHelper.majorTransitionDelay());
        }
    }

    private void tickHeal(MinecraftClient mc) {
        try {
            new HealPokemonPacket().sendToServer();
            lastHealTimestamp = System.currentTimeMillis();
            battlesSinceHeal = 0;
            healRetries = 0;
            AfkBattleGrinder.LOGGER.info("[Autobattle] Heal packet sent.");
            mc.player.sendMessage(
                    Text.literal("[Autobattle] ").formatted(Formatting.GOLD)
                            .append(Text.literal("Healed! Resuming...").formatted(Formatting.AQUA)),
                    true);
        } catch (Exception e) {
            healRetries++;
            AfkBattleGrinder.LOGGER.error("[Autobattle] Heal failed (attempt {}).", healRetries, e);
            if (healRetries >= 2) {
                mc.player.sendMessage(
                        Text.literal("[Autobattle] ").formatted(Formatting.GOLD)
                                .append(Text.literal("Heal failed! Continuing anyway.").formatted(Formatting.RED)),
                        false);
                battlesSinceHeal = 0;
                healRetries = 0;
            }
        }
        transitionTo(GrinderState.FIND_TARGET, DelayHelper.majorTransitionDelay());
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private void transitionTo(GrinderState newState, int delay) {
        AfkBattleGrinder.LOGGER.debug("[Autobattle] {} → {} ({}t)", state, newState, delay);
        state = newState;
        delayTicks = delay;
        waitTicks = 0;
    }

    public GrinderState getState() { return state; }
    public int getTotalBattles() { return totalBattles; }
    public int getBattlesSinceHeal() { return battlesSinceHeal; }
}
