package edu.university.enrollment.blackbox;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.CancelResult;
import edu.university.enrollment.CourseEnrollment.PaymentResult;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.CourseEnrollment.Status;
import edu.university.enrollment.Participant;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CourseEnrollmentFsmTest {

    // --- Illegal transitions across states ---

    @Test
    void illegalPayTransitionsInNonPayableStates() {
        CourseEnrollment enrollment = new CourseEnrollment(1, 1000, false);

        // NEW (unknown) -> pay
        assertEquals(PaymentResult.NOT_PAYABLE, enrollment.pay("UNKNOWN", true, 10));

        // REJECTED -> pay
        enrollment.register(new Participant("R1", 10, 0, false, false), 10);
        assertEquals(PaymentResult.NOT_PAYABLE, enrollment.pay("R1", true, 11));

        // Fill seat with P1, waitlist P2 -> pay on WAITLISTED
        enrollment.register(new Participant("P1", 20, 0, false, false), 12);
        enrollment.register(new Participant("P2", 20, 0, false, false), 13);
        assertEquals(PaymentResult.NOT_PAYABLE, enrollment.pay("P2", true, 14));

        // ENROLLED -> pay
        assertEquals(PaymentResult.PAID, enrollment.pay("P1", true, 15));
        assertEquals(PaymentResult.NOT_PAYABLE, enrollment.pay("P1", true, 16));

        // CANCELLED -> pay
        assertEquals(CancelResult.REFUNDED, enrollment.cancel("P1"));
        assertEquals(PaymentResult.NOT_PAYABLE, enrollment.pay("P1", true, 17));
    }

    @Test
    void illegalCancelTransitionsInNonCancellableStates() {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);

        // NEW -> cancel
        assertEquals(CancelResult.NOT_CANCELLABLE, enrollment.cancel("UNKNOWN"));

        // REJECTED -> cancel
        enrollment.register(new Participant("R1", 10, 0, false, false), 10);
        assertEquals(CancelResult.NOT_CANCELLABLE, enrollment.cancel("R1"));

        // LOCKED -> cancel
        enrollment.register(new Participant("P1", 20, 0, false, false), 10);
        enrollment.pay("P1", false, 11);
        enrollment.pay("P1", false, 12);
        enrollment.pay("P1", false, 13);
        assertEquals(Status.LOCKED, enrollment.getStatus("P1"));
        assertEquals(CancelResult.NOT_CANCELLABLE, enrollment.cancel("P1"));

        // CANCELLED -> cancel
        enrollment.register(new Participant("P2", 20, 0, false, false), 14);
        assertEquals(CancelResult.CANCELLED, enrollment.cancel("P2"));
        assertEquals(CancelResult.NOT_CANCELLABLE, enrollment.cancel("P2"));
    }

    @Test
    void cancelPendingPaymentDoesNotPromoteWaitlist() {
        CourseEnrollment enrollment = new CourseEnrollment(1, 1000, false);
        enrollment.register(new Participant("P1", 20, 0, false, false), 10);
        enrollment.register(new Participant("P2", 20, 0, false, false), 11);

        assertEquals(CancelResult.CANCELLED, enrollment.cancel("P1"));
        assertEquals(Status.CANCELLED, enrollment.getStatus("P1"));
        assertEquals(Status.WAITLISTED, enrollment.getStatus("P2"));
        assertEquals(List.of("P2"), enrollment.getWaitlistSnapshot());
    }

    @Test
    void duplicateRegisterInActiveAndTerminalStatesReturnsAlreadyProcessed() {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        Participant valid = new Participant("P1", 20, 0, false, false);
        Participant invalid = new Participant("R1", 10, 0, false, false);

        enrollment.register(valid, 10);
        enrollment.register(invalid, 10);
        assertEquals(RegistrationResult.ALREADY_PROCESSED, enrollment.register(valid, 11));
        assertEquals(RegistrationResult.ALREADY_PROCESSED, enrollment.register(invalid, 11));
    }

    // --- 3 Critical Transition-Pairs ---

    @Test
    void transitionPair1_PendingToLockedThenUnlockAndPay() {
        // TP1: PENDING_PAYMENT --[3x pay(false)]--> LOCKED --[pay(true, t >= lockedUntil)]--> ENROLLED
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        enrollment.register(new Participant("P1", 22, 0, false, false), 100);

        assertEquals(PaymentResult.FAILED, enrollment.pay("P1", false, 101));
        assertEquals(1, enrollment.getFailedAttempts("P1"));
        assertEquals(PaymentResult.FAILED, enrollment.pay("P1", false, 102));
        assertEquals(2, enrollment.getFailedAttempts("P1"));
        assertEquals(PaymentResult.LOCKED, enrollment.pay("P1", false, 103));
        assertEquals(Status.LOCKED, enrollment.getStatus("P1"));
        assertEquals(118, enrollment.getLockedUntil("P1"));

        // Still locked at 117
        assertEquals(PaymentResult.LOCKED, enrollment.pay("P1", true, 117));
        assertEquals(Status.LOCKED, enrollment.getStatus("P1"));

        // Unlocks and enrolls at 118
        assertEquals(PaymentResult.PAID, enrollment.pay("P1", true, 118));
        assertEquals(Status.ENROLLED, enrollment.getStatus("P1"));
        assertEquals(0, enrollment.getFailedAttempts("P1"));
        assertTrue(enrollment.getAuditLog().contains("UNLOCKED:P1"));
        assertTrue(enrollment.getAuditLog().contains("PAYMENT_ACCEPTED:P1"));
    }

    @Test
    void transitionPair2_LockedUnlocksThenFailedPaymentRelocksImmediately() {
        // TP2: LOCKED --[t >= lockedUntil]--> PENDING_PAYMENT --[pay(false)]--> LOCKED (new lockedUntil)
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        enrollment.register(new Participant("P1", 22, 0, false, false), 100);

        enrollment.pay("P1", false, 101);
        enrollment.pay("P1", false, 102);
        assertEquals(PaymentResult.LOCKED, enrollment.pay("P1", false, 103)); // lockedUntil = 118

        // At 118, unlocks then fails again -> failedAttempts becomes 4 (>= 3), immediately re-locked until 133
        assertEquals(PaymentResult.LOCKED, enrollment.pay("P1", false, 118));
        assertEquals(Status.LOCKED, enrollment.getStatus("P1"));
        assertEquals(4, enrollment.getFailedAttempts("P1"));
        assertEquals(133, enrollment.getLockedUntil("P1"));
        assertTrue(enrollment.getAuditLog().contains("UNLOCKED:P1"));
        assertTrue(enrollment.getAuditLog().contains("LOCKED:P1:133"));
    }

    @Test
    void transitionPair3_RefundSkipsCancelledWaitlistedAndPromotesNextToPay() {
        // TP3: WAITLISTED(P2) --[cancel]--> CANCELLED; ENROLLED(P1) --[cancel/REFUNDED]--> promotes P3 -> pay -> ENROLLED
        CourseEnrollment enrollment = new CourseEnrollment(1, 1000, false);
        enrollment.register(new Participant("P1", 22, 0, false, false), 100);
        assertEquals(PaymentResult.PAID, enrollment.pay("P1", true, 101));

        assertEquals(RegistrationResult.WAITLISTED,
                enrollment.register(new Participant("P2", 23, 0, false, false), 102));
        assertEquals(RegistrationResult.WAITLISTED,
                enrollment.register(new Participant("P3", 24, 0, false, false), 103));

        // P2 cancels from waitlist
        assertEquals(CancelResult.CANCELLED, enrollment.cancel("P2"));
        assertEquals(Status.CANCELLED, enrollment.getStatus("P2"));

        // P1 cancels (REFUNDED) -> P3 must be promoted, not P2
        assertEquals(CancelResult.REFUNDED, enrollment.cancel("P1"));
        assertEquals(Status.PENDING_PAYMENT, enrollment.getStatus("P3"));
        assertTrue(enrollment.getAuditLog().contains("PROMOTED:P3"));

        // Promoted P3 completes payment
        assertEquals(PaymentResult.PAID, enrollment.pay("P3", true, 105));
        assertEquals(Status.ENROLLED, enrollment.getStatus("P3"));
    }
}
