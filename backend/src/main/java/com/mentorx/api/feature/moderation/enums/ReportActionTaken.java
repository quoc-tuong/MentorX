package com.mentorx.api.feature.moderation.enums;

/**
 * Enum representing the action taken when resolving a report.
 * Used instead of magic strings for type safety.
 *
 * @author MentorX Development Team
 * @since 1.0.0
 */
public enum ReportActionTaken {
    /** No violation found, no action needed */
    NO_ACTION,
    /** Reported content was removed */
    CONTENT_REMOVED,
    /** Reported content was edited/redacted */
    CONTENT_EDITED,
    /** User received a warning */
    USER_WARNED,
    /** User account was temporarily suspended */
    USER_SUSPENDED,
    /** User account was permanently banned */
    USER_BANNED,
    /** User account was restricted (limited functionality) */
    ACCOUNT_RESTRICTED,
    /** Report was merged with an existing duplicate report */
    DUPLICATE_MERGED
}
