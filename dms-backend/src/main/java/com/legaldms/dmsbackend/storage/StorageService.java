package com.legaldms.dmsbackend.storage;

import java.io.InputStream;
import java.nio.file.Path;

/**
 * Abstraction over the private document bucket so it can be mocked in tests.
 */
public interface StorageService {

    void upload(String path, Path file, String contentType, long contentLength);

    /**
     * Opens a stream for the stored object. The caller must close the stream.
     * Implementations must not expose credentials or public URLs.
     */
    InputStream download(String path);

    boolean exists(String path);

    void delete(String path);
}
