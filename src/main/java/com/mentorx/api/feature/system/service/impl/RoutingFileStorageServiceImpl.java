package com.mentorx.api.feature.system.service.impl;

import com.mentorx.api.feature.system.config.CloudinaryProperties;
import com.mentorx.api.feature.system.config.FileStorageProperties;
import com.mentorx.api.feature.system.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.Set;

@Service
@Primary
@RequiredArgsConstructor
@Slf4j
public class RoutingFileStorageServiceImpl implements FileStorageService {

    private static final Set<String> LOCAL_ONLY_FOLDERS = Set.of();

    private final LocalFileStorageServiceImpl localFileStorageService;
    private final CloudinaryFileStorageServiceImpl cloudinaryFileStorageService;
    private final FileStorageProperties fileStorageProperties;
    private final CloudinaryProperties cloudinaryProperties;

    @Override
    public String storeFile(MultipartFile file) {
        return store(file, null);
    }

    @Override
    public String store(MultipartFile file, String subDirectory) {
        if (isLocalOnlyFolder(subDirectory)) {
            return localFileStorageService.store(file, subDirectory);
        }

        if (shouldUseCloudinary(file, subDirectory)) {
            return cloudinaryFileStorageService.store(file, subDirectory);
        }

        return localFileStorageService.store(file, subDirectory);
    }

    @Override
    public void deleteFile(String fileName) {
        if (shouldUseCloudinary()) {
            cloudinaryFileStorageService.deleteFile(fileName);
            return;
        }

        localFileStorageService.deleteFile(fileName);
    }

    private boolean shouldUseCloudinary() {
        String provider = fileStorageProperties.getStorageProvider();
        boolean explicitlyLocal = StringUtils.hasText(provider) && "local".equalsIgnoreCase(provider.trim());
        if (explicitlyLocal) {
            return false;
        }

        return StringUtils.hasText(cloudinaryProperties.getCloudName())
                && StringUtils.hasText(cloudinaryProperties.getApiKey())
                && StringUtils.hasText(cloudinaryProperties.getApiSecret());
    }

    private boolean shouldUseCloudinary(MultipartFile file, String subDirectory) {
        return !isLocalOnlyFolder(subDirectory) && shouldUseCloudinary();
    }

    private boolean isLocalOnlyFolder(String subDirectory) {
        if (!StringUtils.hasText(subDirectory)) {
            return false;
        }

        String normalized = StringUtils.cleanPath(subDirectory.trim()).replace('\\', '/');
        normalized = normalized.replaceAll("^/+", "").replaceAll("/+$", "");
        final String targetFolder = normalized;

        return LOCAL_ONLY_FOLDERS.stream().anyMatch(localFolder ->
                targetFolder.equalsIgnoreCase(localFolder)
                        || targetFolder.toLowerCase().startsWith(localFolder.toLowerCase() + "/"));
    }
}
