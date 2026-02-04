package com.example.dungeon.session;

/**
 * Session state enum for player dungeon sessions
 */
public enum SessionState {
    /**
     * Player is idle, not in any dungeon
     */
    IDLE,

    /**
     * Instance world is loading
     */
    LOADING,

    /**
     * Player is selecting a buff
     */
    SELECTING,

    /**
     * Player is fighting in the dungeon
     */
    FIGHTING,

    /**
     * Player has completed the dungeon successfully
     */
    COMPLETED,

    /**
     * Player has failed the dungeon
     */
    FAILED,

    /**
     * Rewards are being distributed
     */
    REWARDING
}
