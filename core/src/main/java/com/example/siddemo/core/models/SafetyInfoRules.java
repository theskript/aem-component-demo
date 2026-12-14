package com.example.siddemo.core.models;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The publishing rules for a safety information block, kept free of any AEM
 * types so they can be tested without a repository.
 */
public final class SafetyInfoRules {

    public static final int MAX_REVIEW_AGE_MONTHS = 12;

    private static final Pattern APPROVAL_CODE = Pattern.compile("^[A-Z]{2}-[A-Z0-9]{3,8}-\\d{4,6}$");
    private static final Pattern TAGS = Pattern.compile("<[^>]*>");
    private static final Pattern EMPTY_ENTITIES = Pattern.compile("&nbsp;|&#160;|\\s");

    private SafetyInfoRules() {
        // static methods only
    }

    /**
     * @param body       rich text as saved by the dialog
     * @param approvalCode the code issued by the review system
     * @param reviewedOn date of the last compliance review, or null
     * @param today      the date to judge the review age against
     * @return every problem found; an empty list means the block may be shown
     */
    public static List<SafetyInfoProblem> validate(String body, String approvalCode,
                                                   LocalDate reviewedOn, LocalDate today) {
        List<SafetyInfoProblem> problems = new ArrayList<>();

        if (isBlankHtml(body)) {
            problems.add(SafetyInfoProblem.MISSING_BODY);
        }

        if (approvalCode == null || approvalCode.trim().isEmpty()) {
            problems.add(SafetyInfoProblem.MISSING_APPROVAL_CODE);
        } else if (!APPROVAL_CODE.matcher(approvalCode.trim()).matches()) {
            problems.add(SafetyInfoProblem.BAD_APPROVAL_CODE);
        }

        if (reviewedOn == null) {
            problems.add(SafetyInfoProblem.MISSING_REVIEW_DATE);
        } else if (reviewedOn.isAfter(today)) {
            problems.add(SafetyInfoProblem.REVIEW_DATE_IN_FUTURE);
        } else if (reviewedOn.plusMonths(MAX_REVIEW_AGE_MONTHS).isBefore(today)) {
            problems.add(SafetyInfoProblem.REVIEW_EXPIRED);
        }

        return Collections.unmodifiableList(problems);
    }

    /**
     * The rich text editor saves an emptied field as markup such as
     * {@code <p>&nbsp;</p>}, so a plain null or empty check is not enough.
     */
    static boolean isBlankHtml(String html) {
        if (html == null) {
            return true;
        }
        String text = TAGS.matcher(html).replaceAll("");
        return EMPTY_ENTITIES.matcher(text).replaceAll("").isEmpty();
    }
}
