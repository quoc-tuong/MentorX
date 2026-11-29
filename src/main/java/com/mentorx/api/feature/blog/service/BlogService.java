package com.mentorx.api.feature.blog.service;

import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.feature.blog.dto.BlogPostDto;
import com.mentorx.api.feature.blog.enums.BlogAudience;
import com.mentorx.api.feature.blog.enums.BlogCategory;
import com.mentorx.api.feature.blog.mapper.BlogMapper;
import com.mentorx.api.feature.blog.repository.BlogPostRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.mentorx.api.feature.blog.dto.request.BlogPostCreateRequest;
import com.mentorx.api.feature.blog.entity.BlogPost;
import com.mentorx.api.feature.user.repository.UserRepository;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.common.util.SecurityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.UUID;
import java.text.Normalizer;
import java.util.regex.Pattern;
import com.mentorx.api.feature.blog.dto.request.BlogPostUpdateRequest;
import java.util.Objects;


import java.util.List;

@Service
@RequiredArgsConstructor
public class BlogService {

    private final BlogPostRepository blogPostRepository;
    private final BlogMapper blogMapper;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public Page<BlogPostDto> searchPosts(BlogAudience audience, BlogCategory category, String query, Pageable pageable) {
        String normalizedQuery = query == null ? null : query.trim();
        boolean hasQuery = normalizedQuery != null && !normalizedQuery.isEmpty();

        Page<BlogPostDto> page = (hasQuery
                ? blogPostRepository.searchPosts(audience, category, normalizedQuery, pageable)
                : blogPostRepository.findByAudienceAndCategory(audience, category, pageable))
                .map(blogMapper::toDto);

        return page;
    }

    @Transactional(readOnly = true)
    public List<BlogPostDto> getFeaturedPosts() {
        return blogMapper.toDtoList(blogPostRepository.findByFeaturedTrueOrderByCreatedAtDesc());
    }

    @Transactional
    public BlogPostDto getPostBySlug(String slug) {
        BlogPost post = blogPostRepository.findBySlug(slug)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Blog post not found: " + slug));
        post.setViewCount(post.getViewCount() + 1);
        blogPostRepository.save(post);
        return blogMapper.toDto(post);
    }

    @Transactional
    public BlogPostDto createPost(BlogPostCreateRequest request) {
        UUID userId = SecurityUtils.getCurrentUserId();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        String slug = generateSlug(request.title());

        org.springframework.security.core.Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isAdmin = auth != null && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        boolean isMentor = user.getIsMentor() != null && user.getIsMentor();
        String role = isAdmin ? "Admin" : (isMentor ? "Mentor" : "Member");

        BlogPost post = BlogPost.builder()
                .title(request.title())
                .slug(slug)
                .excerpt(request.excerpt())
                .content(request.content())
                .category(request.category())
                .audience(request.audience())
                .coverImage(request.coverImage())
                .tags(request.tags() != null ? request.tags() : List.of())
                .author(user.getFullName())
                .authorRole(role)
                .authorAvatar(user.getAvatarUrl())
                .authorId(user.getId().toString())
                .viewCount(0L)
                .readTime(calculateReadTime(request.content()))
                .featured(false)
                .build();

        BlogPost savedPost = blogPostRepository.save(post);
        return blogMapper.toDto(savedPost);
    }


    @Transactional
    public BlogPostDto updatePost(UUID id, BlogPostUpdateRequest request) {
        BlogPost post = blogPostRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Blog post not found"));

        UUID currentUserId = SecurityUtils.getCurrentUserId();
        org.springframework.security.core.Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isAdmin = auth != null && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        if (!isAdmin && !Objects.equals(currentUserId.toString(), post.getAuthorId())) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "You don't have permission to edit this post");
        }

        post.setTitle(request.title());
        post.setExcerpt(request.excerpt());
        post.setContent(request.content());
        post.setCategory(request.category());
        post.setAudience(request.audience());
        post.setCoverImage(request.coverImage());
        post.setTags(request.tags() != null ? request.tags() : List.of());
        post.setReadTime(calculateReadTime(request.content()));

        return blogMapper.toDto(blogPostRepository.save(post));
    }

    private String generateSlug(String title) {
        if (title == null) return UUID.randomUUID().toString();
        
        String normalized = title.toLowerCase()
                .replace("đ", "d")
                .replace("đ", "d");
                
        normalized = Normalizer.normalize(normalized, Normalizer.Form.NFD);
        Pattern pattern = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
        
        String baseSlug = pattern.matcher(normalized).replaceAll("")
                .replaceAll("[^a-z0-9\\s-]", "")
                .replaceAll("\\s+", "-")
                .replaceAll("-+", "-")
                .trim();
        
        String slug = baseSlug;
        int count = 1;
        while (blogPostRepository.existsBySlug(slug)) {
            slug = baseSlug + "-" + count++;
        }
        return slug;
    }

    private String calculateReadTime(String content) {
        if (content == null || content.trim().isEmpty()) {
            return "1 min read";
        }
        int wordCount = content.split("\\s+").length;
        int minutes = (int) Math.ceil((double) wordCount / 200.0);
        return minutes + " min read";
    }
}
