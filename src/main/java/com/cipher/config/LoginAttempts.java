package com.cipher.config;

/**
 * The failed sign-in attempts that must survive a restart.
 *
 * @param failures          the number of consecutive failures since the last success or lockout
 * @param lockedUntilMillis the end of the latest lockout in milliseconds since the epoch, or 0 if there was none
 */
public record LoginAttempts(int failures, long lockedUntilMillis) {

    /**
     * The state without failures or a lockout.
     */
    public static final LoginAttempts NONE = new LoginAttempts(0, 0);
}
