package com.mentorx.api.feature.job.mapper;

import com.mentorx.api.feature.job.dto.request.NegotiationRequest;
import com.mentorx.api.feature.job.dto.response.NegotiationResponse;
import com.mentorx.api.feature.job.entity.ProposalNegotiation;
import com.mentorx.api.feature.job.entity.Proposal;
import com.mentorx.api.feature.job.enums.SenderType;
import com.mentorx.api.feature.user.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface NegotiationMapper {

    @Mapping(target = "proposalId", source = "proposal.id")
    @Mapping(target = "senderId", source = "sender.id")
    @Mapping(target = "senderName", source = "sender.fullName")
    NegotiationResponse toResponse(ProposalNegotiation negotiation);

    @Mapping(target = "proposal", source = "proposal")
    @Mapping(target = "sender", source = "sender")
    @Mapping(target = "senderType", source = "senderType")
    @Mapping(target = "message", source = "request.message")
    @Mapping(target = "proposedAmount", source = "request.proposedAmount")
    @Mapping(target = "proposedHourlyRate", source = "request.proposedHourlyRate")
    @Mapping(target = "estimatedDurationDays", source = "request.estimatedDurationDays")
    @Mapping(target = "deadlineAt", source = "request.deadlineAt")
    @Mapping(target = "scopeDescription", source = "request.scopeDescription")
    @Mapping(target = "proposedStartDate", source = "request.proposedStartDate")
    @Mapping(target = "proposedDeliveryDate", source = "request.proposedDeliveryDate")
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "respondedAt", ignore = true)
    ProposalNegotiation toEntity(
            NegotiationRequest request,
            Proposal proposal,
            User sender,
            SenderType senderType
    );
}
