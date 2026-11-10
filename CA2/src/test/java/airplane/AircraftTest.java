package airplane;

import airplane.components.Engine;
import airplane.components.FuelSystem;
import airplane.components.LandingGear;
import airplane.components.NavigationSystem;
import airplane.exceptions.FlightException;
import airplane.models.FlightStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.*;

class AircraftTest {

    private Engine engine;
    private FuelSystem fuelSystem;
    private LandingGear landingGear;
    private NavigationSystem navigationSystem;
    private Aircraft aircraft;

    @BeforeEach
    void setUp() {
        // Fresh Fixture pattern: isolate tests using clean mock instances
        engine = mock(Engine.class);
        fuelSystem = mock(FuelSystem.class);
        landingGear = mock(LandingGear.class);
        navigationSystem = mock(NavigationSystem.class);

        // Constructor Dependency Injection for modularity and testability
        aircraft = new Aircraft(engine, fuelSystem, landingGear, navigationSystem);
    }

    @Test
    @DisplayName("1. prepareForTakeoff() succeeds and sets READY status when all components are operational")
    void shouldSuccessfullyPrepareForTakeoffWhenAllComponentsReady() {
        // Arrange (Setup) - Test Stub: provide canned indirect inputs
        when(engine.isOperational()).thenReturn(true);
        when(fuelSystem.hasEnoughFuel()).thenReturn(true);
        when(navigationSystem.isRouteAvailable()).thenReturn(true);

        // Act (Exercise) - Exercise the SUT
        aircraft.prepareForTakeoff();

        // Assert (Verify) - State verification and Behavior verification
        assertEquals(FlightStatus.READY, aircraft.getStatus());
        verify(engine, times(1)).isOperational();
        verify(fuelSystem, times(1)).hasEnoughFuel();
        verify(navigationSystem, times(1)).isRouteAvailable();
    }

    @Test
    @DisplayName("2. takeOff() starts engine, retracts gear, and transitions status to IN_FLIGHT")
    void shouldStartEngineAndRetractGearOnTakeoff() {
        // Arrange - prepare aircraft for takeoff
        when(engine.isOperational()).thenReturn(true);
        when(fuelSystem.hasEnoughFuel()).thenReturn(true);
        when(navigationSystem.isRouteAvailable()).thenReturn(true);
        aircraft.prepareForTakeoff();

        // Act - take off
        aircraft.takeOff();

        // Assert - Mock Object behavior verification of indirect outputs
        assertEquals(FlightStatus.IN_FLIGHT, aircraft.getStatus());
        verify(engine, times(1)).start();
        verify(landingGear, times(1)).retract();
    }

    @Test
    @DisplayName("3. cruise() consumes requested fuel amount and keeps aircraft IN_FLIGHT")
    void shouldConsumeFuelDuringNormalCruise() {
        // Arrange - put aircraft in flight
        when(engine.isOperational()).thenReturn(true);
        when(fuelSystem.hasEnoughFuel()).thenReturn(true);
        when(navigationSystem.isRouteAvailable()).thenReturn(true);
        aircraft.prepareForTakeoff();
        aircraft.takeOff();

        // Act - cruise consuming fuel
        aircraft.cruise(50.0);

        // Assert - verify fuel consumption using Argument Matcher anyDouble()
        assertEquals(FlightStatus.IN_FLIGHT, aircraft.getStatus());
        verify(fuelSystem, times(1)).consumeFuel(anyDouble());
        verify(fuelSystem, times(1)).consumeFuel(50.0);
    }

    @Test
    @DisplayName("4. land() deploys landing gear and stops engine, setting status to LANDED")
    void shouldDeployGearAndStopEngineOnNormalLanding() {
        // Arrange - put aircraft in flight
        when(engine.isOperational()).thenReturn(true);
        when(fuelSystem.hasEnoughFuel()).thenReturn(true);
        when(navigationSystem.isRouteAvailable()).thenReturn(true);
        aircraft.prepareForTakeoff();
        aircraft.takeOff();

        // Explicitly stub void methods using doNothing()
        doNothing().when(landingGear).deploy();
        doNothing().when(engine).stop();

        // Act - normal landing
        aircraft.land();

        // Assert - verify landing actions were executed exactly once
        assertEquals(FlightStatus.LANDED, aircraft.getStatus());
        verify(landingGear, times(1)).deploy();
        verify(engine, times(1)).stop();
    }

    @Test
    @DisplayName("5. cruise() executes emergency landing and throws FlightException when fuel consumption fails")
    void shouldTriggerEmergencyLandingAndThrowWhenFuelConsumptionFails() {
        // Arrange - put aircraft in flight
        when(engine.isOperational()).thenReturn(true);
        when(fuelSystem.hasEnoughFuel()).thenReturn(true);
        when(navigationSystem.isRouteAvailable()).thenReturn(true);
        aircraft.prepareForTakeoff();
        aircraft.takeOff();

        // Saboteur pattern: inject failure via thenThrow to test error-handling paths
        doThrow(new RuntimeException("Fuel pump pressure failure"))
                .when(fuelSystem).consumeFuel(anyDouble());

        // Act & Assert - verify exception thrown and emergency landing executed
        FlightException exception = assertThrows(
                FlightException.class,
                () -> aircraft.cruise(30.0)
        );

        assertTrue(exception.getMessage().contains("A problem occurred while consuming fuel."));
        assertEquals(FlightStatus.LANDED, aircraft.getStatus());
        verify(landingGear, times(1)).deploy();
        verify(engine, times(1)).stop();
    }

    @Test
    @DisplayName("6. takeOff() sets status to ABORTED and throws FlightException when engine start fails")
    void shouldAbortTakeoffWhenEngineStartThrowsException() {
        // Arrange - prepare aircraft for takeoff
        when(engine.isOperational()).thenReturn(true);
        when(fuelSystem.hasEnoughFuel()).thenReturn(true);
        when(navigationSystem.isRouteAvailable()).thenReturn(true);
        aircraft.prepareForTakeoff();

        // Saboteur: inject engine startup failure
        doThrow(new RuntimeException("Ignition coil failure"))
                .when(engine).start();

        // Act & Assert - verify takeoff aborted and gear never retracted
        FlightException exception = assertThrows(
                FlightException.class,
                () -> aircraft.takeOff()
        );

        assertEquals("Takeoff failed.", exception.getMessage());
        assertEquals(FlightStatus.ABORTED, aircraft.getStatus());
        verify(engine, times(1)).start();
        verify(landingGear, times(0)).retract();
    }

    @Test
    @DisplayName("7. cruise() triggers emergency landing immediately if engine becomes inoperable")
    void shouldPerformEmergencyLandingWhenEngineFailsDuringCruise() {
        // Arrange - put aircraft in flight
        when(engine.isOperational()).thenReturn(true);
        when(fuelSystem.hasEnoughFuel()).thenReturn(true);
        when(navigationSystem.isRouteAvailable()).thenReturn(true);
        aircraft.prepareForTakeoff();
        aircraft.takeOff();

        // Stub engine failure during cruise
        when(engine.isOperational()).thenReturn(false);

        // Act - cruise with failed engine
        aircraft.cruise(25.0);

        // Assert - emergency land executed without consuming additional fuel
        assertEquals(FlightStatus.LANDED, aircraft.getStatus());
        verify(landingGear, times(1)).deploy();
        verify(engine, times(1)).stop();
        verify(fuelSystem, times(0)).consumeFuel(anyDouble());
    }

    @Test
    @DisplayName("8. reset() clears interactions and stubbings, returning mock to unconfigured state")
    void shouldAllowResettingMockToClearInteractionsAndStubbings() {
        // Arrange - configure engine mock to return true
        when(engine.isOperational()).thenReturn(true);
        assertTrue(engine.isOperational());
        verify(engine, times(1)).isOperational();

        // Reset the engine mock: clears all stubbings and interaction history
        reset(engine);

        // Assert - unconfigured mock now returns default boolean (false)
        assertFalse(engine.isOperational());

        // Exercising aircraft with the reset mock fails pre-flight check
        when(fuelSystem.hasEnoughFuel()).thenReturn(true);
        when(navigationSystem.isRouteAvailable()).thenReturn(true);

        FlightException exception = assertThrows(
                FlightException.class,
                () -> aircraft.prepareForTakeoff()
        );

        assertTrue(exception.getMessage().contains("engine is not operational"));
        assertEquals(FlightStatus.GROUNDED, aircraft.getStatus());
        verify(engine, times(0)).start();
    }

    @Test
    @DisplayName("9. prepareForTakeoff() rejects preparation when route is unavailable, and demonstrates any()")
    @SuppressWarnings("unchecked")
    void shouldRejectTakeoffPreparationWhenRouteUnavailableAndDemonstrateAnyMatcher() {
        // Arrange - route unavailable
        when(engine.isOperational()).thenReturn(true);
        when(fuelSystem.hasEnoughFuel()).thenReturn(true);
        when(navigationSystem.isRouteAvailable()).thenReturn(false);

        // Explicit demonstration of generic any() matcher on a mock collaborator
        List<String> auditLogMock = mock(List.class);
        when(auditLogMock.add(any())).thenReturn(true);
        auditLogMock.add("Pre-flight check: Route unavailable");
        verify(auditLogMock, times(1)).add(any(String.class));

        // Act & Assert
        FlightException exception = assertThrows(
                FlightException.class,
                () -> aircraft.prepareForTakeoff()
        );

        assertTrue(exception.getMessage().contains("route is unavailable"));
        assertEquals(FlightStatus.GROUNDED, aircraft.getStatus());
    }

    @Test
    @DisplayName("10. takeOff() without preparation throws FlightException and does not interact with DOCs")
    void shouldThrowExceptionWhenTakeOffCalledWithoutPreparation() {
        // Act & Assert - calling takeOff while GROUNDED is illegal
        FlightException exception = assertThrows(
                FlightException.class,
                () -> aircraft.takeOff()
        );

        assertTrue(exception.getMessage().contains("Operation is not allowed while aircraft status is GROUNDED."));
        assertEquals(FlightStatus.GROUNDED, aircraft.getStatus());

        // Verify no interactions occurred on any depended-on components
        verifyNoInteractions(engine, fuelSystem, landingGear, navigationSystem);
    }
}
