package autopilot.core;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class SteeringControllerTest {
    private static final double TOLERANCE = 1.0e-9;
    private static final double NORMAL_SPEED_KMH = 80.0;
    private static final double HIGH_SPEED_KMH = 130.0;
    private SteeringController steering;

    @BeforeEach
    void setUp() {
        steering = new SteeringController();
    }

    @ParameterizedTest(name = "request {0} degrees at {1} km/h -> target {2}")
    @CsvSource({
            "0.0, 0.0, 0.0, 0.0, 0.0",
            "30.25, 80.0, 30.25, 30.25, 30.25",
            "-30.25, 80.0, -30.25, -30.25, -30.25",
            "60.0, 80.0, 60.0, 60.0, 60.0",
            "-60.0, 80.0, -60.0, -60.0, -60.0",
            "60.1, 80.0, 60.1, 60.0, 60.1",
            "-60.1, 80.0, -60.1, -60.0, -60.1",
            "450.0, 80.0, 450.0, 60.0, 120.0",
            "-450.0, 80.0, -450.0, -60.0, -120.0",
            "450.1, 80.0, 450.0, 60.0, 120.0",
            "-450.1, 80.0, -450.0, -60.0, -120.0",
            "200.0, 119.9, 200.0, 60.0, 120.0",
            "200.0, 120.0, 200.0, 60.0, 120.0",
            "200.0, 120.1, 90.0, 60.0, 90.0",
            "-200.0, 120.1, -90.0, -60.0, -90.0",
            "90.0, 130.0, 90.0, 60.0, 90.0",
            "-90.0, 130.0, -90.0, -60.0, -90.0",
            "90.1, 130.0, 90.0, 60.0, 90.0",
            "-90.1, 130.0, -90.0, -60.0, -90.0"
    })
    void shouldClampTargetAndApproachItAtMostSixtyDegreesPerTick(double requestedAngle,
                                                               double speedKmh,
                                                               double expectedTarget,
                                                               double expectedFirstAngle,
                                                               double expectedSecondAngle) {
        double firstAngle = steering.update(requestedAngle, speedKmh);
        assertAll("first tick",
                () -> assertEquals(expectedTarget, steering.getTargetAngleDegrees(), TOLERANCE),
                () -> assertEquals(expectedFirstAngle, firstAngle, TOLERANCE),
                () -> assertEquals(firstAngle, steering.getCurrentAngleDegrees(), TOLERANCE));
        assertEquals(expectedSecondAngle, steering.update(requestedAngle, speedKmh), TOLERANCE,
                "second tick must start from the current angle");

        for (int tick = 3; tick <= 10; tick++) {
            steering.update(requestedAngle, speedKmh);
        }
        assertEquals(expectedTarget, steering.getCurrentAngleDegrees(), TOLERANCE,
                "repeated updates must reach and remain at the target without overshooting");
    }

    @ParameterizedTest(name = "reject angle={0}, speed={1}")
    @CsvSource({
            "NaN, 80.0", "Infinity, 80.0", "-Infinity, 80.0",
            "30.0, -0.1", "30.0, NaN", "30.0, Infinity", "30.0, -Infinity"
    })
    void shouldRejectInvalidInputWithoutChangingSteeringState(double requestedAngle, double speedKmh) {
        steering.update(120.0, NORMAL_SPEED_KMH);

        assertThrows(IllegalArgumentException.class, () -> steering.update(requestedAngle, speedKmh));
        assertAll("failed update must preserve both angles",
                () -> assertEquals(60.0, steering.getCurrentAngleDegrees(), TOLERANCE),
                () -> assertEquals(120.0, steering.getTargetAngleDegrees(), TOLERANCE));
    }

    @Test
    void shouldReverseDirectionGraduallyFromCurrentAngle() {
        turnTo(180.0, 3);

        double[] expectedAngles = {120.0, 60.0, 0.0, -60.0, -120.0, -180.0, -180.0};
        for (double expectedAngle : expectedAngles) {
            assertEquals(expectedAngle, steering.update(-180.0, NORMAL_SPEED_KMH), TOLERANCE);
        }
    }

    @Test
    void shouldReturnGraduallyToHighSpeedRangeWhenSpeedIncreases() {
        turnTo(300.0, 5);

        double[] expectedAngles = {240.0, 180.0, 120.0, 90.0, 90.0};
        for (double expectedAngle : expectedAngles) {
            assertEquals(expectedAngle, steering.update(300.0, HIGH_SPEED_KMH), TOLERANCE);
            assertEquals(90.0, steering.getTargetAngleDegrees(), TOLERANCE);
        }
    }

    @Test
    void shouldAllowWiderTurnsAgainWhenSpeedFalls() {
        steering.update(300.0, HIGH_SPEED_KMH);
        steering.update(300.0, HIGH_SPEED_KMH);

        assertEquals(150.0, steering.update(300.0, 120.0), TOLERANCE);
        assertEquals(300.0, steering.getTargetAngleDegrees(), TOLERANCE);
    }

    @Test
    void shouldSelfCenterGraduallyFromPositiveAngleWithoutOvershooting() {
        turnTo(150.0, 3);

        assertCenteringSequence(90.0, 30.0, 0.0, 0.0);
    }

    @Test
    void shouldSelfCenterGraduallyFromNegativeAngleWithoutOvershooting() {
        turnTo(-150.0, 3);

        assertCenteringSequence(-90.0, -30.0, 0.0, 0.0);
    }

    @Test
    void shouldRemainCenteredWhenAlreadyCentered() {
        assertEquals(0.0, steering.selfCenter(), TOLERANCE);
    }

    private void turnTo(double angle, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            steering.update(angle, NORMAL_SPEED_KMH);
        }
        assertEquals(angle, steering.getCurrentAngleDegrees(), TOLERANCE, "starting angle");
    }

    private void assertCenteringSequence(double... expectedAngles) {
        for (double expectedAngle : expectedAngles) {
            assertEquals(expectedAngle, steering.selfCenter(), TOLERANCE);
            assertEquals(0.0, steering.getTargetAngleDegrees(), TOLERANCE, "centering clears the old target");
        }
    }
}
