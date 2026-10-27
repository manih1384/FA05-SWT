# Test design and assignment requirements

## Part 1: controller unit tests

Tests live in `src/test/java/autopilot/core`, matching the production package.
CSV resources live in `src/test/resources/autopilot/core`.

| Class | Behaviors checked |
|---|---|
| AdaptiveCruise | Safe-distance calculation, fractional/zero speed, emergency and safe-distance boundaries, all four modes, acceleration cap, invalid input, hysteresis, release-state clearing, emergency recovery, and changing speed. |
| GearBox | All different-gear transitions at rest, reverse-entry and stationary-shift boundaries, supported transitions while moving, same-gear no-op without sensor access, fresh sensor readings, invalid/failing sensors, null targets, and unchanged gear after rejection. |
| SteeringController | Signed/fractional requests, physical/high-speed target limits, exact 120 km/h boundary, 60-degree movement limit, repeated ticks, reversal, changing speed, centering from both directions, no overshoot, and state preservation after invalid input. |
| BrakeController | Valid gears, zero values, pressure cap, both strict ABS thresholds, alternating pulses, ABS reset after ordinary/emergency braking, emergency pressure/warning, invalid input, null/park rejection, and unchanged state after rejection. |

Tests use explicit expected results and representative input partitions, with extra cases just below, at, and above meaningful thresholds.
Stateful sequences exercise one object within a test. Independent tests and parameterized invocations start with fresh objects.
Floating-point arithmetic is compared with a tolerance of `1e-9`.
Public getters are used to observe the effects of operations; there are no dedicated constructor/getter/setter tests.

## Part 2: supplied AutoDriver test review

The original five scenarios are preserved: normal cruising, positive/negative lane deviation, and speed/obstacle sensor failure.
They are expressed as three descriptive test methods with five executions:

| Test method | Executions | Expected behavior |
|---|---:|---|
| shouldHoldSpeedWhenRoadIsClearAndTargetSpeedIsReached | 1 | Centered steering, zero braking, HOLD mode, no warning, and safe mode off. |
| shouldCorrectLaneDeviationInOppositeDirection | 2 | Right deviation produces -45 degrees; left deviation produces +45 degrees. |
| shouldEnterSafeModeWhenSensorFails | 2 | Speed or obstacle failure produces centered steering, 30-percent braking, BRAKE mode, no emergency warning, and safe mode on. |

### Review findings and changes

| Finding in supplied tests | Change and reason |
|---|---|
| `test1` and abbreviated lane names did not explain the expected behavior. | All tests use consistent `should...` names that state the behavior. |
| A non-null result/mode did not establish that the normal cruising decision was correct. | The normal-driving test compares the complete expected immutable `DriveResult` with the actual result. |
| Lane tests checked only the sign, allowing an incorrect correction magnitude to pass. | Lane cases check the expected signed 45-degree correction with a numeric tolerance. |
| Positive/negative lane tests duplicated setup and assertion logic. | One MethodSource test supplies both cases with readable invocation names. |
| Speed/obstacle failure tests duplicated construction and five result assertions. | One MethodSource test supplies a named failing-sensor enum and compares the expected safe-mode record. |
| Repeated numeric literals and sensor-failure text obscured their role. | Shared inputs/expected values use named constants; failure messages identify the sensor and are not matched as brittle exact strings. |
| Verbose anonymous sensor classes obscured a one-value stub. | Simple lambdas provide deterministic sensor readings or throw the intended failure. |

`@BeforeEach` prepares fresh sensor stubs, and each invocation creates its own AutoDriver.
The sensor enum selects which interface fails; both branches are exercised.
No mocking framework, hardware, network access, sleeps, or test-order dependency is needed.

Multiple assertions are appropriate when they describe one behavior. The record comparisons check all fields of one result, rather than unrelated behaviors.
The expected fields use exact values assigned by the implementation (0, 30, and enum/boolean values); computed decimal values elsewhere use a tolerance.
Additional AutoDriver scenarios are outside this required review; the original five scenarios remain the scope.

## Part 3: all five parameter sources

Each required annotation has a concrete example testing a different production method:

| Source | Test class and method | Production method | Invocations |
|---|---|---|---:|
| `@ValueSource` | AdaptiveCruiseTest.shouldRejectInvalidSpeedWhenCalculatingSafeDistance | AdaptiveCruise.safeDistanceFor | 4 |
| `@CsvSource` | SteeringControllerTest.shouldClampTargetAndApproachItAtMostSixtyDegreesPerTick | SteeringController.update | 19 |
| `@CsvFileSource` | AdaptiveCruiseTest.shouldChooseDecisionFromCurrentSpeedAndDistance | AdaptiveCruise.update | 16 |
| `@EnumSource` | BrakeControllerTest.shouldApplyFullEmergencyPressureAndWarningInAllowedGears | BrakeController.emergencyBrake | 3 |
| `@MethodSource` | GearBoxTest.shouldAllowOnlySpecifiedGearTransitions | GearBox.changeTo | 21 |

- ValueSource provides simple invalid speeds, including NaN and infinities.
- CsvSource keeps a compact table of steering requests, speeds, and explicit expected angles in Java.
- CsvFileSource loads the named decision table from `/autopilot/core/adaptive-cruise-decisions.csv`; the first line is a header and is skipped. A second CSV covers invalid update inputs.
- EnumSource includes R, N, and D for permitted emergency braking; park/null rejection has separate tests.
- MethodSource creates typed gear-state tuples, including enum values, speed, and whether a transition is permitted.

AutoDriver also uses MethodSource to remove duplication. Additional uses do not replace the five distinct production-method examples above.
The existing `junit-jupiter` dependency supplies parameterized-test support; no extra dependency is necessary.

## Results and limits

The complete suite has 127 passing executions: 122 controller unit-test executions and five AutoDriver executions.
Some ordinary brake tests check a small collection of related cases using fresh instances; each ordinary test method counts once in JUnit's execution total.
All tests must report zero failures, errors, or skipped cases.
The selected mutation experiments provide additional evidence that assertions detect specific mistakes; they do not establish exhaustive correctness or a measured coverage percentage.

Run from the project root:

```powershell
.\mvnw.cmd test
.\mvnw.cmd "-Dtest=AutoDriverTest" test
.\mvnw.cmd "-Dtest=AdaptiveCruiseTest,GearBoxTest,SteeringControllerTest,BrakeControllerTest" test
```

The original behavior has a few intentional details to understand for the oral review:

- GearBox only permits the transitions implemented in its table; direct P-to-D is rejected even at rest.
- Steering limits its target at high speed and returns an existing larger angle gradually.
- BrakeController keeps the emergency warning active during subsequent normal braking because it has no warning-reset API.
- AdaptiveCruise uses current speed for thresholds, remembers braking history, and holds rather than braking solely because speed exceeds the target.
