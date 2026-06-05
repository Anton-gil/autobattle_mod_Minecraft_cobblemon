package com.afkbattlegrinder.util;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Utility for generating human-like randomized delays.
 * All delays are in game ticks (1 tick = 50ms at 20 TPS).
 */
public final class DelayHelper {

    private DelayHelper() {} // No instantiation

    /**
     * Returns a random delay in ticks between minMs and maxMs (converted from ms).
     * At 20 TPS, 1 tick = 50ms.
     *
     * @param minMs minimum delay in milliseconds
     * @param maxMs maximum delay in milliseconds
     * @return delay in game ticks
     */
    public static int randomDelayTicks(int minMs, int maxMs) {
        int ms = ThreadLocalRandom.current().nextInt(minMs, maxMs + 1);
        return Math.max(1, ms / 50); // Convert ms to ticks, minimum 1 tick
    }

    /**
     * Returns a random delay in ticks for major state transitions.
     * Range: 400–800ms → 8–16 ticks
     */
    public static int majorTransitionDelay() {
        return randomDelayTicks(400, 800);
    }

    /**
     * Returns a random delay in ticks for minor actions (clicking buttons, etc.).
     * Range: 200–500ms → 4–10 ticks
     */
    public static int minorActionDelay() {
        return randomDelayTicks(200, 500);
    }

    /**
     * Returns a random delay in ticks for interaction (right-clicking entities).
     * Range: 300–650ms → 6–13 ticks
     */
    public static int interactionDelay() {
        return randomDelayTicks(300, 650);
    }

    /**
     * Returns a random delay in ticks for post-battle processing.
     * Range: 500–1200ms → 10–24 ticks
     */
    public static int postBattleDelay() {
        return randomDelayTicks(500, 1200);
    }

    /**
     * Returns a random delay in milliseconds for mixin move selection.
     * Used by ModClient.runLater()-style delayed execution.
     * Range: 250–600ms
     */
    public static long moveSelectionDelayMs() {
        return ThreadLocalRandom.current().nextLong(250, 601);
    }
}
