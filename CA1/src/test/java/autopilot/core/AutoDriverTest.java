package autopilot.core;

import autopilot.exception.SensorFailureException;
import autopilot.sensor.LaneSensor;
import autopilot.sensor.ObstacleSensor;
import autopilot.sensor.SpeedSensor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AutoDriverTest {
    private static final double CURRENT_SPEED_KMH = 80.0;
    private static final double TARGET_SPEED_KMH = 80.0;
    private static final double CLEAR_DISTANCE_METERS = 100.0;
    private static final double CENTERED_LANE_OFFSET_METERS = 0.0;
    private static final double LANE_DEVIATION_METERS = 1.0;
    private static final double CENTERED_STEERING_DEGREES = 0.0;
    private static final double LANE_CORRECTION_DEGREES = 45.0;
    private static final double NO_BRAKE_PRESSURE = 0.0;
    private static final double SAFE_MODE_BRAKE_PRESSURE = 30.0;
    private static final double TOLERANCE = 1.0e-9;

    private SpeedSensor speedSensor;
    private ObstacleSensor obstacleSensor;
    private LaneSensor laneSensor;

    private enum FailedSensor { SPEED, OBSTACLE }

    @BeforeEach
    void setUp() {
        speedSensor = () -> CURRENT_SPEED_KMH;
        obstacleSensor = () -> CLEAR_DISTANCE_METERS;
        laneSensor = () -> CENTERED_LANE_OFFSET_METERS;
    }

    @Test
    void shouldHoldSpeedWhenRoadIsClearAndTargetSpeedIsReached() {
        AutoDriver autoDriver = createDriver();
        AutoDriver.DriveResult expected = new AutoDriver.DriveResult(
                CENTERED_STEERING_DEGREES, NO_BRAKE_PRESSURE,
                AdaptiveCruise.Mode.HOLD, false, false);

        AutoDriver.DriveResult actual = autoDriver.tick(GearBox.Gear.D);

        // The immutable record represents one complete normal-driving result.
        assertEquals(expected, actual);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("laneCorrectionCases")
    void shouldCorrectLaneDeviationInOppositeDirection(String scenario,
                                                       double laneOffsetMeters,
                                                       double expectedSteeringDegrees) {
        laneSensor = () -> laneOffsetMeters;
        AutoDriver autoDriver = createDriver();

        AutoDriver.DriveResult result = autoDriver.tick(GearBox.Gear.D);

        assertEquals(expectedSteeringDegrees, result.steeringAngleDegrees(), TOLERANCE, scenario);
    }

    static Stream<Arguments> laneCorrectionCases() {
        return Stream.of(
                Arguments.of("right deviation requires left steering",
                        LANE_DEVIATION_METERS, -LANE_CORRECTION_DEGREES),
                Arguments.of("left deviation requires right steering",
                        -LANE_DEVIATION_METERS, LANE_CORRECTION_DEGREES));
    }

    @ParameterizedTest(name = "failed sensor = {0}")
    @MethodSource("failedSensors")
    void shouldEnterSafeModeWhenSensorFails(FailedSensor failedSensor) {
        SensorFailureException failure = new SensorFailureException(failedSensor + " sensor unavailable");
        switch (failedSensor) {
            case SPEED -> speedSensor = () -> { throw failure; };
            case OBSTACLE -> obstacleSensor = () -> { throw failure; };
        }
        AutoDriver autoDriver = createDriver();
        AutoDriver.DriveResult expected = new AutoDriver.DriveResult(
                CENTERED_STEERING_DEGREES, SAFE_MODE_BRAKE_PRESSURE,
                AdaptiveCruise.Mode.BRAKE, false, true);

        AutoDriver.DriveResult actual = autoDriver.tick(GearBox.Gear.D);

        assertEquals(expected, actual, "safe-mode result after " + failedSensor + " failure");
    }

    static Stream<FailedSensor> failedSensors() {
        return Stream.of(FailedSensor.SPEED, FailedSensor.OBSTACLE);
    }

    private AutoDriver createDriver() {
        return new AutoDriver(speedSensor, obstacleSensor, laneSensor, TARGET_SPEED_KMH);
    }
}
