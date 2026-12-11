package edu.university.enrollment.whitebox;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CourseEnrollmentWhiteboxTest {

    // =========================================================================
    // 2.1 CFG & Edge-Pair Test Paths for validateParticipant() (// TARGET: CFG)
    // Nodes: 1(L79), 2(L80), 3(L81), 4(L82), 5(L83), 6(L84), 7(L85), 8(L88)
    // Return nodes: R1(L79), R2(L80), R3(L81), R4(L82), R5(L83), R6(L86)
    // =========================================================================

    @Test
    void cfgPath1_EmptyId_CoversTR_1_R1() {
        // Test Path: [1, R1]
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant("   ", 25, 0, false, true);
        assertEquals(RegistrationResult.REJECTED, enrollment.register(p, 10));
        assertTrue(enrollment.getAuditLog().contains("REJECTED::EMPTY_ID"));
    }

    @Test
    void cfgPath2_AgeOutOfRange_CoversTR_1_2_R2() {
        // Test Path: [1, 2, R2] (covers both age < 16 and age > 100 branches of ||)
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        Participant young = new Participant("P_YOUNG", 15, 0, false, true);
        Participant old = new Participant("P_OLD", 101, 0, false, true);

        assertEquals(RegistrationResult.REJECTED, enrollment.register(young, 10));
        assertTrue(enrollment.getAuditLog().contains("REJECTED:P_YOUNG:AGE_OUT_OF_RANGE"));

        assertEquals(RegistrationResult.REJECTED, enrollment.register(old, 11));
        assertTrue(enrollment.getAuditLog().contains("REJECTED:P_OLD:AGE_OUT_OF_RANGE"));
    }

    @Test
    void cfgPath3_Blacklisted_CoversTR_2_3_R3() {
        // Test Path: [1, 2, 3, R3] -> covers [1,2,3], [2,3,R3]
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant("P_BL", 25, 0, true, true);
        assertEquals(RegistrationResult.REJECTED, enrollment.register(p, 10));
        assertTrue(enrollment.getAuditLog().contains("REJECTED:P_BL:BLACKLISTED"));
    }

    @Test
    void cfgPath4_InvalidHistory_CoversTR_3_4_R4() {
        // Test Path: [1, 2, 3, 4, R4] -> covers [2,3,4], [3,4,R4] (missed by baseline_ai)
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant("P_HIST", 25, -1, false, true);
        assertEquals(RegistrationResult.REJECTED, enrollment.register(p, 10));
        assertTrue(enrollment.getAuditLog().contains("REJECTED:P_HIST:INVALID_HISTORY"));
    }

    @Test
    void cfgPath5_PrerequisiteFailed_CoversTR_4_5_R5() {
        // Test Path: [1, 2, 3, 4, 5, R5] -> covers [3,4,5], [4,5,R5]
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, true);
        Participant p = new Participant("P_PRE", 25, 1, false, false);
        assertEquals(RegistrationResult.REJECTED, enrollment.register(p, 10));
        assertTrue(enrollment.getAuditLog().contains("REJECTED:P_PRE:PREREQUISITE"));
    }

    @Test
    void cfgPath6_ValidRegularParticipant_CoversTR_5_6_8() {
        // Test Path: [1, 2, 3, 4, 5, 6, 8] -> covers [4,5,6], [5,6,8]
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, true);
        Participant p = new Participant("P_OK", 25, 1, false, true);
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, enrollment.register(p, 10));
    }

    @Test
    void cfgPath7_InvalidScholarshipPercent_CoversTR_6_7_R6() {
        // Test Path: [1, 2, 3, 4, 5, 6, 7, R6] -> covers [5,6,7], [6,7,R6] (missed by baseline_ai)
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        ScholarshipParticipant neg = new ScholarshipParticipant("S_NEG", 25, 0, false, true, -1, false);
        ScholarshipParticipant over = new ScholarshipParticipant("S_OVER", 25, 0, false, true, 101, false);

        assertEquals(RegistrationResult.REJECTED, enrollment.register(neg, 10));
        assertTrue(enrollment.getAuditLog().contains("REJECTED:S_NEG:INVALID_SCHOLARSHIP"));

        assertEquals(RegistrationResult.REJECTED, enrollment.register(over, 11));
        assertTrue(enrollment.getAuditLog().contains("REJECTED:S_OVER:INVALID_SCHOLARSHIP"));
    }

    @Test
    void cfgPath8_ValidScholarshipParticipant_CoversTR_6_7_8() {
        // Test Path: [1, 2, 3, 4, 5, 6, 7, 8] -> covers [5,6,7], [6,7,8]
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        ScholarshipParticipant s = new ScholarshipParticipant("S_OK", 25, 1, false, true, 50, false);
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, enrollment.register(s, 10));
    }

    // =========================================================================
    // 2.2 CACC Test Pairs for calculatePayableAmount() (// TARGET: CACC)
    // Predicate P = a && b && (c || d)
    //   a: completedCourses > 0
    //   b: hasPassedPlacementTest()
    //   c: age <= 30
    //   d: participant instanceof ScholarshipParticipant
    // =========================================================================

    @Test
    void caccMajorClauseA_CompletedCourses() {
        // Major clause a (b=T, c=T, d=F): (T,T,T,F)->P=T vs (F,T,T,F)->P=F
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        Participant aTrue = new Participant("A_T", 25, 1, false, true);  // 15% + 10% loyalty = 25% -> 750
        Participant aFalse = new Participant("A_F", 25, 0, false, true); // 5% only -> 950

        assertEquals(750, enrollment.calculatePayableAmount(aTrue));
        assertEquals(950, enrollment.calculatePayableAmount(aFalse));
    }

    @Test
    void caccMajorClauseB_PlacementTestPassed() {
        // Major clause b (a=T, c=T, d=F): (T,T,T,F)->P=T vs (T,F,T,F)->P=F
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        Participant bTrue = new Participant("B_T", 25, 1, false, true);  // 15% + 10% = 25% -> 750
        Participant bFalse = new Participant("B_F", 25, 1, false, false); // 15% only -> 850

        assertEquals(750, enrollment.calculatePayableAmount(bTrue));
        assertEquals(850, enrollment.calculatePayableAmount(bFalse));
    }

    @Test
    void caccMajorClauseC_AgeAtMost30() {
        // Major clause c (a=T, b=T, d=F): (T,T,T,F)->P=T vs (T,T,F,F)->P=F
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        Participant cTrue = new Participant("C_T", 25, 1, false, true);  // 15% + 10% = 25% -> 750
        Participant cFalse = new Participant("C_F", 35, 1, false, true); // 15% only -> 850

        assertEquals(750, enrollment.calculatePayableAmount(cTrue));
        assertEquals(850, enrollment.calculatePayableAmount(cFalse));
    }

    @Test
    void caccMajorClauseD_ScholarshipParticipant() {
        // Major clause d (a=T, b=T, c=F): (T,T,F,T)->P=T vs (T,T,F,F)->P=F
        // Use scholarshipPercent=10 (< 15% base) so the +10% loyalty difference is purely due to P=T!
        CourseEnrollment enrollment = new CourseEnrollment(2, 1000, false);
        ScholarshipParticipant dTrue = new ScholarshipParticipant("D_T", 35, 1, false, true, 10, false); // 15%+10%=25% -> 750
        Participant dFalse = new Participant("D_F", 35, 1, false, true);                                 // 15% only -> 850

        assertEquals(750, enrollment.calculatePayableAmount(dTrue));
        assertEquals(850, enrollment.calculatePayableAmount(dFalse));
    }
}
