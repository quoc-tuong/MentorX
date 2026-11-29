package com.mentorx.api.feature.job.mapper;

import com.mentorx.api.feature.job.dto.request.ContractCreateRequest;
import com.mentorx.api.feature.job.dto.response.ContractResponse;
import com.mentorx.api.feature.job.entity.Contract;
import org.mapstruct.AfterMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Mapper(componentModel = "spring", uses = JobMapper.class, unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ContractMapper {

    String META_CANCELLATION_STATUS = "cancellationRequestStatus";
    String META_CANCELLATION_REQUESTED_BY_ID = "cancellationRequestedByUserId";
    String META_CANCELLATION_REQUESTED_BY_NAME = "cancellationRequestedByName";
    String META_CANCELLATION_REQUESTED_AT = "cancellationRequestedAt";
    String META_CANCELLATION_REASON = "cancellationRequestReason";
    String META_CANCELLATION_RESPONDED_BY_ID = "cancellationRespondedByUserId";
    String META_CANCELLATION_RESPONDED_BY_NAME = "cancellationRespondedByName";
    String META_CANCELLATION_RESPONDED_AT = "cancellationRespondedAt";
    String META_CANCELLATION_RESPONSE_NOTE = "cancellationResponseNote";
    String META_MENTOR_SUBMITTED_AT = "mentorCompletionSubmittedAt";
    String META_MENTOR_SUBMITTED_LATE = "mentorCompletionSubmittedLate";
    String META_CLIENT_REVIEWED_AT = "clientCompletionReviewedAt";
    String META_CLIENT_REVIEW_NOTE = "clientCompletionReviewNote";

    @Mapping(target = "jobId", source = "job.id")
    @Mapping(target = "jobTitle", source = "job.title")
    @Mapping(target = "jobSummary", source = "job")
    @Mapping(target = "proposalId", source = "proposal.id")
    @Mapping(target = "clientId", source = "client.id")
    @Mapping(target = "clientName", source = "client.fullName")
    @Mapping(target = "mentorId", source = "mentor.id")
    @Mapping(target = "mentorName", source = "mentor.fullName")
    @Mapping(target = "mentorSubmittedAt", expression = "java(metadataDateTime(contract.getMetadata(), META_MENTOR_SUBMITTED_AT))")
    @Mapping(target = "mentorSubmittedLate", expression = "java(Boolean.parseBoolean(metadataValue(contract.getMetadata(), META_MENTOR_SUBMITTED_LATE)))")
    @Mapping(target = "clientReviewedAt", expression = "java(metadataDateTime(contract.getMetadata(), META_CLIENT_REVIEWED_AT))")
    @Mapping(target = "clientReviewNote", expression = "java(metadataValue(contract.getMetadata(), META_CLIENT_REVIEW_NOTE))")
    @Mapping(target = "overdue", expression = "java(contract.isOverdue())")
    @Mapping(target = "cancellationRequestStatus", expression = "java(metadataValue(contract.getMetadata(), META_CANCELLATION_STATUS))")
    @Mapping(target = "cancellationRequestedByUserId", expression = "java(metadataUuid(contract.getMetadata(), META_CANCELLATION_REQUESTED_BY_ID))")
    @Mapping(target = "cancellationRequestedByName", expression = "java(metadataValue(contract.getMetadata(), META_CANCELLATION_REQUESTED_BY_NAME))")
    @Mapping(target = "cancellationRequestedAt", expression = "java(metadataDateTime(contract.getMetadata(), META_CANCELLATION_REQUESTED_AT))")
    @Mapping(target = "cancellationRequestReason", expression = "java(metadataValue(contract.getMetadata(), META_CANCELLATION_REASON))")
    @Mapping(target = "cancellationRespondedByUserId", expression = "java(metadataUuid(contract.getMetadata(), META_CANCELLATION_RESPONDED_BY_ID))")
    @Mapping(target = "cancellationRespondedByName", expression = "java(metadataValue(contract.getMetadata(), META_CANCELLATION_RESPONDED_BY_NAME))")
    @Mapping(target = "cancellationRespondedAt", expression = "java(metadataDateTime(contract.getMetadata(), META_CANCELLATION_RESPONDED_AT))")
    @Mapping(target = "cancellationResponseNote", expression = "java(metadataValue(contract.getMetadata(), META_CANCELLATION_RESPONSE_NOTE))")
    @Mapping(target = "isArchived", source = "isArchived")
    ContractResponse toResponse(Contract contract);

    @Mapping(target = "job", ignore = true)
    @Mapping(target = "proposal", ignore = true)
    @Mapping(target = "client", ignore = true)
    @Mapping(target = "mentor", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "deadlineAt", ignore = true)
    @Mapping(target = "scopeDescription", ignore = true)
    @Mapping(target = "isRenewable", ignore = true)
    @Mapping(target = "autoRenewal", ignore = true)
    @Mapping(target = "ndaRequired", ignore = true)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "actualStartDate", ignore = true)
    @Mapping(target = "actualCompletionDate", ignore = true)
    @Mapping(target = "clientSignature", ignore = true)
    @Mapping(target = "clientSignedAt", ignore = true)
    @Mapping(target = "clientSignIp", ignore = true)
    @Mapping(target = "mentorSignature", ignore = true)
    @Mapping(target = "mentorSignedAt", ignore = true)
    @Mapping(target = "mentorSignIp", ignore = true)
    @Mapping(target = "activatedAt", ignore = true)
    @Mapping(target = "completedAt", ignore = true)
    @Mapping(target = "cancelledAt", ignore = true)
    @Mapping(target = "cancellationReason", ignore = true)
    @Mapping(target = "cancelledByUser", ignore = true)
    @Mapping(target = "milestones", ignore = true)
    @Mapping(target = "milestoneCount", ignore = true)
    @Mapping(target = "completedMilestoneCount", ignore = true)
    @Mapping(target = "amountPaid", ignore = true)
    @Mapping(target = "amountInEscrow", ignore = true)
    @Mapping(target = "fundsInEscrow", ignore = true)
    @Mapping(target = "escrowRecordId", ignore = true)
    @Mapping(target = "progressPercentage", ignore = true)
    @Mapping(target = "metadata", ignore = true)
    @Mapping(target = "ndaSigned", ignore = true)
    @Mapping(target = "isArchived", ignore = true)
    void updateFromRequest(ContractCreateRequest request, @MappingTarget Contract contract);

    @AfterMapping
    default void applyDerivedRequestFields(ContractCreateRequest request, @MappingTarget Contract contract) {
        contract.setDeadlineAt(request.endDate() == null ? null : request.endDate().atStartOfDay());
        contract.setScopeDescription(request.deliverables());
        if (request.isRenewable() != null) {
            contract.setIsRenewable(request.isRenewable());
        }
        if (request.autoRenewal() != null) {
            contract.setAutoRenewal(request.autoRenewal());
        }
        if (request.ndaRequired() != null) {
            contract.setNdaRequired(request.ndaRequired());
        }
    }

    default String metadataValue(Map<String, Object> metadata, String key) {
        if (metadata == null) {
            return null;
        }
        Object value = metadata.get(key);
        return value == null ? null : value.toString();
    }

    default LocalDateTime metadataDateTime(Map<String, Object> metadata, String key) {
        String value = metadataValue(metadata, key);
        return value == null || value.isBlank() ? null : LocalDateTime.parse(value);
    }

    default UUID metadataUuid(Map<String, Object> metadata, String key) {
        String value = metadataValue(metadata, key);
        return value == null || value.isBlank() ? null : UUID.fromString(value);
    }
}
