package com.mentorx.api.feature.moderation.enums;

import java.util.Collections;
import java.util.Set;

/**
 * Enum representing the status of a report with validated state transitions.
 *
 * @author MentorX Development Team
 * @since 1.0.0
 */
public enum ReportStatus {
    /**
     * Report has been submitted and is waiting for review
     */
    PENDING,

    /**
     * Report is currently being reviewed by a moderator
     */
    UNDER_REVIEW,

    /**
     * Report has been escalated to senior moderator or admin
     */
    ESCALATED,

    /**
     * Report has been resolved with action taken
     */
    RESOLVED,

    /**
     * Report has been dismissed as invalid
     */
    DISMISSED,

    /**
     * Report is on hold pending additional information
     */
    ON_HOLD,

    /**
     * Report has been closed
     */
    CLOSED;

    private Set<ReportStatus> allowedTransitions;

    static {
        PENDING.allowedTransitions = Set.of(UNDER_REVIEW, DISMISSED);
        UNDER_REVIEW.allowedTransitions = Set.of(ON_HOLD, ESCALATED, RESOLVED, DISMISSED);
        ON_HOLD.allowedTransitions = Set.of(UNDER_REVIEW, CLOSED);
        ESCALATED.allowedTransitions = Set.of(UNDER_REVIEW, RESOLVED, DISMISSED);
        RESOLVED.allowedTransitions = Set.of(CLOSED);
        DISMISSED.allowedTransitions = Set.of(CLOSED);
        CLOSED.allowedTransitions = Collections.emptySet();
    }

    public boolean canTransitionTo(ReportStatus target) {
        return this.allowedTransitions.contains(target);
    }
}