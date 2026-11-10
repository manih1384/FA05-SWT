# F05-CA2: Airplane Simulator - Mockito Unit Testing

Java 17 / Maven / JUnit 5 / Mockito submission for Computer Assignment 2 (Software Testing course).

This project implements a comprehensive unit test suite for the `Aircraft` flight simulator using **Mockito** and **JUnit 5**, strictly adhering to the software testing principles taught in the lecture slides (Test Doubles, Mock vs. Stub, Fixture Management, Behavior vs. State Verification, and Design for Testability).

---

## Quick Start & Verification

### Prerequisites
- **JDK 17** (or compatible 17+ JDK).
- The Maven wrapper (`mvnw`) is included; no global Maven installation is required.

### Build and Run Tests
Run the complete test suite from the `CA/CA2` directory:

```bash
# Set JAVA_HOME if not exported
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64

# Run all unit tests
sh ./mvnw test

# Compile, test, and package JAR
sh ./mvnw verify
```

On Windows PowerShell:
```powershell
.\mvnw.cmd test
.\mvnw.cmd verify
```

Expected result:
```
[INFO] Running airplane.AircraftTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

---

## Test Suite Overview

All tests are implemented in [`src/test/java/airplane/AircraftTest.java`](src/test/java/airplane/AircraftTest.java) and target the coordinator class `Aircraft`:

| # | Test Method Name | Lifecycle / Behavior Verified | Mockito Concepts Used |
|---|---|---|---|
| 1 | `shouldSuccessfullyPrepareForTakeoffWhenAllComponentsReady` | `GROUNDED` $\to$ `READY` pre-flight validation | `mock()`, `when()`, `thenReturn()`, `verify()`, `times(1)` |
| 2 | `shouldStartEngineAndRetractGearOnTakeoff` | `READY` $\to$ `IN_FLIGHT` engine start & gear retraction | `mock()`, `when()`, `thenReturn()`, `verify()`, `times(1)` |
| 3 | `shouldConsumeFuelDuringNormalCruise` | Fuel deduction during standard cruising | `mock()`, `when()`, `thenReturn()`, `verify()`, `anyDouble()` |
| 4 | `shouldDeployGearAndStopEngineOnNormalLanding` | `IN_FLIGHT` $\to$ `LANDED` gear deploy & engine shutdown | `mock()`, `doNothing()`, `verify()`, `times(1)` |
| 5 | `shouldTriggerEmergencyLandingAndThrowWhenFuelConsumptionFails` | Saboteur: fuel failure during cruise triggers emergency landing | `mock()`, `when()`, `thenThrow()`, `doThrow()`, `verify()` |
| 6 | `shouldAbortTakeoffWhenEngineStartThrowsException` | Saboteur: engine start exception transitions status to `ABORTED` | `mock()`, `doThrow()`, `verify()`, `times(0)` |
| 7 | `shouldPerformEmergencyLandingWhenEngineFailsDuringCruise` | Engine becoming inoperable mid-flight triggers emergency landing | `mock()`, `when()`, `thenReturn()`, `verify()`, `times(0)` |
| 8 | `shouldAllowResettingMockToClearInteractionsAndStubbings` | Demonstrating mock state resetting back to default behavior | `mock()`, `when()`, `thenReturn()`, `reset()`, `verify()` |
| 9 | `shouldRejectTakeoffPreparationWhenRouteUnavailableAndDemonstrateAnyMatcher` | Route unavailable rejection & explicit generic `any()` matcher demonstration | `mock()`, `when()`, `thenReturn()`, `verify()`, `any()` |
| 10 | `shouldThrowExceptionWhenTakeOffCalledWithoutPreparation` | Calling `takeOff()` in invalid state throws without touching DOCs | `assertThrows()`, `verifyNoInteractions()` |

---

## Required Mockito Concepts Checklist

The assignment requires incorporating 9 fundamental Mockito concepts. Each is utilized as shown:

- [x] **`mock()`**: Instantiating test doubles for `Engine`, `FuelSystem`, `LandingGear`, `NavigationSystem`.
- [x] **`reset()`**: Resetting mock state, interactions, and stubbings in `shouldAllowResettingMockToClearInteractionsAndStubbings`.
- [x] **`when()`**: Defining stub conditions for queries like `when(engine.isOperational())`.
- [x] **`thenReturn()`**: Supplying canned return values (Test Stub / Responder pattern).
- [x] **`verify()`**: Verifying indirect outputs on mock objects (Behavior Verification).
- [x] **`times()`**: Verifying exact interaction counts (`times(1)`, `times(0)`).
- [x] **`any()`**: Used for flexible argument matching (both generic `any()` and primitive `anyDouble()`).
- [x] **`thenThrow()` / `doThrow()`**: Injecting exceptions to simulate system faults (Test Stub / Saboteur pattern).
- [x] **`doNothing()`**: Explicitly configuring void method behaviors on mocks before execution.

---

## Project Structure

```
CA/CA2/
├── .gitignore
├── LICENSE
├── pom.xml                                    # Build configuration with JUnit 5 and Mockito
├── mvnw / mvnw.cmd / .mvn/                    # Maven wrapper
├── SWT-05-CA2.pdf                             # Assignment specification
├── README.md                                  # Project overview and test summary
├── docs/
│   └── PRESENTATION_GUIDE.md                  # Comprehensive oral defense & theory guide
└── src/
    ├── main/java/airplane/
    │   ├── Aircraft.java                      # SUT (System Under Test)
    │   ├── components/                        # DOCs (Depended-On Components)
    │   │   ├── Engine.java
    │   │   ├── FuelSystem.java
    │   │   ├── LandingGear.java
    │   │   └── NavigationSystem.java
    │   ├── exceptions/
    │   │   └── FlightException.java
    │   └── models/
    │       └── FlightStatus.java
    └── test/java/airplane/
        └── AircraftTest.java                  # Complete unit test suite using Mockito
```

---

## Detailed Presentation & Theory Guide

For students presenting this assignment to course teaching assistants, refer to:
👉 **[`docs/PRESENTATION_GUIDE.md`](docs/PRESENTATION_GUIDE.md)**

It provides an in-depth explanation of:
1. **Course Slide Theory**: SUT vs. DOC, Test Doubles (Dummy, Stub, Spy, Mock, Fake), State vs. Behavior verification, Fresh Fixtures, and Design for Testability (DI, Controllability, Observability).
2. **Mockito API Deep Dive**: Detailed syntax, semantics, and best practices.
3. **Step-by-step Test Code Walkthrough**: Rationale behind every assertion and mock interaction.
4. **Anticipated Oral Defense Questions & Answers**: High-scoring answers to questions TAs typically ask.
