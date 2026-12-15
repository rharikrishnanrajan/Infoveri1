package com.legaldms.dmsbackend.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class StoragePathsTest {

    @Test
    void sanitizeStripsPathSeparatorsAndTraversal() {
        assertEquals("passwd", StoragePaths.sanitizeFileName("../../etc/passwd"));
        assertEquals("evil.pdf", StoragePaths.sanitizeFileName("..\\..\\windows\\evil.pdf"));
        assertEquals("report.pdf", StoragePaths.sanitizeFileName("/absolute/path/report.pdf"));
        assertEquals("file", StoragePaths.sanitizeFileName(".."));
        assertEquals("file", StoragePaths.sanitizeFileName("."));
        assertEquals("file", StoragePaths.sanitizeFileName(null));
        assertEquals("file", StoragePaths.sanitizeFileName("   "));
        assertEquals("file", StoragePaths.sanitizeFileName("////"));
    }

    @Test
    void sanitizeRemovesControlCharactersAndUnsafeCharacters() {
        assertEquals("abc.txt", StoragePaths.sanitizeFileName("a\u0000b\u0007c.txt"));
        assertEquals("my_file_name_.pdf", StoragePaths.sanitizeFileName("my file:name?.pdf"));
        assertEquals("simple-name_1.pdf", StoragePaths.sanitizeFileName("simple-name_1.pdf"));
        String sanitized = StoragePaths.sanitizeFileName("line1\nline2\r\t.txt");
        assertFalse(sanitized.contains("\n"));
        assertFalse(sanitized.contains("\r"));
        assertFalse(sanitized.contains("\t"));
        assertFalse(sanitized.contains("/"));
        assertFalse(sanitized.contains("\\"));
        assertFalse(sanitized.contains(".."));
    }

    @Test
    void sanitizeLimitsLengthButKeepsExtension() {
        String longName = "a".repeat(500) + ".pdf";
        String sanitized = StoragePaths.sanitizeFileName(longName);
        assertTrue(sanitized.length() <= 200);
        assertTrue(sanitized.endsWith(".pdf"));
    }

    @Test
    void buildPathUsesRequiredLayoutAndSanitizedName() {
        UUID caseId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID documentId = UUID.fromString("22222222-2222-2222-2222-222222222222");
        String path = StoragePaths.buildPath(caseId, documentId, 3, "../My Evidence?.pdf");
        assertEquals("11111111-1111-1111-1111-111111111111/"
                + "22222222-2222-2222-2222-222222222222/v3/My_Evidence_.pdf", path);
        assertFalse(path.contains(".."));
        assertEquals(4, path.split("/").length);
    }
}
