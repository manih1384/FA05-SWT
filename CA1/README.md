# F05-CA1: Autonomous Vehicle Project

Java 26 / Maven / JUnit 5 submission for all three assignment parts:

1. Unit tests for `AdaptiveCruise`, `GearBox`, `SteeringController`, and `BrakeController`.
2. Review and refactoring of the supplied `AutoDriverTest` scenarios.
3. Parameterized tests using all five required source annotations on distinct production methods.

## Build and run tests

Install Eclipse Temurin **JDK 26**. Confirm `java -version` and `javac -version` report 26.
The Maven wrapper is included; a separate Maven installation is unnecessary.
The first run needs Internet access to download Maven and project dependencies.

Windows PowerShell, from this directory:

```powershell
.\mvnw.cmd -version
.\mvnw.cmd test
```

Compile, test, and package the project:

```powershell
.\mvnw.cmd verify
```

Run one test class:

```powershell
.\mvnw.cmd "-Dtest=AutoDriverTest" test
```

On Linux/macOS, use `./mvnw test` or `./mvnw verify` instead.
If execution permission is missing, use `sh mvnw test`.

The complete suite has **127 passing test executions**, including parameterized invocations:

| Test class | Executions |
|---|---:|
| AdaptiveCruiseTest | 38 |
| GearBoxTest | 32 |
| SteeringControllerTest | 32 |
| BrakeControllerTest | 20 |
| AutoDriverTest | 5 |
| Total | 127 |

Expect `Failures: 0, Errors: 0, Skipped: 0` and `BUILD SUCCESS`.
JUnit XML and text reports are generated under `target/surefire-reports/`.
`target/` is excluded from version control.

In VS Code, open this directory and use **Java: Configure Java Runtime** to check the project JDK.
Tests can also be run from the Testing panel or the terminal commands above.

## Assignment evidence

- [Test design, AutoDriver review, and all five parameter-source examples](docs/TESTING.md)
- [Selected defect-detection experiments](docs/MUTATION-TESTING.md)
- [Repository upload and submission instructions](docs/SUBMISSION.md)

Production code is the supplied implementation; the assignment work is in the tests and documentation.
The original code base is [UT-SWT/F05-CA1](https://github.com/UT-SWT/F05-CA1).

## Architecture

The project architecture is divided into three main packages:

- `sensor`: Defines interfaces for speed, obstacle distance, and lane deviation sensors. `SensorSnapshot` stores real-time sensor readings at a specific moment and can report sensor failures.
- `core`: Contains the main vehicle control logic.
- `exception`: Defines exceptions related to invalid gear shifts and sensor failures.

`AutoDriver` acts as the main coordinator. It reads sensor data, manages steering, adaptive cruise control, and braking, and switches to a safe mode in case of sensor failure.

## Class Logic

- **`GearBox`**: Implements a state machine for the `P`, `R`, `N`, and `D` gear positions. Gear transitions depend on the vehicle's current speed, and invalid transitions throw exceptions.
- **`SteeringController`**: Caps the requested target at `±450°`, or `±90°` above `120 km/h`, and moves toward it by at most `60°` per tick. An existing angle outside the high-speed range returns gradually. It also supports automatic steering centering.
- **`BrakeController`**: Manages brake pressure, caps it at `100%`, simulates ABS using alternating `60%` and `90%` pressure pulses, and supports emergency braking.
- **`AdaptiveCruise`**: Calculates the safe following distance as half the vehicle's speed in km/h, expressed in meters. Depending on the distance to the vehicle ahead, it gradually accelerates, maintains speed, brakes, or applies emergency braking. Hysteresis prevents rapid switching between acceleration and braking.
- **`AutoDriver`**: Corrects lane deviations greater than `0.5 meters` through steering adjustments. In case of sensor failure, it centers the steering wheel and applies gentle braking.
