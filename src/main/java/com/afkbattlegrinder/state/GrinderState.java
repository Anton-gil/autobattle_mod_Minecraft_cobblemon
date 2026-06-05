package com.afkbattlegrinder.state;

/**
 * All possible states for the AFK grinder state machine.
 * Each state represents a distinct phase in the battle grind loop.
 */
public enum GrinderState {
    /** Mod is paused, waiting to be toggled on. */
    IDLE,

    /** Scanning nearby entities for the target Battle Clone. */
    FIND_TARGET,

    /** Sending right-click interaction to the found clone. */
    INTERACT,

    /** Waiting for the Cobblemon battle screen (BattleGUI) to appear. */
    WAIT_FOR_BATTLE,

    /**
     * A BattleCloneChallengeScreen appeared instead of direct battle.
     * We need to click the "Battle" button.
     */
    HANDLE_CHALLENGE_SCREEN,

    /**
     * Battle is in progress. Move selection is handled by our mixins.
     * This state just waits for the battle to end.
     */
    IN_BATTLE,

    /**
     * Battle just ended. Check heal conditions and decide next step.
     */
    BATTLE_ENDED,

    /** Sending heal packet via Smartphone mod. */
    HEAL
}
