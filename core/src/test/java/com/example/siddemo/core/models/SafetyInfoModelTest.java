package com.example.siddemo.core.models;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.TimeZone;

import org.apache.sling.api.resource.Resource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import com.day.cq.wcm.api.Page;
import com.example.siddemo.core.testcontext.AppAemContext;

import io.wcm.testing.mock.aem.junit5.AemContext;
import io.wcm.testing.mock.aem.junit5.AemContextExtension;

@ExtendWith(AemContextExtension.class)
class SafetyInfoModelTest {

    private static final String RESOURCE_TYPE = "siddemo/components/safetyinfo";

    private final AemContext context = AppAemContext.newAemContext();

    private static Calendar monthsAgo(int months) {
        LocalDate date = LocalDate.now(ZoneOffset.UTC).minusMonths(months);
        Calendar calendar = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        calendar.clear();
        calendar.set(date.getYear(), date.getMonthValue() - 1, date.getDayOfMonth());
        return calendar;
    }

    private SafetyInfoModel adapt(Object... properties) {
        Page page = context.create().page("/content/safety-page");
        Object[] withType = new Object[properties.length + 2];
        withType[0] = "sling:resourceType";
        withType[1] = RESOURCE_TYPE;
        System.arraycopy(properties, 0, withType, 2, properties.length);
        Resource resource = context.create().resource(page, "safetyinfo", withType);
        SafetyInfoModel model = resource.adaptTo(SafetyInfoModel.class);
        assertNotNull(model, "the model must adapt from the component resource");
        return model;
    }

    @Test
    void completeResourceIsValid() {
        SafetyInfoModel model = adapt(
            "heading", "Safety",
            "body", "<p>Read the full prescribing information.</p>",
            "approvalCode", "US-ABC123-4567",
            "reviewedOn", monthsAgo(2));

        assertTrue(model.isValid());
        assertEquals("Safety", model.getHeading());
        assertEquals("US-ABC123-4567", model.getApprovalCode());
        assertEquals(monthsAgo(2).toInstant().toString().substring(0, 10), model.getReviewedOn());
        assertTrue(model.getProblemMessages().isEmpty());
    }

    @Test
    void headingFallsBackToTheDefault() {
        SafetyInfoModel model = adapt(
            "body", "<p>Text</p>",
            "approvalCode", "US-ABC123-4567",
            "reviewedOn", monthsAgo(1));

        assertEquals("Important Safety Information", model.getHeading());
    }

    @Test
    void emptyResourceReportsEveryProblem() {
        SafetyInfoModel model = adapt();

        assertFalse(model.isValid());
        assertEquals(3, model.getProblems().size());
        assertNull(model.getReviewedOn());
        assertNull(model.getApprovalCode());
    }

    @Test
    void staleReviewIsReported() {
        SafetyInfoModel model = adapt(
            "body", "<p>Text</p>",
            "approvalCode", "US-ABC123-4567",
            "reviewedOn", monthsAgo(14));

        assertFalse(model.isValid());
        assertEquals(java.util.Collections.singletonList(SafetyInfoProblem.REVIEW_EXPIRED), model.getProblems());
    }

    @Test
    void emptiedRichTextIsReported() {
        SafetyInfoModel model = adapt(
            "body", "<p>&nbsp;</p>",
            "approvalCode", "US-ABC123-4567",
            "reviewedOn", monthsAgo(1));

        assertEquals(java.util.Collections.singletonList(SafetyInfoProblem.MISSING_BODY), model.getProblems());
    }
}
