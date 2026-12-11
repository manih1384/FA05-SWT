package edu.university.enrollment.mutation;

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

class CourseEnrollmentMutationTest {

    @Test
    void killAuditLogMutantsOnRegisterPayAndCancel() {
        // Kills void-call deletion mutants on audit() in register (L67, L72), pay (L112, L117, L121, L125), cancel (L138)
        CourseEnrollment enrollment = new CourseEnrollment(1, 1000, false);

        assertEquals(RegistrationResult.PAYMENT_REQUIRED,
                enrollment.register(new Participant("P1", 20, 0, false, false), 100));
        assertEquals(RegistrationResult.WAITLISTED,
                enrollment.register(new Participant("P2", 22, 0, false, false), 101));

        assertEquals(PaymentResult.FAILED, enrollment.pay("P1", false, 102));
        assertEquals(PaymentResult.PAID, enrollment.pay("P1", true, 103));
        assertEquals(CancelResult.CANCELLED, enrollment.cancel("P2"));
        assertEquals(CancelResult.REFUNDED, enrollment.cancel("P1"));

        List<String> log = enrollment.getAuditLog();
        assertTrue(log.contains("PAYMENT_REQUIRED:P1:950:100"));
        assertTrue(log.contains("WAITLISTED:P2"));
        assertTrue(log.contains("PAYMENT_FAILED:P1:1"));
        assertTrue(log.contains("PAYMENT_ACCEPTED:P1"));
        assertTrue(log.contains("CANCELLED:P2"));
        assertTrue(log.contains("REFUNDED:P1"));
        assertFalse(log.contains("UNLOCKED:P1")); // Kills L109 (status == LOCKED -> true) on normal payment
    }

    @Test
    void killLockedStatusCountsTowardActiveCapacity() {
        // Kills L158: record.status == Status.LOCKED replaced with false in activeEnrollmentCount()
        CourseEnrollment enrollment = new CourseEnrollment(1, 1000, false);
        enrollment.register(new Participant("P1", 20, 0, false, false), 10);
        enrollment.pay("P1", false, 11);
        enrollment.pay("P1", false, 12);
        assertEquals(PaymentResult.LOCKED, enrollment.pay("P1", false, 13));
        assertEquals(Status.LOCKED, enrollment.getStatus("P1"));

        // Seat is still held by LOCKED P1, so P2 must be WAITLISTED
        assertEquals(RegistrationResult.WAITLISTED,
                enrollment.register(new Participant("P2", 21, 0, false, false), 14));
    }

    @Test
    void killScholarshipPercentBoundaryMutantsInRegister() {
        // Kills L85 boundary mutants (< 0 -> <= 0, > 100 -> >= 100) inside validateParticipant()
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        ScholarshipParticipant zero = new ScholarshipParticipant("S0", 25, 0, false, false, 0, false);
        ScholarshipParticipant full = new ScholarshipParticipant("S100", 25, 0, false, false, 100, false);

        assertEquals(RegistrationResult.PAYMENT_REQUIRED, enrollment.register(zero, 10));
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, enrollment.register(full, 11));
        assertEquals(0, enrollment.getPayableAmount("S100"));
    }

    @Test
    void killScholarshipPrerequisiteOverrideAndGetterMutants() {
        // Kills OO mutants in ScholarshipParticipant.satisfiesCoursePrerequisite() (L26) and hasPrerequisiteWaiver() (L17)
        CourseEnrollment advanced = new CourseEnrollment(2, 1000, true);
        ScholarshipParticipant noWaiverNoPlacement =
                new ScholarshipParticipant("S_FAIL", 25, 0, false, false, 30, false);
        ScholarshipParticipant withWaiver =
                new ScholarshipParticipant("S_PASS", 25, 0, false, false, 30, true);

        assertFalse(noWaiverNoPlacement.hasPrerequisiteWaiver());
        assertTrue(withWaiver.hasPrerequisiteWaiver());
        assertEquals(RegistrationResult.REJECTED, advanced.register(noWaiverNoPlacement, 10));
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, advanced.register(withWaiver, 11));
    }

    @Test
    void killUnknownParticipantLookupAndEmptyWaitlistPromotionMutants() {
        // Kills L168, L173, L179, L184 null-check mutants and L144 empty-waitlist loop mutant
        CourseEnrollment enrollment = new CourseEnrollment(1, 1000, false);

        assertNull(enrollment.getStatus("UNKNOWN"));
        assertEquals(0, enrollment.getFailedAttempts("UNKNOWN"));
        assertEquals(0, enrollment.getLockedUntil("UNKNOWN"));
        assertThrows(IllegalArgumentException.class, () -> enrollment.getPayableAmount("UNKNOWN"));

        // Enroll and refund with an empty waitlist -> kills L144 while(!waitlist.isEmpty()) -> true
        enrollment.register(new Participant("P1", 20, 0, false, false), 10);
        assertEquals(PaymentResult.PAID, enrollment.pay("P1", true, 11));
        assertEquals(CancelResult.REFUNDED, enrollment.cancel("P1"));
        assertTrue(enrollment.getWaitlistSnapshot().isEmpty());
    }
}
