package com.mentorx.api.feature.course.service.impl;

import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.feature.course.config.CourseDocumentProperties;
import com.mentorx.api.feature.system.config.CloudinaryProperties;
import com.mentorx.api.feature.system.config.FileStorageProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
class CourseDocumentSourceReader {

    private static final String UPLOADS_PATH = "/uploads/";
    private static final Set<String> PDF_CONTENT_TYPES = Set.of(
            "application/pdf",
            "application/octet-stream"
    );

    private final FileStorageProperties fileStorageProperties;
    private final CloudinaryProperties cloudinaryProperties;
    private final CourseDocumentProperties properties;

    InputStream open(String resourceUrl) throws IOException {
        if (!StringUtils.hasText(resourceUrl)) {
            throw new AppException(ErrorCode.FILE_NOT_FOUND, "Document resource not found");
        }

        URI uri = parseUri(resourceUrl.trim());
        if (uri.isAbsolute()) {
            String path = uri.getPath();
            if (path != null && path.contains(UPLOADS_PATH)) {
                return openLocal(path.substring(path.indexOf(UPLOADS_PATH) + UPLOADS_PATH.length()));
            }
            return openRemote(uri);
        }

        return openLocal(stripQueryAndFragment(resourceUrl.trim()));
    }

    private InputStream openRemote(URI uri) throws IOException {
        validateRemoteUri(uri);

        URLConnection rawConnection = uri.toURL().openConnection();
        if (!(rawConnection instanceof HttpURLConnection connection)) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Unsupported document URL");
        }

        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(properties.getConnectTimeoutMillis());
        connection.setReadTimeout(properties.getReadTimeoutMillis());
        connection.setRequestProperty("Accept", "application/pdf");
        connection.setRequestProperty("User-Agent", "MentorX-CourseDocument/1.0");

        int status = connection.getResponseCode();
        if (status >= 300 && status < 400) {
            connection.disconnect();
            throw new AppException(ErrorCode.BAD_REQUEST, "Document redirects are not allowed");
        }
        if (status != HttpURLConnection.HTTP_OK) {
            connection.disconnect();
            throw new AppException(ErrorCode.FILE_NOT_FOUND, "Document source returned HTTP " + status);
        }

        long contentLength = connection.getContentLengthLong();
        if (contentLength > properties.getMaxSourceBytes()) {
            connection.disconnect();
            throw new AppException(ErrorCode.BAD_REQUEST, "Document exceeds the maximum allowed size");
        }

        String contentType = normalizeContentType(connection.getContentType());
        if (contentType != null && !PDF_CONTENT_TYPES.contains(contentType)) {
            connection.disconnect();
            throw new AppException(ErrorCode.INVALID_FILE_TYPE, "Remote resource is not a PDF");
        }

        return new SizeLimitedInputStream(
                connection.getInputStream(),
                properties.getMaxSourceBytes(),
                connection::disconnect
        );
    }

    private void validateRemoteUri(URI uri) throws IOException {
        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Remote documents must use HTTPS");
        }
        if (uri.getUserInfo() != null || (uri.getPort() != -1 && uri.getPort() != 443)) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Invalid document URL");
        }

        String host = uri.getHost();
        if (!StringUtils.hasText(host)) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Document URL must include a host");
        }

        Set<String> allowedHosts = properties.getAllowedRemoteHosts().stream()
                .map(value -> value.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
        String normalizedHost = host.toLowerCase(Locale.ROOT);
        if (!allowedHosts.contains(normalizedHost)) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "Document host is not allowed");
        }

        for (InetAddress address : InetAddress.getAllByName(host)) {
            if (address.isAnyLocalAddress()
                    || address.isLoopbackAddress()
                    || address.isLinkLocalAddress()
                    || address.isSiteLocalAddress()
                    || address.isMulticastAddress()) {
                throw new AppException(ErrorCode.ACCESS_DENIED, "Document host resolves to a private address");
            }
        }

        String path = uri.getPath();
        requirePdfPath(path);
        if ("res.cloudinary.com".equals(normalizedHost)) {
            String cloudName = cloudinaryProperties.getCloudName();
            if (!StringUtils.hasText(cloudName) || path == null || !path.startsWith("/" + cloudName + "/")) {
                throw new AppException(ErrorCode.ACCESS_DENIED, "Document is not owned by the configured Cloudinary account");
            }
        }
    }

    private InputStream openLocal(String reference) throws IOException {
        String cleanReference = stripQueryAndFragment(reference).replace('\\', '/');
        while (cleanReference.startsWith("/")) {
            cleanReference = cleanReference.substring(1);
        }
        requirePdfPath(cleanReference);

        Path uploadDir = Paths.get(fileStorageProperties.getUploadDir()).toAbsolutePath().normalize();
        Path relativePath = Paths.get(cleanReference).normalize();
        if (relativePath.isAbsolute() || relativePath.startsWith("..")) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "Invalid document path");
        }

        Path filePath = uploadDir.resolve(relativePath).normalize();
        if (!filePath.startsWith(uploadDir)
                || !Files.isRegularFile(filePath, LinkOption.NOFOLLOW_LINKS)) {
            throw new AppException(ErrorCode.FILE_NOT_FOUND, "Document file not found");
        }

        Path realUploadDir = uploadDir.toRealPath();
        Path realFilePath = filePath.toRealPath();
        if (!realFilePath.startsWith(realUploadDir)) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "Invalid document path");
        }

        if (Files.size(realFilePath) > properties.getMaxSourceBytes()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Document exceeds the maximum allowed size");
        }

        return new SizeLimitedInputStream(
                Files.newInputStream(realFilePath),
                properties.getMaxSourceBytes(),
                () -> { }
        );
    }

    private URI parseUri(String value) {
        try {
            return new URI(value);
        } catch (URISyntaxException ex) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Invalid document URL", ex);
        }
    }

    private void requirePdfPath(String path) {
        if (!StringUtils.hasText(path) || !path.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            throw new AppException(ErrorCode.INVALID_FILE_TYPE, "Only PDF documents are supported");
        }
    }

    private String stripQueryAndFragment(String value) {
        int end = value.length();
        int queryIndex = value.indexOf('?');
        if (queryIndex >= 0) {
            end = Math.min(end, queryIndex);
        }
        int fragmentIndex = value.indexOf('#');
        if (fragmentIndex >= 0) {
            end = Math.min(end, fragmentIndex);
        }
        return value.substring(0, end);
    }

    private String normalizeContentType(String contentType) {
        if (!StringUtils.hasText(contentType)) {
            return null;
        }
        int separator = contentType.indexOf(';');
        String value = separator >= 0 ? contentType.substring(0, separator) : contentType;
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private static final class SizeLimitedInputStream extends FilterInputStream {
        private final long maxBytes;
        private final Runnable closeAction;
        private long bytesRead;

        private SizeLimitedInputStream(InputStream delegate, long maxBytes, Runnable closeAction) {
            super(delegate);
            this.maxBytes = maxBytes;
            this.closeAction = closeAction;
        }

        @Override
        public int read() throws IOException {
            int value = super.read();
            if (value != -1) {
                increment(1);
            }
            return value;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            int count = super.read(buffer, offset, length);
            if (count > 0) {
                increment(count);
            }
            return count;
        }

        @Override
        public void close() throws IOException {
            try {
                super.close();
            } finally {
                closeAction.run();
            }
        }

        private void increment(int count) throws IOException {
            bytesRead += count;
            if (bytesRead > maxBytes) {
                throw new IOException("Document exceeds the maximum allowed size");
            }
        }
    }
}
