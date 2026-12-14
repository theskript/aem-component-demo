package com.example.siddemo.core.models;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class SafetyInfoRulesTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);
    private static final String BODY = "<p>Do not use if you are allergic to any ingredient.</p>";
    private static final String CODE = "US-ABC123-4567";

    private static List<SafetyInfoProblem> check(String body, String code, LocalDate reviewed) {
        return SafetyInfoRules.validate(body, code, reviewed, TODAY);
    }

    @Test
    void completeBlockHasNoProblems() {
        assertEquals(Collections.emptyList(), check(BODY, CODE, LocalDate.of(2026, 1, 10)));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "<p></p>", "<p>&nbsp;</p>", "<p> &#160; </p><p></p>", "<br/>"})
    void emptyRichTextCountsAsMissing(String body) {
        assertEquals(Collections.singletonList(SafetyInfoProblem.MISSING_BODY),
            check(body, CODE, LocalDate.of(2026, 1, 10)));
    }

    @Test
    void textInsideMarkupIsNotBlank() {
        assertFalse(SafetyInfoRules.isBlankHtml("<p><b>Warning</b></p>"));
        assertTrue(SafetyInfoRules.isBlankHtml("<p><b></b></p>"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void missingApprovalCode(String code) {
        assertEquals(Collections.singletonList(SafetyInfoProblem.MISSING_APPROVAL_CODE),
            check(BODY, code, LocalDate.of(2026, 1, 10)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"us-abc123-4567", "US-AB-4567", "US-ABC123-45", "USA-ABC123-4567", "US-ABC123-4567x",
        "US ABC123 4567"})
    void malformedApprovalCode(String code) {
        assertEquals(Collections.singletonList(SafetyInfoProblem.BAD_APPROVAL_CODE),
            check(BODY, code, LocalDate.of(2026, 1, 10)));
    }

    @Test
    void approvalCodeIsTrimmedBeforeMatching() {
        assertEquals(Collections.emptyList(), check(BODY, "  " + CODE + " ", LocalDate.of(2026, 1, 10)));
    }

    @Test
    void missingReviewDate() {
        assertEquals(Collections.singletonList(SafetyInfoProblem.MISSING_REVIEW_DATE), check(BODY, CODE, null));
    }

    @Test
    void reviewDateInTheFuture() {
        assertEquals(Collections.singletonList(SafetyInfoProblem.REVIEW_DATE_IN_FUTURE),
            check(BODY, CODE, TODAY.plusDays(1)));
    }

    @Test
    void reviewedTodayIsFine() {
        assertEquals(Collections.emptyList(), check(BODY, CODE, TODAY));
    }

    @Test
    void reviewExpiresAfterTwelveMonths() {
        LocalDate lastGoodDay = TODAY.minusMonths(SafetyInfoRules.MAX_REVIEW_AGE_MONTHS);
        assertEquals(Collections.emptyList(), check(BODY, CODE, lastGoodDay));
        assertEquals(Collections.singletonList(SafetyInfoProblem.REVIEW_EXPIRED),
            check(BODY, CODE, lastGoodDay.minusDays(1)));
    }

    @Test
    void everyProblemIsReportedAtOnce() {
        assertEquals(Arrays.asList(SafetyInfoProblem.MISSING_BODY, SafetyInfoProblem.MISSING_APPROVAL_CODE,
            SafetyInfoProblem.MISSING_REVIEW_DATE), check(null, null, null));
    }

    @Test
    void everyProblemHasAnAuthorFacingMessage() {
        for (SafetyInfoProblem problem : SafetyInfoProblem.values()) {
            assertFalse(problem.getMessage().isEmpty(), problem.name());
        }
    }
}
