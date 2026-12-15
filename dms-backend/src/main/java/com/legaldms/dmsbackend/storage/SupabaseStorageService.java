package com.legaldms.dmsbackend.storage;

import com.legaldms.dmsbackend.config.SupabaseProperties;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Collectors;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Private Supabase Storage access through its REST API using the server-side
 * secret key. Uploads stream from a local file via RestClient; downloads are
 * streamed to a temporary file so large documents never sit fully in memory.
 */
@Service
public class SupabaseStorageService implements StorageService {

    private final RestClient restClient;
    private final String baseUrl;
    private final String secretKey;
    private final String bucket;

    public SupabaseStorageService(SupabaseProperties properties) {
        if (properties.url() == null || properties.url().isBlank()
                || properties.secretKey() == null || properties.secretKey().isBlank()
                || properties.bucket() == null || properties.bucket().isBlank()) {
            throw new IllegalStateException("supabase.url, supabase.secret-key and supabase.bucket must be configured");
        }
        this.baseUrl = stripTrailingSlash(properties.url().trim());
        this.secretKey = properties.secretKey().trim();
        this.bucket = properties.bucket().trim();
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    @Override
    public void upload(String path, Path file, String contentType, long contentLength) {
        try {
            restClient.post()
                    .uri(objectUri(path))
                    .headers(headers -> authHeaders(headers))
                    .header("x-upsert", "false")
                    .contentType(MediaType.parseMediaType(contentType))
                    .contentLength(contentLength)
                    .body(new FileSystemResource(file))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException ex) {
            throw new StorageException("Upload to document storage failed", ex);
        }
    }

    @Override
    public InputStream download(String path) {
        Path tempFile = null;
        try {
            tempFile = Files.createTempFile("infoveri-download-", ".tmp");
            Path target = tempFile;
            restClient.get()
                    .uri(objectUri(path))
                    .headers(headers -> authHeaders(headers))
                    .exchange((request, response) -> {
                        int status = response.getStatusCode().value();
                        if (status < 200 || status >= 300) {
                            throw new StorageException("Download from document storage failed with status " + status);
                        }
                        try (InputStream body = response.getBody(); OutputStream out = Files.newOutputStream(target)) {
                            body.transferTo(out);
                        }
                        return null;
                    });
            return new DeleteOnCloseInputStream(Files.newInputStream(tempFile), tempFile);
        } catch (IOException | RestClientException ex) {
            deleteQuietly(tempFile);
            throw new StorageException("Download from document storage failed", ex);
        } catch (RuntimeException ex) {
            deleteQuietly(tempFile);
            throw ex;
        }
    }

    @Override
    public boolean exists(String path) {
        try {
            Boolean exists = restClient.head()
                    .uri(objectUri(path))
                    .headers(headers -> authHeaders(headers))
                    .exchange((request, response) -> {
                        int status = response.getStatusCode().value();
                        if (status >= 200 && status < 300) {
                            return Boolean.TRUE;
                        }
                        if (status == 404) {
                            return Boolean.FALSE;
                        }
                        throw new StorageException("Storage existence check failed with status " + status);
                    });
            return Boolean.TRUE.equals(exists);
        } catch (RestClientException ex) {
            throw new StorageException("Storage existence check failed", ex);
        }
    }

    @Override
    public void delete(String path) {
        try {
            restClient.delete()
                    .uri(objectUri(path))
                    .headers(headers -> authHeaders(headers))
                    .exchange((request, response) -> {
                        int status = response.getStatusCode().value();
                        if (status == 404) {
                            return null;
                        }
                        if (status < 200 || status >= 300) {
                            throw new StorageException("Delete from document storage failed with status " + status);
                        }
                        return null;
                    });
        } catch (RestClientException ex) {
            throw new StorageException("Delete from document storage failed", ex);
        }
    }

    private void authHeaders(org.springframework.http.HttpHeaders headers) {
        headers.setBearerAuth(secretKey);
        headers.set("apikey", secretKey);
    }

    private URI objectUri(String path) {
        String encodedPath = Arrays.stream(path.split("/"))
                .map(segment -> URLEncoder.encode(segment, StandardCharsets.UTF_8).replace("+", "%20"))
                .collect(Collectors.joining("/"));
        String encodedBucket = URLEncoder.encode(bucket, StandardCharsets.UTF_8).replace("+", "%20");
        return URI.create(baseUrl + "/storage/v1/object/" + encodedBucket + "/" + encodedPath);
    }

    private static String stripTrailingSlash(String value) {
        String result = value;
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    private static void deleteQuietly(Path path) {
        if (path != null) {
            try {
                Files.deleteIfExists(path);
            } catch (IOException ignored) {
                // Best-effort cleanup of temporary files.
            }
        }
    }

    private static final class DeleteOnCloseInputStream extends FilterInputStream {

        private final Path tempFile;
        private boolean closed;

        private DeleteOnCloseInputStream(InputStream in, Path tempFile) {
            super(in);
            this.tempFile = tempFile;
        }

        @Override
        public void close() throws IOException {
            try {
                super.close();
            } finally {
                if (!closed) {
                    closed = true;
                    Files.deleteIfExists(tempFile);
                }
            }
        }
    }
}
