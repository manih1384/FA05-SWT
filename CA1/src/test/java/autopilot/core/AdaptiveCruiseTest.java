package autopilot.core;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.ValueSource;

import static autopilot.core.AdaptiveCruise.Mode.ACCELERATE;
import static autopilot.core.AdaptiveCruise.Mode.BRAKE;
import static autopilot.core.AdaptiveCruise.Mode.EMERGENCY_BRAKE;
import static autopilot.core.AdaptiveCruise.Mode.HOLD;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AdaptiveCruiseTest {
    private static final double TARGET_SPEED_KMH = 100.0;
    private static final double CURRENT_SPEED_KMH = 80.0;
    private static final double SAFE_DISTANCE_METERS = 40.0;
    private static final double EMERGENCY_DISTANCE_METERS = 20.0;
    private static final double RELEASE_DISTANCE_METERS = 48.0;
    private static final double UNSAFE_DISTANCE_METERS = 30.0;
    private static final double TOLERANCE = 1.0e-9;

    private AdaptiveCruise cruise;

    @BeforeEach
    void setUp() {
        // Each test, including each parameterized invocation, gets fresh state.
        cruise = new AdaptiveCruise(TARGET_SPEED_KMH);
    }

    @Test
    void shouldReturnZeroSafeDistanceWhenStopped() {
        assertEquals(0.0, cruise.safeDistanceFor(0.0), TOLERANCE);
    }

    @Test
    void shouldCalculateSafeDistanceFromCurrentSpeed() {
        assertEquals(SAFE_DISTANCE_METERS,
                cruise.safeDistanceFor(CURRENT_SPEED_KMH), TOLERANCE);
    }

    @Test
    void shouldPreserveFractionalSpeedWhenCalculatingSafeDistance() {
        assertEquals(40.25, cruise.safeDistanceFor(80.5), TOLERANCE);
    }

    @ParameterizedTest(name = "invalid speed = {0}")
    @ValueSource(doubles = {-0.1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    void shouldRejectInvalidSpeedWhenCalculatingSafeDistance(double invalidSpeedKmh) {
        assertThrows(IllegalArgumentException.class,
                () -> cruise.safeDistanceFor(invalidSpeedKmh));
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/autopilot/core/adaptive-cruise-decisions.csv", numLinesToSkip = 1)
    void shouldChooseDecisionFromCurrentSpeedAndDistance(String scenario,
                                                        double speedKmh,
                                                        double distanceMeters,
                                                        AdaptiveCruise.Mode expectedMode,
                                                        double expectedAmount) {
        AdaptiveCruise.Decision decision = cruise.update(speedKmh, distanceMeters);

        assertDecision(scenario, decision, expectedMode, expectedAmount);
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/autopilot/core/adaptive-cruise-invalid-inputs.csv", numLinesToSkip = 1)
    void shouldRejectInvalidSensorInputWhenUpdating(String scenario,
                                                    double speedKmh,
                                                    double distanceMeters) {
        assertThrows(IllegalArgumentException.class,
                () -> cruise.update(speedKmh, distanceMeters), scenario);
    }

    @Test
    void shouldHoldWhenStoppedAtZeroTargetWithPositiveDistance() {
        AdaptiveCruise stoppedCruise = new AdaptiveCruise(0.0);

        AdaptiveCruise.Decision decision = stoppedCruise.update(0.0, 1.0);

        assertDecision("already at zero target", decision, HOLD, 0.0);
    }

    @Test
    void shouldContinueProportionalBrakingWhileDistanceRemainsUnsafe() {
        cruise.update(CURRENT_SPEED_KMH, UNSAFE_DISTANCE_METERS);

        AdaptiveCruise.Decision decision = cruise.update(CURRENT_SPEED_KMH, 35.0);

        assertDecision("still below safe distance", decision, BRAKE, 12.5);
    }

    @Test
    void shouldReleaseBrakingAtReleaseDistanceAndClearBrakingState() {
        assertDecision("start braking",
                cruise.update(CURRENT_SPEED_KMH, UNSAFE_DISTANCE_METERS), BRAKE, 25.0);
        assertDecision("safe distance does not release braking",
                cruise.update(CURRENT_SPEED_KMH, SAFE_DISTANCE_METERS), BRAKE, 10.0);
        assertDecision("just below release distance",
                cruise.update(CURRENT_SPEED_KMH, RELEASE_DISTANCE_METERS - 0.1), BRAKE, 10.0);
        assertDecision("exact release distance",
                cruise.update(CURRENT_SPEED_KMH, RELEASE_DISTANCE_METERS), ACCELERATE, 5.0);
        assertDecision("braking stays released inside the recovery interval",
                cruise.update(CURRENT_SPEED_KMH, 45.0), ACCELERATE, 5.0);
    }

    @Test
    void shouldReleaseBrakingWhenDistanceExceedsReleaseDistance() {
        cruise.update(CURRENT_SPEED_KMH, UNSAFE_DISTANCE_METERS);

        AdaptiveCruise.Decision decision = cruise.update(
                CURRENT_SPEED_KMH, RELEASE_DISTANCE_METERS + 0.1);

        assertDecision("beyond release distance", decision, ACCELERATE, 5.0);
    }

    @Test
    void shouldRetainBrakingStateAfterEmergency() {
        assertDecision("start emergency braking",
                cruise.update(CURRENT_SPEED_KMH, EMERGENCY_DISTANCE_METERS), EMERGENCY_BRAKE, 100.0);
        assertDecision("safe distance still requires hysteresis braking",
                cruise.update(CURRENT_SPEED_KMH, 45.0), BRAKE, 10.0);
        assertDecision("return to ordinary proportional braking",
                cruise.update(CURRENT_SPEED_KMH, UNSAFE_DISTANCE_METERS), BRAKE, 25.0);
        assertDecision("release after emergency recovery",
                cruise.update(CURRENT_SPEED_KMH, RELEASE_DISTANCE_METERS), ACCELERATE, 5.0);
    }

    @Test
    void shouldPrioritizeEmergencyBrakingWhileAlreadyBraking() {
        cruise.update(CURRENT_SPEED_KMH, UNSAFE_DISTANCE_METERS);

        AdaptiveCruise.Decision decision = cruise.update(
                CURRENT_SPEED_KMH, EMERGENCY_DISTANCE_METERS);

        assertDecision("emergency overrides existing ordinary braking",
                decision, EMERGENCY_BRAKE, 100.0);
    }

    @Test
    void shouldRecalculateDistanceThresholdsWhenSpeedChanges() {
        cruise.update(CURRENT_SPEED_KMH, UNSAFE_DISTANCE_METERS);

        // At 100 km/h the safe distance is 50 m and the release distance is 60 m.
        assertDecision("55 m exceeds the old release threshold but not the new one",
                cruise.update(TARGET_SPEED_KMH, 55.0), BRAKE, 10.0);
        assertDecision("release at the new threshold while already at target speed",
                cruise.update(TARGET_SPEED_KMH, 60.0), HOLD, 0.0);
        assertDecision("holding after release also clears braking state",
                cruise.update(CURRENT_SPEED_KMH, 45.0), ACCELERATE, 5.0);
    }

    private static void assertDecision(String scenario,
                                       AdaptiveCruise.Decision actual,
                                       AdaptiveCruise.Mode expectedMode,
                                       double expectedAmount) {
        // Mode and amount together describe one decision, so report both failures.
        assertAll(scenario,
                () -> assertEquals(expectedMode, actual.mode(), "decision mode"),
                () -> assertEquals(expectedAmount, actual.amount(), TOLERANCE, "decision amount"));
    }
}
