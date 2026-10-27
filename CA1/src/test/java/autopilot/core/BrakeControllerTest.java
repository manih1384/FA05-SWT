package autopilot.core;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static autopilot.core.GearBox.Gear.*;
import static org.junit.jupiter.api.Assertions.*;

class BrakeControllerTest {
    private static final double TOLERANCE = 1.0e-9;
    private static final double MOVING_SPEED_KMH = 80.0;
    private static final double FULL_PRESSURE = 100.0;
    private BrakeController brakes;

    @BeforeEach
    void setUp() {
        brakes = new BrakeController();
    }

    @Test
    void shouldApplyRequestedPressureInEveryNonParkGear() {
        for (GearBox.Gear gear : new GearBox.Gear[]{R, N, D}) {
            BrakeController controller = new BrakeController();
            double actual = controller.apply(40.0, MOVING_SPEED_KMH, gear);
            assertAll("ordinary braking in " + gear,
                    () -> assertEquals(40.0, actual, TOLERANCE),
                    () -> assertEquals(40.0, controller.getPressure(), TOLERANCE),
                    () -> assertFalse(controller.isWarningActive()));
        }
    }

    @Test
    void shouldAcceptZeroPressureAndSpeed() {
        assertEquals(0.0, brakes.apply(0.0, 0.0, D), TOLERANCE);
    }

    @Test
    void shouldCapPressureAtOneHundredWhenAbsIsInactive() {
        assertEquals(FULL_PRESSURE, brakes.apply(150.0, 30.0, D), TOLERANCE);
        assertEquals(FULL_PRESSURE, brakes.getPressure(), TOLERANCE);
    }

    @Test
    void shouldKeepRequestedPressureAtAndBelowAbsBoundaries() {
        // pressure, speed, expected pressure: ABS requires BOTH strict thresholds.
        double[][] cases = {
                {79.9, 30.1, 79.9},
                {80.0, 30.1, 80.0},
                {80.1, 29.9, 80.1},
                {80.1, 30.0, 80.1},
                {100.0, 30.0, 100.0}
        };
        for (double[] testCase : cases) {
            BrakeController controller = new BrakeController();
            assertEquals(testCase[2], controller.apply(testCase[0], testCase[1], D), TOLERANCE,
                    "pressure=" + testCase[0] + ", speed=" + testCase[1]);
        }
    }

    @Test
    void shouldActivateAbsJustAboveBothThresholds() {
        assertEquals(90.0, brakes.apply(80.1, 30.1, D), TOLERANCE);
    }

    @Test
    void shouldAlternateAbsPulsesWhileConditionsRemainActive() {
        double[] expectedPulses = {90.0, 60.0, 90.0, 60.0};
        for (double expectedPulse : expectedPulses) {
            assertEquals(expectedPulse, brakes.apply(FULL_PRESSURE, MOVING_SPEED_KMH, D), TOLERANCE);
            assertEquals(expectedPulse, brakes.getPressure(), TOLERANCE);
        }
        assertFalse(brakes.isWarningActive(), "ABS alone must not activate the emergency warning");
    }

    @Test
    void shouldUseAbsEvenWhenRequestedPressureExceedsMaximum() {
        assertEquals(90.0, brakes.apply(150.0, MOVING_SPEED_KMH, D), TOLERANCE);
        assertEquals(60.0, brakes.apply(150.0, MOVING_SPEED_KMH, D), TOLERANCE);
    }

    @Test
    void shouldRestartAbsWithHighPulseAfterPressureFallsToThreshold() {
        brakes.apply(FULL_PRESSURE, MOVING_SPEED_KMH, D);
        assertEquals(80.0, brakes.apply(80.0, MOVING_SPEED_KMH, D), TOLERANCE);

        assertEquals(90.0, brakes.apply(FULL_PRESSURE, MOVING_SPEED_KMH, D), TOLERANCE);
    }

    @Test
    void shouldRestartAbsWithHighPulseAfterSpeedFallsToThreshold() {
        brakes.apply(FULL_PRESSURE, MOVING_SPEED_KMH, D);
        assertEquals(FULL_PRESSURE, brakes.apply(FULL_PRESSURE, 30.0, D), TOLERANCE);

        assertEquals(90.0, brakes.apply(FULL_PRESSURE, MOVING_SPEED_KMH, D), TOLERANCE);
    }

    @Test
    void shouldRejectInvalidPressureWithoutChangingPressureOrAbsSequence() {
        double[] invalidValues = {-0.1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (double invalidPressure : invalidValues) {
            BrakeController controller = controllerAfterFirstAbsPulse();
            assertThrows(IllegalArgumentException.class,
                    () -> controller.apply(invalidPressure, MOVING_SPEED_KMH, D),
                    "invalid pressure=" + invalidPressure);
            assertUnchangedAbsState(controller);
        }
    }

    @Test
    void shouldRejectInvalidSpeedWithoutChangingPressureOrAbsSequence() {
        double[] invalidValues = {-0.1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (double invalidSpeed : invalidValues) {
            BrakeController controller = controllerAfterFirstAbsPulse();
            assertThrows(IllegalArgumentException.class,
                    () -> controller.apply(FULL_PRESSURE, invalidSpeed, D),
                    "invalid speed=" + invalidSpeed);
            assertUnchangedAbsState(controller);
        }
    }

    @Test
    void shouldRejectOrdinaryBrakingInParkWithoutChangingAbsState() {
        brakes = controllerAfterFirstAbsPulse();

        assertThrows(IllegalStateException.class, () -> brakes.apply(FULL_PRESSURE, MOVING_SPEED_KMH, P));
        assertUnchangedAbsState(brakes);
    }

    @Test
    void shouldRejectOrdinaryBrakingWithNullGearWithoutChangingAbsState() {
        brakes = controllerAfterFirstAbsPulse();

        assertThrows(NullPointerException.class, () -> brakes.apply(FULL_PRESSURE, MOVING_SPEED_KMH, null));
        assertUnchangedAbsState(brakes);
    }

    @ParameterizedTest(name = "emergency braking in {0}")
    @EnumSource(value = GearBox.Gear.class, names = {"R", "N", "D"})
    void shouldApplyFullEmergencyPressureAndWarningInAllowedGears(GearBox.Gear gear) {
        brakes.apply(FULL_PRESSURE, MOVING_SPEED_KMH, gear);
        brakes.apply(FULL_PRESSURE, MOVING_SPEED_KMH, gear);

        brakes.emergencyBrake(gear);

        assertAll("emergency overrides existing ABS pressure",
                () -> assertEquals(FULL_PRESSURE, brakes.getPressure(), TOLERANCE),
                () -> assertTrue(brakes.isWarningActive()));
    }

    @Test
    void shouldRejectEmergencyBrakingInParkWithoutChangingAbsState() {
        brakes = controllerAfterFirstAbsPulse();

        assertThrows(IllegalStateException.class, () -> brakes.emergencyBrake(P));
        assertUnchangedAbsState(brakes);
    }

    @Test
    void shouldRejectEmergencyBrakingWithNullGearWithoutChangingAbsState() {
        brakes = controllerAfterFirstAbsPulse();

        assertThrows(NullPointerException.class, () -> brakes.emergencyBrake(null));
        assertUnchangedAbsState(brakes);
    }

    @Test
    void shouldRestartAbsWithHighPulseAfterEmergencyBraking() {
        brakes.apply(FULL_PRESSURE, MOVING_SPEED_KMH, D);
        brakes.emergencyBrake(D);

        assertEquals(90.0, brakes.apply(FULL_PRESSURE, MOVING_SPEED_KMH, D), TOLERANCE);
    }

    @Test
    void shouldKeepEmergencyWarningActiveDuringSubsequentOrdinaryBraking() {
        brakes.emergencyBrake(D);

        assertEquals(20.0, brakes.apply(20.0, MOVING_SPEED_KMH, D), TOLERANCE);
        assertTrue(brakes.isWarningActive(), "the current API has no warning-reset operation");
    }

    private static BrakeController controllerAfterFirstAbsPulse() {
        BrakeController controller = new BrakeController();
        assertEquals(90.0, controller.apply(FULL_PRESSURE, MOVING_SPEED_KMH, D), TOLERANCE);
        return controller;
    }

    private static void assertUnchangedAbsState(BrakeController controller) {
        assertAll("rejected request must not change brake state",
                () -> assertEquals(90.0, controller.getPressure(), TOLERANCE),
                () -> assertFalse(controller.isWarningActive()));
        assertEquals(60.0, controller.apply(FULL_PRESSURE, MOVING_SPEED_KMH, D), TOLERANCE,
                "rejected request must not consume or reset the next ABS pulse");
    }
}
