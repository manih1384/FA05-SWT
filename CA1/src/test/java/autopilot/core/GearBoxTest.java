package autopilot.core;

import autopilot.exception.IllegalGearChangeException;
import autopilot.exception.SensorFailureException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.stream.Stream;

import static autopilot.core.GearBox.Gear.*;
import static org.junit.jupiter.api.Assertions.*;

class GearBoxTest {
    private GearBox gearbox;
    private double speedKmh;
    private SensorFailureException sensorFailure;

    @BeforeEach
    void setUp() {
        gearbox = new GearBox(() -> {
            if (sensorFailure != null) {
                throw sensorFailure;
            }
            return speedKmh;
        });
    }

    @ParameterizedTest(name = "{0} -> {1} at {2} km/h: allowed={3}")
    @MethodSource("transitionCases")
    void shouldAllowOnlySpecifiedGearTransitions(GearBox.Gear startingGear,
                                                 GearBox.Gear targetGear,
                                                 double measuredSpeedKmh,
                                                 boolean allowed) {
        moveTo(startingGear);
        speedKmh = measuredSpeedKmh;

        if (allowed) {
            assertDoesNotThrow(() -> gearbox.changeTo(targetGear));
            assertEquals(targetGear, gearbox.getCurrentGear());
        } else {
            assertThrows(IllegalGearChangeException.class, () -> gearbox.changeTo(targetGear));
            assertEquals(startingGear, gearbox.getCurrentGear(), "rejected shifts must preserve state");
        }
    }

    static Stream<Arguments> transitionCases() {
        // All 12 different-gear transitions at rest, plus moving-speed boundaries.
        // Expectations are explicit rather than calculated from the implementation.
        return Stream.of(
                Arguments.of(P, R, 0.0, true),
                Arguments.of(P, N, 0.0, false),
                Arguments.of(P, D, 0.0, false),
                Arguments.of(R, P, 0.0, false),
                Arguments.of(R, N, 0.0, true),
                Arguments.of(R, D, 0.0, true),
                Arguments.of(N, P, 0.0, false),
                Arguments.of(N, R, 0.0, false),
                Arguments.of(N, D, 0.0, true),
                Arguments.of(D, P, 0.0, false),
                Arguments.of(D, R, 0.0, true),
                Arguments.of(D, N, 0.0, false),
                Arguments.of(P, R, 4.9, true),
                Arguments.of(P, R, 5.0, false),
                Arguments.of(P, R, 5.1, false),
                Arguments.of(R, D, 0.1, false),
                Arguments.of(R, D, 80.0, false),
                Arguments.of(D, R, 0.1, false),
                Arguments.of(D, R, 80.0, false),
                Arguments.of(R, N, 80.0, true),
                Arguments.of(N, D, 80.0, true));
    }

    @ParameterizedTest(name = "already in {0}")
    @MethodSource("gears")
    void shouldLeaveSameGearUnchangedWithoutReadingSensor(GearBox.Gear gear) {
        moveTo(gear);
        sensorFailure = new SensorFailureException("sensor must not be read for a no-op shift");

        assertDoesNotThrow(() -> gearbox.changeTo(gear));
        assertEquals(gear, gearbox.getCurrentGear());
    }

    static Stream<GearBox.Gear> gears() {
        return Arrays.stream(GearBox.Gear.values());
    }

    @ParameterizedTest(name = "invalid sensor speed = {0}")
    @MethodSource("invalidSpeeds")
    void shouldRejectInvalidSpeedWithoutChangingGear(double invalidSpeedKmh) {
        speedKmh = invalidSpeedKmh;

        assertThrows(IllegalArgumentException.class, () -> gearbox.changeTo(R));
        assertEquals(P, gearbox.getCurrentGear());
    }

    static Stream<Double> invalidSpeeds() {
        return Stream.of(-0.1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY);
    }

    @Test
    void shouldPropagateSensorFailureWithoutChangingGear() {
        moveTo(R);
        sensorFailure = new SensorFailureException("speed sensor unavailable");

        SensorFailureException thrown = assertThrows(SensorFailureException.class,
                () -> gearbox.changeTo(D));

        assertSame(sensorFailure, thrown);
        assertEquals(R, gearbox.getCurrentGear());
    }

    @Test
    void shouldRejectNullTargetWithoutChangingGear() {
        assertThrows(NullPointerException.class, () -> gearbox.changeTo(null));
        assertEquals(P, gearbox.getCurrentGear());
    }

    @Test
    void shouldReadCurrentSpeedAgainForEachGearChange() {
        speedKmh = 4.0;
        gearbox.changeTo(R);
        speedKmh = 0.1;
        assertThrows(IllegalGearChangeException.class, () -> gearbox.changeTo(D));
        assertEquals(R, gearbox.getCurrentGear());

        speedKmh = 0.0;
        gearbox.changeTo(D);

        assertEquals(D, gearbox.getCurrentGear());
    }

    private void moveTo(GearBox.Gear gear) {
        // Reach each starting state through supported shifts while stationary.
        if (gear != P) {
            gearbox.changeTo(R);
        }
        if (gear == N || gear == D) {
            gearbox.changeTo(gear);
        }
    }
}
