package com.mentorx.api.feature.appointment.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AppointmentCancelRequest {
    @NotBlank(message = "Cancellation reason is required")
    private String reason;

    private String note;
}
