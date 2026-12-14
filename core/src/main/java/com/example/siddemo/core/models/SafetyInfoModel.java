package com.example.siddemo.core.models;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Calendar;
import java.util.List;
import java.util.stream.Collectors;

import javax.annotation.PostConstruct;

import org.apache.sling.api.resource.Resource;
import org.apache.sling.models.annotations.DefaultInjectionStrategy;
import org.apache.sling.models.annotations.Model;
import org.apache.sling.models.annotations.Default;
import org.apache.sling.models.annotations.injectorspecific.ValueMapValue;

/**
 * Backs the safety information component. The page only renders the block
 * when {@link #isValid()} is true; authors see the reasons instead.
 */
@Model(adaptables = Resource.class, defaultInjectionStrategy = DefaultInjectionStrategy.OPTIONAL)
public class SafetyInfoModel {

    @ValueMapValue
    @Default(values = "Important Safety Information")
    private String heading;

    @ValueMapValue
    private String body;

    @ValueMapValue
    private String approvalCode;

    @ValueMapValue
    private Calendar reviewedOn;

    private LocalDate reviewedDate;
    private List<SafetyInfoProblem> problems;

    @PostConstruct
    protected void init() {
        if (reviewedOn != null) {
            reviewedDate = reviewedOn.toInstant().atZone(reviewedOn.getTimeZone().toZoneId()).toLocalDate();
        }
        problems = SafetyInfoRules.validate(body, approvalCode, reviewedDate, LocalDate.now(ZoneOffset.UTC));
    }

    public String getHeading() {
        return heading;
    }

    public String getBody() {
        return body;
    }

    public String getApprovalCode() {
        return approvalCode == null ? null : approvalCode.trim();
    }

    /** ISO date (yyyy-mm-dd), or null when no review date is set. */
    public String getReviewedOn() {
        return reviewedDate == null ? null : reviewedDate.toString();
    }

    public boolean isValid() {
        return problems.isEmpty();
    }

    public List<SafetyInfoProblem> getProblems() {
        return problems;
    }

    /** The problems as sentences, for the author-only placeholder. */
    public List<String> getProblemMessages() {
        return problems.stream().map(SafetyInfoProblem::getMessage).collect(Collectors.toList());
    }
}
