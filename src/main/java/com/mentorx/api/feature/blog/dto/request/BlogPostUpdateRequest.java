package com.mentorx.api.feature.blog.dto.request;

import com.mentorx.api.feature.blog.enums.BlogAudience;
import com.mentorx.api.feature.blog.enums.BlogCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;

import java.util.List;

@Builder
public record BlogPostUpdateRequest(
    @NotBlank(message = "Title is required")
    @Size(max = 255, message = "Title cannot exceed 255 characters")
    String title,

    String excerpt,

    @NotBlank(message = "Content is required")
    String content,

    @NotNull(message = "Category is required")
    BlogCategory category,

    @NotNull(message = "Audience is required")
    BlogAudience audience,

    String coverImage,

    List<String> tags
) {}
