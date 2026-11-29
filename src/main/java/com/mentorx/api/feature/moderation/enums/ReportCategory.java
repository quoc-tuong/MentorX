package com.mentorx.api.feature.moderation.enums;

/**
 * Enum representing categories of content reports.
 * Used instead of magic strings for type safety.
 *
 * @author MentorX Development Team
 * @since 1.0.0
 */
public enum ReportCategory {
    /** Spam or junk content */
    SPAM,
    /** Harassment or bullying behavior */
    HARASSMENT,
    /** Content that violates community standards */
    INAPPROPRIATE_CONTENT,
    /** Fraudulent or scam activity */
    FRAUD,
    /** Copyright or intellectual property violation */
    COPYRIGHT,
    /** Violent or threatening content */
    VIOLENCE,
    /** Hate speech or discriminatory language */
    HATE_SPEECH,
    /** False or misleading information */
    MISINFORMATION,
    /** Impersonation of another person or entity */
    IMPERSONATION,
    /** Other violation not covered by other categories */
    OTHER;

    /**
     * Returns the default priority level for this category.
     * Lower number = higher priority.
     */
    public int getDefaultPriority() {
        return switch (this) {
            case FRAUD, VIOLENCE, HATE_SPEECH -> 1;
            case HARASSMENT, IMPERSONATION -> 2;
            case COPYRIGHT, INAPPROPRIATE_CONTENT, MISINFORMATION -> 3;
            case SPAM, OTHER -> 4;
        };
    }

    /**
     * Returns whether this category should automatically flag the report as urgent.
     */
    public boolean isAutoUrgent() {
        return switch (this) {
            case FRAUD, VIOLENCE, HATE_SPEECH -> true;
            default -> false;
        };
    }
}
