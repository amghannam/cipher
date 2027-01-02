package com.cipher.access;

import com.cipher.config.LoginAttemptStore;
import com.cipher.config.LoginAttempts;
import java.time.Clock;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Locks the login screen after repeated failures. Failures and lockouts persist when the application restarts.
 */
public final class LoginGuard {

    static final int MAXIMUM_FAILURES = 3;
    static final Duration LOCKOUT = Duration.ofMinutes(30);

    private static final Logger LOGGER = LoggerFactory.getLogger(LoginGuard.class);

    private final LoginAttemptStore store;
    private final Clock clock;

    /**
     * Creates a guard.
     *
     * @param store the storage for failed attempts
     * @param clock the source of the current time
     */
    public LoginGuard(LoginAttemptStore store, Clock clock) {
        this.store = store;
        this.clock = clock;
    }

    /**
     * Returns how long signing in remains impossible.
     *
     * @return the remaining time, or zero if signing in is possible
     */
    public Duration remainingLockout() {
        Duration remaining = recordedLockout();
        if (remaining.compareTo(LOCKOUT) > 0) {
            return LOCKOUT;
        }

        return remaining.isPositive() ? remaining : Duration.ZERO;
    }

    /**
     * Shortens a lockout that became longer than its full length because the system clock was set back. Without this
     * correction, the remaining time would not decrease until the clock has caught up.
     */
    public void limitLockout() {
        if (recordedLockout().compareTo(LOCKOUT) > 0) {
            lock();
        }
    }

    /**
     * Records a wrong access code, and starts a lockout if it was the last permitted attempt.
     *
     * @return the number of attempts left, which is 0 if a lockout started
     */
    public int recordFailure() {
        int failures = Math.clamp(store.load().failures(), 0, MAXIMUM_FAILURES) + 1;
        if (failures >= MAXIMUM_FAILURES) {
            lock();
            LOGGER.warn("Signing in was locked after repeated failures");
            return 0;
        }

        store.save(new LoginAttempts(failures, 0));
        return MAXIMUM_FAILURES - failures;
    }

    /**
     * Forgets earlier failures after the correct access code was entered.
     */
    public void recordSuccess() {
        if (!store.load().equals(LoginAttempts.NONE)) {
            store.save(LoginAttempts.NONE);
        }
    }

    private Duration recordedLockout() {
        return Duration.ofMillis(store.load().lockedUntilMillis()).minusMillis(clock.millis());
    }

    private void lock() {
        store.save(new LoginAttempts(0, clock.instant().plus(LOCKOUT).toEpochMilli()));
    }
}
