package com.legaldms.dmsbackend.storage;

import java.util.UUID;

public final class StoragePaths {

    private static final int MAX_FILE_NAME_LENGTH = 200;

    private StoragePaths() {
    }

    /**
     * Strips any directory component, control characters and unsafe characters
     * from a client supplied file name. The result never contains a path
     * separator and is always a non-empty single file name.
     */
    public static String sanitizeFileName(String original) {
        if (original == null) {
            return "file";
        }
        String name = original.replace('\\', '/');
        int lastSlash = name.lastIndexOf('/');
        if (lastSlash >= 0) {
            name = name.substring(lastSlash + 1);
        }
        // Remove control characters (C0, DEL, C1) before replacing the rest.
        name = name.replaceAll("[\\p{Cntrl}]", "");
        name = name.trim();
        name = name.replaceAll("[^A-Za-z0-9._-]", "_");
        name = name.replaceAll("_+", "_");
        name = name.replaceAll("\\.{2,}", ".");
        while (name.startsWith(".")) {
            name = name.substring(1);
        }
        if (name.isEmpty()) {
            return "file";
        }
        if (name.length() > MAX_FILE_NAME_LENGTH) {
            String extension = "";
            int dot = name.lastIndexOf('.');
            if (dot > 0 && name.length() - dot <= 20) {
                extension = name.substring(dot);
            }
            name = name.substring(0, MAX_FILE_NAME_LENGTH - extension.length()) + extension;
        }
        return name;
    }

    public static String buildPath(UUID caseId, UUID documentId, int versionNo, String fileName) {
        return caseId + "/" + documentId + "/v" + versionNo + "/" + sanitizeFileName(fileName);
    }
}
