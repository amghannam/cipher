package com.cipher.access;

import com.cipher.config.LoginAttemptStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;


import static org.junit.jupiter.api.Assertions.assertEquals;

class LoginGuardTest {

    private static final Instant START = Instant.parse("2027-01-01T12:00:00Z");

    @TempDir
    private Path directory;

    @Test
    void thirdFailureLocksForThirtyMinutes() {
        var guard = guardAfter(Duration.ZERO);

        assertEquals(2, guard.recordFailure());
        assertEquals(1, guard.recordFailure());
        assertEquals(Duration.ZERO, guard.remainingLockout());
        assertEquals(0, guard.recordFailure());

        assertEquals(Duration.ofMinutes(30), guard.remainingLockout());
    }

    @Test
    void lockoutSurvivesRestartUntilItEnds() {
        fail(LoginGuard.MAXIMUM_FAILURES);

        assertEquals(Duration.ofSeconds(1), guardAfter(Duration.ofMinutes(30).minusSeconds(1)).remainingLockout());
        assertEquals(Duration.ZERO, guardAfter(Duration.ofMinutes(30)).remainingLockout());
    }

    @Test
    void failuresSurviveRestart() {
        fail(2);

        assertEquals(0, guardAfter(Duration.ofDays(1)).recordFailure());
    }

    @Test
    void attemptsStartOverAfterLockout() {
        fail(LoginGuard.MAXIMUM_FAILURES);

        assertEquals(2, guardAfter(Duration.ofMinutes(31)).recordFailure());
    }

    @Test
    void successForgetsFailures() {
        fail(2);

        guardAfter(Duration.ZERO).recordSuccess();

        assertEquals(2, guardAfter(Duration.ZERO).recordFailure());
    }

    @Test
    void settingClockBackDoesNotExtendLockout() {
        fail(LoginGuard.MAXIMUM_FAILURES);

        var guard = guardAfter(Duration.ofDays(-1));
        assertEquals(Duration.ofMinutes(30), guard.remainingLockout());
        guard.limitLockout();

        assertEquals(Duration.ofMinutes(10),
                guardAfter(Duration.ofDays(-1).plusMinutes(20)).remainingLockout());
    }

    @Test
    void ordinaryLockoutIsNotRestarted() {
        fail(LoginGuard.MAXIMUM_FAILURES);

        guardAfter(Duration.ofMinutes(20)).limitLockout();

        assertEquals(Duration.ofMinutes(10), guardAfter(Duration.ofMinutes(20)).remainingLockout());
    }

    @Test
    void readingLockoutDoesNotChangeIt() throws Exception {
        fail(LoginGuard.MAXIMUM_FAILURES);
        var recorded = Files.readString(directory.resolve("login.json"));

        guardAfter(Duration.ofDays(-1)).remainingLockout();

        assertEquals(recorded, Files.readString(directory.resolve("login.json")));
    }

    @Test
    void damagedCountNeverGrantsMoreAttempts() throws Exception {
        Files.writeString(directory.resolve("login.json"), "{\"failures\": " + Integer.MAX_VALUE + "}");

        assertEquals(0, guardAfter(Duration.ZERO).recordFailure());
    }

    private void fail(int count) {
        var guard = guardAfter(Duration.ZERO);
        for (int i = 0; i < count; i++) {
            guard.recordFailure();
        }
    }

    /**
     * Creates a new guard for the same file, as a restart does.
     */
    private LoginGuard guardAfter(Duration elapsed) {
        return new LoginGuard(new LoginAttemptStore(directory), Clock.fixed(START.plus(elapsed), ZoneOffset.UTC));
    }
}
