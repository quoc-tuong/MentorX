package com.mentorx.api.feature.job.mapper;

import com.mentorx.api.feature.job.dto.request.ProposalCreateRequest;
import com.mentorx.api.feature.job.dto.response.ProposalResponse;
import com.mentorx.api.feature.job.entity.Proposal;
import org.mapstruct.AfterMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

import java.util.ArrayList;

@Mapper(componentModel = "spring", uses = JobMapper.class, unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ProposalMapper {

    @Mapping(target = "jobId", source = "job.id")
    @Mapping(target = "jobTitle", source = "job.title")
    @Mapping(target = "jobSummary", source = "job")
    @Mapping(target = "mentorId", source = "mentor.id")
    @Mapping(target = "mentorName", source = "mentor.fullName")
    ProposalResponse toResponse(Proposal proposal);

    @Mapping(target = "job", ignore = true)
    @Mapping(target = "mentor", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "scopeDescription", source = "scopeDescription", qualifiedByName = "normalizeText")
    @Mapping(target = "proposedMilestones", ignore = true)
    @Mapping(target = "portfolioLinks", ignore = true)
    @Mapping(target = "attachments", ignore = true)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "submittedAt", ignore = true)
    @Mapping(target = "submissionCount", ignore = true)
    @Mapping(target = "withdrawnAt", ignore = true)
    @Mapping(target = "withdrawalReason", ignore = true)
    @Mapping(target = "viewedAt", ignore = true)
    @Mapping(target = "viewCount", ignore = true)
    @Mapping(target = "shortlistedAt", ignore = true)
    @Mapping(target = "acceptedAt", ignore = true)
    @Mapping(target = "rejectedAt", ignore = true)
    @Mapping(target = "rejectionReason", ignore = true)
    @Mapping(target = "clientFeedback", ignore = true)
    @Mapping(target = "interviewRequested", ignore = true)
    @Mapping(target = "interviewScheduledAt", ignore = true)
    @Mapping(target = "isFeatured", ignore = true)
    @Mapping(target = "featuredUntil", ignore = true)
    @Mapping(target = "score", ignore = true)
    @Mapping(target = "metadata", ignore = true)
    @Mapping(target = "isCounterProposal", ignore = true)
    @Mapping(target = "originalProposalId", ignore = true)
    void updateFromRequest(ProposalCreateRequest request, @MappingTarget Proposal proposal);

    @AfterMapping
    default void applyOptionalCollections(ProposalCreateRequest request, @MappingTarget Proposal proposal) {
        if (request.proposedMilestones() != null) {
            proposal.setProposedMilestones(request.proposedMilestones());
        }
        if (request.portfolioLinks() != null) {
            proposal.setPortfolioLinks(new ArrayList<>(request.portfolioLinks()));
        }
        if (request.attachments() != null) {
            proposal.setAttachments(new ArrayList<>(request.attachments()));
        }
    }
}
