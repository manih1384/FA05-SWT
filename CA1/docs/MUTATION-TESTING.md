# Selected defect-detection experiments

A separate project copy was created for each deliberate defect. Each mutant compiled and ran the relevant test class. Compilation failures were not counted as detections.
Unmodified baselines passed before the experiments, and source/test hashes confirmed that mutation runs did not alter the original project.

| Class | Selected defects detected |
|---|---:|
| AdaptiveCruise | 18/18 |
| GearBox | 12/12 |
| SteeringController | 13/13 |
| BrakeController | 16/16 |
| AutoDriver | 8/8 |
| Total | 67/67 |

The controller experiments were performed during Part 1 using those unchanged controller tests. AutoDriver experiments were performed after the Part 2 refactoring.
These are hand-selected behavioral defects, not an exhaustive mutation score, measured coverage percentage, or proof of complete correctness.

## Part 2 examples

- Changing lane correction from 45 to 30 degrees is detected by the new magnitude assertions. The supplied sign-only assertions would still accept those signs.
- Reporting ACCELERATE instead of HOLD during normal driving is detected by the expected DriveResult. The supplied non-null mode assertion would still accept that enum value.
- Both sensor-failure invocations detect wrong safe-mode pressure, steering, and flags.

## All selected defects

| ID | Class | Defect | Failing executions |
|---|---|---|---:|
| M01 | AdaptiveCruise | Wrong safe-distance factor | 15 |
| M02 | AdaptiveCruise | Exclude the exact emergency boundary | 5 |
| M03 | AdaptiveCruise | Emergency braking starts too late | 5 |
| M04 | AdaptiveCruise | Brake at exactly the safe distance | 1 |
| M05 | AdaptiveCruise | Accelerate at exactly the safe distance | 1 |
| M06 | AdaptiveCruise | Keep braking at the exact release boundary | 3 |
| M07 | AdaptiveCruise | Release braking too early | 3 |
| M08 | AdaptiveCruise | Forget that emergency braking started | 1 |
| M09 | AdaptiveCruise | Forget that ordinary braking started | 2 |
| M10 | AdaptiveCruise | Never clear the braking state | 2 |
| M11 | AdaptiveCruise | Use maximum instead of minimum acceleration | 8 |
| M12 | AdaptiveCruise | Always request a full acceleration step | 1 |
| M13 | AdaptiveCruise | Divide brake pressure by actual distance | 7 |
| M14 | AdaptiveCruise | Return zero pressure during hysteresis braking | 3 |
| M15 | AdaptiveCruise | Accept non-finite speeds | 4 |
| M16 | AdaptiveCruise | Accept small negative obstacle distances | 1 |
| M17 | AdaptiveCruise | Calculate thresholds from target instead of current speed | 12 |
| M18 | AdaptiveCruise | Return a nonzero amount when holding | 5 |
| G03 | GearBox | Allow R to D while moving slowly | 2 |
| G01 | GearBox | Raise reverse-entry speed limit to 6 | 2 |
| G02 | GearBox | Allow reverse entry at exactly 5 km/h | 1 |
| G05 | GearBox | Allow unsupported P to D transition | 1 |
| G04 | GearBox | Allow D to R while moving slowly | 1 |
| G06 | GearBox | Reject R to N and allow D to N instead | 8 |
| G09 | GearBox | Silently accept a null target | 1 |
| G07 | GearBox | Reject N to D and allow N to R instead | 3 |
| G08 | GearBox | Read sensor even for same-gear requests | 4 |
| G10 | GearBox | Accept non-finite sensor speeds | 2 |
| G11 | GearBox | Accept small negative sensor speeds | 1 |
| G12 | GearBox | Change gear before rejecting an illegal transition | 14 |
| S01 | SteeringController | Increase physical limit to 500 degrees | 2 |
| S02 | SteeringController | Increase high-speed limit to 120 degrees | 6 |
| S03 | SteeringController | Apply high-speed restriction at exactly 120 km/h | 2 |
| S06 | SteeringController | Jump immediately to requested target | 24 |
| S05 | SteeringController | Move in positive direction for negative turns | 10 |
| S04 | SteeringController | Allow 61-degree movement per tick | 26 |
| S07 | SteeringController | Self-centering keeps the current angle | 2 |
| S08 | SteeringController | Keep high-speed limit even after speed falls | 18 |
| S09 | SteeringController | Clamp negative turns to zero | 10 |
| S10 | SteeringController | Accept non-finite requested angles | 3 |
| S11 | SteeringController | Accept negative speeds | 1 |
| S12 | SteeringController | Forget previous angle between ticks | 11 |
| B02 | BrakeController | Activate ABS at exactly 80 percent pressure | 2 |
| B01 | BrakeController | Increase pressure cap to 120 percent | 4 |
| S13 | SteeringController | Snap existing angle into high-speed range | 1 |
| B03 | BrakeController | Activate ABS at exactly 30 km/h | 3 |
| B05 | BrakeController | Never alternate ABS pulses | 8 |
| B04 | BrakeController | Activate ABS when only one threshold is exceeded | 6 |
| B08 | BrakeController | Do not reset ABS after ordinary braking | 2 |
| B06 | BrakeController | Use wrong high ABS pulse | 12 |
| B07 | BrakeController | Use wrong low ABS pulse | 8 |
| B10 | BrakeController | Never activate emergency warning | 4 |
| B11 | BrakeController | Permit braking in park | 2 |
| B09 | BrakeController | Do not reset ABS after emergency braking | 1 |
| B13 | BrakeController | Accept non-finite speed | 1 |
| B12 | BrakeController | Accept non-finite pressure | 1 |
| B14 | BrakeController | Use only 60 percent emergency pressure | 3 |
| B16 | BrakeController | Use maximum instead of minimum to cap pressure | 6 |
| B15 | BrakeController | Clear emergency warning on ordinary braking | 1 |
| A01 | AutoDriver | Wrong lane correction magnitude | 2 |
| A02 | AutoDriver | Steer right for a rightward deviation | 1 |
| A03 | AutoDriver | Steer left for a leftward deviation | 1 |
| A04 | AutoDriver | Wrong safe-mode brake pressure | 2 |
| A05 | AutoDriver | Report non-centered steering in safe mode | 2 |
| A06 | AutoDriver | Fail to activate safe-mode flag | 2 |
| A07 | AutoDriver | Activate safe mode during normal driving | 1 |
| A08 | AutoDriver | Report incorrect normal cruise mode | 1 |

Some GearBox defects also cause runtime errors while reaching a valid starting state. Those are genuine test failures caused by altered transition rules; the original baseline has no errors.

## AutoDriver sample failures

### A01: Wrong lane correction magnitude

Failing test: `shouldCorrectLaneDeviationInOppositeDirection(String, double, double)[1]`.

```text
right deviation requires left steering ==> expected: <-45.0> but was: <-30.0>
```

### A02: Steer right for a rightward deviation

Failing test: `shouldCorrectLaneDeviationInOppositeDirection(String, double, double)[1]`.

```text
right deviation requires left steering ==> expected: <-45.0> but was: <45.0>
```

### A03: Steer left for a leftward deviation

Failing test: `shouldCorrectLaneDeviationInOppositeDirection(String, double, double)[2]`.

```text
left deviation requires right steering ==> expected: <45.0> but was: <-45.0>
```

### A04: Wrong safe-mode brake pressure

Failing test: `shouldEnterSafeModeWhenSensorFails(FailedSensor)[1]`.

```text
safe-mode result after SPEED failure ==> expected: <DriveResult[steeringAngleDegrees=0.0, brakePressure=30.0, cruiseMode=BRAKE, warningActive=false, safeMode=true]> but was: <DriveResult[steeringAngleDegrees=0.0, brakePressure=20.0, cruiseMode=BRAKE, warningActive=false, safeMode=true]>
```

### A05: Report non-centered steering in safe mode

Failing test: `shouldEnterSafeModeWhenSensorFails(FailedSensor)[1]`.

```text
safe-mode result after SPEED failure ==> expected: <DriveResult[steeringAngleDegrees=0.0, brakePressure=30.0, cruiseMode=BRAKE, warningActive=false, safeMode=true]> but was: <DriveResult[steeringAngleDegrees=15.0, brakePressure=30.0, cruiseMode=BRAKE, warningActive=false, safeMode=true]>
```

### A06: Fail to activate safe-mode flag

Failing test: `shouldEnterSafeModeWhenSensorFails(FailedSensor)[1]`.

```text
safe-mode result after SPEED failure ==> expected: <DriveResult[steeringAngleDegrees=0.0, brakePressure=30.0, cruiseMode=BRAKE, warningActive=false, safeMode=true]> but was: <DriveResult[steeringAngleDegrees=0.0, brakePressure=30.0, cruiseMode=BRAKE, warningActive=false, safeMode=false]>
```

### A07: Activate safe mode during normal driving

Failing test: `shouldHoldSpeedWhenRoadIsClearAndTargetSpeedIsReached`.

```text
expected: <DriveResult[steeringAngleDegrees=0.0, brakePressure=0.0, cruiseMode=HOLD, warningActive=false, safeMode=false]> but was: <DriveResult[steeringAngleDegrees=0.0, brakePressure=0.0, cruiseMode=HOLD, warningActive=false, safeMode=true]>
```

### A08: Report incorrect normal cruise mode

Failing test: `shouldHoldSpeedWhenRoadIsClearAndTargetSpeedIsReached`.

```text
expected: <DriveResult[steeringAngleDegrees=0.0, brakePressure=0.0, cruiseMode=HOLD, warningActive=false, safeMode=false]> but was: <DriveResult[steeringAngleDegrees=0.0, brakePressure=0.0, cruiseMode=ACCELERATE, warningActive=false, safeMode=false]>
```

