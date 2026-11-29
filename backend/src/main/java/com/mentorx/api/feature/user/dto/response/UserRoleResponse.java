package com.mentorx.api.feature.user.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

@com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
public record UserRoleResponse(
    UUID roleId,
    String roleName,
    String description,
    UUID grantedBy,
    String grantedByName,
    LocalDateTime grantedAt
) {}