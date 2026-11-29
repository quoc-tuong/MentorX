package com.mentorx.api.feature.job.mapper;

import com.mentorx.api.feature.job.dto.request.MilestoneCreateRequest;
import com.mentorx.api.feature.job.dto.response.MilestoneResponse;
import com.mentorx.api.feature.job.entity.Milestone;
import org.mapstruct.AfterMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface MilestoneMapper {

    @Mapping(target = "contractId", source = "contract.id")
    @Mapping(target = "contractTitle", source = "contract.title")
    MilestoneResponse toResponse(Milestone milestone);

    @Mapping(target = "contract", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "maxRevisions", ignore = true)
    @Mapping(target = "isOptional", ignore = true)
    @Mapping(target = "dependsOnPrevious", ignore = true)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "startedAt", ignore = true)
    @Mapping(target = "submittedAt", ignore = true)
    @Mapping(target = "approvedAt", ignore = true)
    @Mapping(target = "completedAt", ignore = true)
    @Mapping(target = "deliverables", ignore = true)
    @Mapping(target = "submissionNotes", ignore = true)
    @Mapping(target = "reviewNotes", ignore = true)
    @Mapping(target = "revisionCount", ignore = true)
    @Mapping(target = "paymentReleased", ignore = true)
    @Mapping(target = "paymentReleasedAt", ignore = true)
    @Mapping(target = "paymentTransactionId", ignore = true)
    void updateFromRequest(MilestoneCreateRequest request, @MappingTarget Milestone milestone);

    @AfterMapping
    default void applyOptionalFields(MilestoneCreateRequest request, @MappingTarget Milestone milestone) {
        if (request.maxRevisions() != null) {
            milestone.setMaxRevisions(request.maxRevisions());
        }
        if (request.isOptional() != null) {
            milestone.setIsOptional(request.isOptional());
        }
        if (request.dependsOnPrevious() != null) {
            milestone.setDependsOnPrevious(request.dependsOnPrevious());
        }
    }
}
