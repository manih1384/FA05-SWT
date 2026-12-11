package edu.university.enrollment.blackbox;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.PaymentResult;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.CourseEnrollment.Status;
import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class CourseEnrollmentEpBvaTest {

    // --- Constructor: capacity & basePrice ---

    @ParameterizedTest
    @ValueSource(ints = {-5, 0})
    void constructorInvalidCapacityThrows(int capacity) {
        assertThrows(IllegalArgumentException.class, () -> new CourseEnrollment(capacity, 1000, false));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void constructorValidCapacityBoundaries(int capacity) {
        CourseEnrollment enrollment = new CourseEnrollment(capacity, 1000, false);
        assertEquals(capacity, enrollment.getCapacity());
    }

    @ParameterizedTest
    @ValueSource(longs = {-100, -1})
    void constructorInvalidBasePriceThrows(long basePrice) {
        assertThrows(IllegalArgumentException.class, () -> new CourseEnrollment(1, basePrice, false));
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 1, 1000})
    void constructorValidBasePriceBoundaries(long basePrice) {
        CourseEnrollment enrollment = new CourseEnrollment(1, basePrice, false);
        Participant p = new Participant("P1", 20, 0, false, false);
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, enrollment.register(p, 10));
        assertTrue(enrollment.getPayableAmount("P1") >= 0);
    }

    // --- Null & ID partitions ---

    @Test
    void nullInputsThrowNullPointerException() {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        assertThrows(NullPointerException.class, () -> new Participant(null, 20, 0, false, false));
        assertThrows(NullPointerException.class, () -> enrollment.register(null, 10));
        assertThrows(NullPointerException.class, () -> enrollment.calculatePayableAmount(null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\t\n"})
    void blankIdIsRejected(String id) {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant(id, 20, 0, false, false);
        assertEquals(RegistrationResult.REJECTED, enrollment.register(p, 10));
        assertTrue(enrollment.getAuditLog().contains("REJECTED::EMPTY_ID"));
    }

    @Test
    void validTrimmedIdIsAccepted() {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant("  A  ", 20, 0, false, false);
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, enrollment.register(p, 10));
        assertEquals(Status.PENDING_PAYMENT, enrollment.getStatus("A"));
    }

    // --- Age EP & BVA (15, 16, 17, 29, 30, 31, 99, 100, 101) ---

    @ParameterizedTest
    @ValueSource(ints = {15, 101})
    void ageOutOfRangeIsRejected(int age) {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant("P" + age, age, 0, false, false);
        assertEquals(RegistrationResult.REJECTED, enrollment.register(p, 10));
        assertEquals(Status.REJECTED, enrollment.getStatus("P" + age));
    }

    @ParameterizedTest
    @ValueSource(ints = {16, 17, 99, 100})
    void ageValidBoundariesAreAccepted(int age) {
        CourseEnrollment enrollment = new CourseEnrollment(5, 1000, false);
        Participant p = new Participant("P" + age, age, 0, false, false);
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, enrollment.register(p, 10));
        assertEquals(Status.PENDING_PAYMENT, enrollment.getStatus("P" + age));
    }

    @ParameterizedTest
    @CsvSource({
            "29, 750",  // B-1: 15% + 10% loyalty = 25%
            "30, 750",  // B:   15% + 10% loyalty = 25%
            "31, 850"   // B+1: 15% only (no loyalty)
    })
    void loyaltyAgeBoundaryForRegularParticipant(int age, long expectedAmount) {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant("P1", age, 1, false, true);
        assertEquals(expectedAmount, enrollment.calculatePayableAmount(p));
    }

    // --- Completed courses EP & BVA (-1, 0, 1) ---

    @Test
    void negativeCompletedCoursesIsRejected() {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant("P1", 20, -1, false, true);
        assertEquals(RegistrationResult.REJECTED, enrollment.register(p, 10));
        assertTrue(enrollment.getAuditLog().contains("REJECTED:P1:INVALID_HISTORY"));
    }

    @ParameterizedTest
    @CsvSource({
            "0, 950",   // 5% base discount, no loyalty
            "1, 750"    // 15% base discount + 10% loyalty
    })
    void completedCoursesValidBoundaries(int completedCourses, long expectedAmount) {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant("P1", 25, completedCourses, false, true);
        assertEquals(expectedAmount, enrollment.calculatePayableAmount(p));
    }

    // --- Blacklisted & Prerequisites (dependent on advancedCourse & ScholarshipParticipant) ---

    @Test
    void blacklistedParticipantIsRejected() {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant("P1", 25, 1, true, true);
        assertEquals(RegistrationResult.REJECTED, enrollment.register(p, 10));
        assertTrue(enrollment.getAuditLog().contains("REJECTED:P1:BLACKLISTED"));
    }

    @ParameterizedTest
    @CsvSource({
            "false, false, false, false, PAYMENT_REQUIRED", // basic course, no placement needed
            "true,  false, false, false, REJECTED",         // advanced, regular, no placement
            "true,  true,  false, false, PAYMENT_REQUIRED", // advanced, regular, passed placement
            "true,  false, true,  false, REJECTED",         // advanced, scholarship, no placement, no waiver
            "true,  false, true,  true,  PAYMENT_REQUIRED"  // advanced, scholarship, waiver overrides placement
    })
    void prerequisiteDependentPartitions(boolean advanced, boolean passedPlacement,
                                       boolean isScholarship, boolean waiver,
                                       RegistrationResult expected) {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, advanced);
        Participant p = isScholarship
                ? new ScholarshipParticipant("P1", 25, 0, false, passedPlacement, 20, waiver)
                : new Participant("P1", 25, 0, false, passedPlacement);
        assertEquals(expected, enrollment.register(p, 10));
    }

    // --- Scholarship percent EP & BVA (-1, 0, 1, 99, 100, 101) & dependent discount caps ---

    @ParameterizedTest
    @ValueSource(ints = {-1, 101})
    void scholarshipPercentOutOfRangeIsRejected(int percent) {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        ScholarshipParticipant s = new ScholarshipParticipant("S1", 25, 0, false, false, percent, false);
        assertEquals(RegistrationResult.REJECTED, enrollment.register(s, 10));
        assertTrue(enrollment.getAuditLog().contains("REJECTED:S1:INVALID_SCHOLARSHIP"));
    }

    @ParameterizedTest
    @CsvSource({
            "0,   0,  false, 950",  // max(5, 0) = 5%
            "0,   1,  false, 950",  // max(5, 1) = 5%
            "1,   10, false, 850",  // max(15, 10) = 15% (super wins)
            "1,   50, true,  400",  // max(15, 50) + 10 loyalty = 60%
            "0,   99, false, 10",   // 99% scholarship
            "0,  100, false, 0",    // 100% scholarship
            "1,   95, true,  0"     // 95% + 10% loyalty capped at 100%
    })
    void scholarshipDependentDiscountBoundaries(int completed, int scholarshipPercent,
                                                boolean passedPlacement, long expectedAmount) {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        ScholarshipParticipant s = new ScholarshipParticipant(
                "S1", 35, completed, false, passedPlacement, scholarshipPercent, false);
        assertEquals(expectedAmount, enrollment.calculatePayableAmount(s));
    }

    // --- Capacity & Lock timeout boundaries ---

    @Test
    void capacityBoundaryMovesNextParticipantToWaitlist() {
        CourseEnrollment enrollment = new CourseEnrollment(1, 1000, false);
        assertEquals(RegistrationResult.PAYMENT_REQUIRED,
                enrollment.register(new Participant("P1", 20, 0, false, false), 10));
        assertEquals(RegistrationResult.WAITLISTED,
                enrollment.register(new Participant("P2", 20, 0, false, false), 11));
    }

    @Test
    void lockTimeoutBoundariesBeforeAtAndAfterUnlock() {
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        enrollment.register(new Participant("P1", 20, 0, false, false), 100);
        assertEquals(PaymentResult.FAILED, enrollment.pay("P1", false, 101));
        assertEquals(PaymentResult.FAILED, enrollment.pay("P1", false, 102));
        assertEquals(PaymentResult.LOCKED, enrollment.pay("P1", false, 103)); // lockedUntil = 118

        assertEquals(PaymentResult.LOCKED, enrollment.pay("P1", true, 117));   // B-1
        assertEquals(PaymentResult.PAID, enrollment.pay("P1", true, 118));     // B
    }
}
