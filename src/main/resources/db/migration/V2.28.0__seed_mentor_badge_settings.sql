INSERT INTO platform_settings ("key", value, description, updated_at)
VALUES
    ('mentor_badges.show_approved', 'true', 'Show the approved mentor badge on public mentor cards and profile headers', NOW()),
    ('mentor_badges.show_featured', 'true', 'Show the featured mentor badge when a mentor is marked featured', NOW()),
    ('mentor_badges.show_top_rated', 'true', 'Show the top-rated badge when rating and review thresholds are met', NOW()),
    ('mentor_badges.show_fast_response', 'true', 'Show the fast response badge when response time is within the configured threshold', NOW()),
    ('mentor_badges.show_experience', 'true', 'Show the experience badge when years of experience meet the configured threshold', NOW()),
    ('mentor_badges.show_direct_booking', 'true', 'Show the direct booking badge when the mentor has an active bookable package', NOW()),
    ('mentor_badges.show_public_proof', 'true', 'Show the public proof badge when the mentor exposes portfolio or proof links', NOW()),
    ('mentor_badges.show_multilingual', 'true', 'Show the multilingual badge when the mentor supports enough languages', NOW()),
    ('mentor_badges.top_rated_min_rating', '4.8', 'Minimum average rating required for the top-rated mentor badge', NOW()),
    ('mentor_badges.top_rated_min_reviews', '2', 'Minimum number of reviews required for the top-rated mentor badge', NOW()),
    ('mentor_badges.fast_response_max_hours', '12', 'Maximum response time in hours allowed for the fast response badge', NOW()),
    ('mentor_badges.experience_min_years', '5', 'Minimum years of experience required for the experience badge', NOW()),
    ('mentor_badges.multilingual_min_languages', '2', 'Minimum number of languages required for the multilingual badge', NOW()),
    ('mentor_badges.profile_max_badges', '6', 'Maximum number of mentor badges shown on the public mentor profile header', NOW()),
    ('mentor_badges.list_max_badges', '4', 'Maximum number of mentor badges shown on mentor list cards', NOW())
ON CONFLICT ("key") DO NOTHING;
