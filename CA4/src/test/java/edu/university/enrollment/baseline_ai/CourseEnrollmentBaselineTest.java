package edu.university.enrollment.baseline_ai;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.CancelResult;
import edu.university.enrollment.CourseEnrollment.PaymentResult;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.CourseEnrollment.Status;
import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CourseEnrollmentBaselineTest {

    @Test
    void constructorRejectsInvalidArguments() {
        assertThrows(IllegalArgumentException.class, () -> new CourseEnrollment(0, 1000, false));
        assertThrows(IllegalArgumentException.class, () -> new CourseEnrollment(5, -1, false));
    }

    @Test
    void registerValidParticipantRequiresPayment() {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant("P1", 20, 0, false, false);

        assertEquals(RegistrationResult.PAYMENT_REQUIRED, enrollment.register(p, 100));
        assertEquals(Status.PENDING_PAYMENT, enrollment.getStatus("P1"));
        assertEquals(950, enrollment.getPayableAmount("P1"));
    }

    @Test
    void registerDuplicateParticipantReturnsAlreadyProcessed() {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant("P1", 22, 1, false, true);

        assertEquals(RegistrationResult.PAYMENT_REQUIRED, enrollment.register(p, 100));
        assertEquals(RegistrationResult.ALREADY_PROCESSED, enrollment.register(p, 101));
    }

    @Test
    void registerInvalidParticipantsAreRejected() {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, true);

        Participant underage = new Participant("P1", 15, 0, false, true);
        Participant blacklisted = new Participant("P2", 22, 1, true, true);
        Participant missingPrereq = new Participant("P3", 22, 1, false, false);

        assertEquals(RegistrationResult.REJECTED, enrollment.register(underage, 100));
        assertEquals(Status.REJECTED, enrollment.getStatus("P1"));
        assertEquals(RegistrationResult.REJECTED, enrollment.register(blacklisted, 100));
        assertEquals(RegistrationResult.REJECTED, enrollment.register(missingPrereq, 100));
    }

    @Test
    void loyaltyDiscountAppliedForEligibleRegularParticipant() {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant("P1", 30, 2, false, true);

        assertEquals(RegistrationResult.PAYMENT_REQUIRED, enrollment.register(p, 100));
        assertEquals(750, enrollment.getPayableAmount("P1")); // 15% base + 10% loyalty
    }

    @Test
    void scholarshipParticipantAppliesDiscountAndWaiver() {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, true);
        ScholarshipParticipant s1 = new ScholarshipParticipant("S1", 35, 1, false, true, 50, false);
        ScholarshipParticipant s2 = new ScholarshipParticipant("S2", 25, 0, false, false, 40, true);

        assertEquals(RegistrationResult.PAYMENT_REQUIRED, enrollment.register(s1, 100));
        assertEquals(400, enrollment.getPayableAmount("S1")); // 50% scholarship + 10% loyalty

        assertEquals(RegistrationResult.PAYMENT_REQUIRED, enrollment.register(s2, 100));
        assertEquals(600, enrollment.getPayableAmount("S2")); // prerequisite waived, 40% scholarship
    }

    @Test
    void successfulPaymentEnrollsParticipant() {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        enrollment.register(new Participant("P1", 21, 0, false, false), 100);

        assertEquals(PaymentResult.PAID, enrollment.pay("P1", true, 105));
        assertEquals(Status.ENROLLED, enrollment.getStatus("P1"));
        assertEquals(0, enrollment.getFailedAttempts("P1"));
    }

    @Test
    void threeFailedPaymentsLockAndUnlockAfterDuration() {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        enrollment.register(new Participant("P1", 21, 0, false, false), 100);

        assertEquals(PaymentResult.FAILED, enrollment.pay("P1", false, 101));
        assertEquals(PaymentResult.FAILED, enrollment.pay("P1", false, 102));
        assertEquals(PaymentResult.LOCKED, enrollment.pay("P1", false, 103));
        assertEquals(Status.LOCKED, enrollment.getStatus("P1"));
        assertEquals(118, enrollment.getLockedUntil("P1"));

        assertEquals(PaymentResult.LOCKED, enrollment.pay("P1", true, 117));
        assertEquals(PaymentResult.PAID, enrollment.pay("P1", true, 118));
        assertEquals(Status.ENROLLED, enrollment.getStatus("P1"));
        assertEquals(0, enrollment.getFailedAttempts("P1"));
    }

    @Test
    void payInNonPayableStatesReturnsNotPayable() {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        assertEquals(PaymentResult.NOT_PAYABLE, enrollment.pay("UNKNOWN", true, 100));

        enrollment.register(new Participant("P1", 21, 0, false, false), 100);
        enrollment.pay("P1", true, 105);
        assertEquals(PaymentResult.NOT_PAYABLE, enrollment.pay("P1", true, 110));
    }

    @Test
    void capacityFullWaitlistsAndRefundedCancellationPromotesNext() {
        CourseEnrollment enrollment = new CourseEnrollment(1, 1000, false);
        enrollment.register(new Participant("P1", 21, 0, false, false), 100);
        assertEquals(PaymentResult.PAID, enrollment.pay("P1", true, 101));

        assertEquals(RegistrationResult.WAITLISTED,
                enrollment.register(new Participant("P2", 22, 0, false, false), 102));
        assertEquals(Status.WAITLISTED, enrollment.getStatus("P2"));
        assertEquals(List.of("P2"), enrollment.getWaitlistSnapshot());

        assertEquals(CancelResult.REFUNDED, enrollment.cancel("P1"));
        assertEquals(Status.CANCELLED, enrollment.getStatus("P1"));
        assertEquals(Status.PENDING_PAYMENT, enrollment.getStatus("P2"));
        assertTrue(enrollment.getWaitlistSnapshot().isEmpty());
    }

    @Test
    void cancelPendingWaitlistedAndNonCancellable() {
        CourseEnrollment enrollment = new CourseEnrollment(1, 1000, false);
        enrollment.register(new Participant("P1", 21, 0, false, false), 100);
        enrollment.register(new Participant("P2", 22, 0, false, false), 101);

        assertEquals(CancelResult.CANCELLED, enrollment.cancel("P2"));
        assertEquals(Status.CANCELLED, enrollment.getStatus("P2"));
        assertEquals(CancelResult.CANCELLED, enrollment.cancel("P1"));
        assertEquals(CancelResult.NOT_CANCELLABLE, enrollment.cancel("P1"));
        assertEquals(CancelResult.NOT_CANCELLABLE, enrollment.cancel("UNKNOWN"));
    }
}
