package com.legaldms.dmsbackend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.tika.Tika;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DocumentMimeTest {

    private static final String DOCX =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    @TempDir
    Path tempDir;

    private final Tika tika = new Tika();

    private Path write(String name, byte[] content) throws IOException {
        Path file = tempDir.resolve(name);
        Files.write(file, content);
        return file;
    }

    private String detect(Path file, String nameHint) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            return tika.detect(in, nameHint);
        }
    }

    private static byte[] zip(String... entries) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (String entry : entries) {
                zip.putNextEntry(new ZipEntry(entry));
                zip.write("<root/>".getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return out.toByteArray();
    }

    @Test
    void acceptsRealPdfTextPngAndJpegContent() throws Exception {
        Path pdf = write("sample.pdf",
                "%PDF-1.4\n1 0 obj\n<<>>\nendobj\ntrailer\n<<>>\n%%EOF".getBytes(StandardCharsets.US_ASCII));
        assertEquals("application/pdf", DocumentService.normalizeAllowedMime(detect(pdf, "sample.pdf"), pdf));

        Path text = write("notes.txt", "plain text evidence".getBytes(StandardCharsets.UTF_8));
        assertEquals("text/plain", DocumentService.normalizeAllowedMime(detect(text, "notes.txt"), text));

        Path png = write("image.png", new byte[] {
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52, 0x00, 0x00, 0x00, 0x01
        });
        assertEquals("image/png", DocumentService.normalizeAllowedMime(detect(png, "image.png"), png));

        Path jpeg = write("image.jpg", new byte[] {
                (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10,
                'J', 'F', 'I', 'F', 0x00, 0x01, 0x01, 0x00, 0x00, 0x01, 0x00, 0x01, 0x00, 0x00
        });
        assertEquals("image/jpeg", DocumentService.normalizeAllowedMime(detect(jpeg, "image.jpg"), jpeg));
    }

    @Test
    void acceptsWordContentRegardlessOfFilenameHint() throws Exception {
        Path docx = write("upload.bin", zip("[Content_Types].xml", "word/document.xml"));
        String detected = detect(docx, "upload.bin");
        assertEquals("application/x-tika-ooxml", detected);
        assertEquals(DOCX, DocumentService.normalizeAllowedMime(detected, docx));

        Path namedDocx = write("upload.docx", zip("[Content_Types].xml", "word/document.xml"));
        assertEquals(DOCX, DocumentService.normalizeAllowedMime(detect(namedDocx, "upload.docx"), namedDocx));
    }

    @Test
    void rejectsOoxmlThatIsNotAWordDocumentEvenWhenNamedDocx() throws Exception {
        Path fake = write("fake.docx", zip("[Content_Types].xml", "xl/workbook.xml", "xl/worksheets/sheet1.xml"));
        String detected = detect(fake, "fake.docx");
        assertNull(DocumentService.normalizeAllowedMime(detected, fake));
        // Even if a caller claims the specific DOCX MIME, the zip content is checked.
        assertNull(DocumentService.normalizeAllowedMime(DOCX, fake));
    }

    @Test
    void rejectsUnsupportedContentTypes() throws Exception {
        Path html = write("page.pdf", "<html><body>not a pdf</body></html>".getBytes(StandardCharsets.UTF_8));
        assertNull(DocumentService.normalizeAllowedMime(detect(html, "page.pdf"), html));

        Path zipNotOoxml = write("archive.docx", zip("readme.txt"));
        assertNull(DocumentService.normalizeAllowedMime("application/zip", zipNotOoxml));

        assertNull(DocumentService.normalizeAllowedMime(null, html));
        assertNull(DocumentService.normalizeAllowedMime("application/x-msdownload", null));
        assertNull(DocumentService.normalizeAllowedMime("image/gif", null));
        assertNull(DocumentService.normalizeAllowedMime("application/vnd.ms-excel", null));
    }

    @Test
    void legacyOfficeContainerIsAcceptedAsDoc() {
        assertEquals("application/msword",
                DocumentService.normalizeAllowedMime("application/x-tika-msoffice", null));
        assertEquals("application/msword", DocumentService.normalizeAllowedMime("application/msword", null));
    }

    @Test
    void normalizesMimeParametersAndCase() {
        assertEquals("application/pdf", DocumentService.normalizeAllowedMime("Application/PDF; charset=binary", null));
        assertEquals("text/plain", DocumentService.normalizeAllowedMime("text/plain; charset=UTF-8", null));
    }
}
