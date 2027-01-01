package com.cipher.ui;

import com.cipher.config.LoginAttemptStore;
import com.cipher.config.LoginAttempts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;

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
    Duration remainingLockout() {
        Duration remaining = Duration.ofMillis(store.load().lockedUntilMillis()).minusMillis(clock.millis());
        if (remaining.compareTo(LOCKOUT) > 0) {
            lock(); // The system clock was set back, which must not extend the lockout beyond its full length.
            return LOCKOUT;
        }

        return remaining.isPositive() ? remaining : Duration.ZERO;
    }

    /**
     * Records a wrong access code, and starts a lockout if it was the last permitted attempt.
     *
     * @return the number of attempts left, which is 0 if a lockout started
     */
    int recordFailure() {
        int failures = Math.max(0, store.load().failures()) + 1;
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
    void recordSuccess() {
        if (!store.load().equals(LoginAttempts.NONE)) {
            store.save(LoginAttempts.NONE);
        }
    }

    private void lock() {
        store.save(new LoginAttempts(0, clock.instant().plus(LOCKOUT).toEpochMilli()));
    }
}
