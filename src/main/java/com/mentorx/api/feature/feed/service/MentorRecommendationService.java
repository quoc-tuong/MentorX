package com.mentorx.api.feature.feed.service;

import com.mentorx.api.feature.feed.dto.response.MentorRecommendationResponse;

import java.util.List;
import java.util.UUID;

/**
 * Service interface for mentor recommendations
 * Provides personalized mentor suggestions based on user interests and skills
 * 
 * @author MentorX Development Team
 * @since 2.2.0
 */
public interface MentorRecommendationService {

    /**
     * Get personalized mentor recommendations for a user
     * Returns eligible mentors ranked by profile affinity and verified quality signals.
     * 
     * @param userId user ID
     * @param limit maximum number of recommendations to return
     * @return list of mentor recommendations with match scores
     */
    List<MentorRecommendationResponse> getRecommendedMentors(UUID userId, int limit);

    /**
     * Get all mentor recommendations for a user (no limit)
     * 
     * @param userId user ID
     * @return list of mentor recommendations
     */
    List<MentorRecommendationResponse> getRecommendedMentors(UUID userId);

    /**
     * Calculate match score for a specific mentor and user
     * 
     * @param userId user ID
     * @param mentorId mentor ID
     * @return mentor recommendation with match score
     */
    MentorRecommendationResponse calculateMentorMatch(UUID userId, UUID mentorId);
}
