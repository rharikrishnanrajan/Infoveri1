package com.legaldms.dmsbackend.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileHashingTest {

    @TempDir
    Path tempDir;

    @Test
    void sha256MatchesKnownTestVectors() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                FileHashing.sha256Hex("abc"));
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
                FileHashing.sha256Hex(""));
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                FileHashing.sha256Hex("abc".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void streamHashingDoesNotCloseInputStream() throws Exception {
        boolean[] closed = {false};
        InputStream in = new ByteArrayInputStream("abc".getBytes(StandardCharsets.UTF_8)) {
            @Override
            public void close() {
                closed[0] = true;
            }
        };
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                FileHashing.sha256Hex(in));
        assertEquals(false, closed[0]);
    }

    @Test
    void copyAndSha256WritesIdenticalBytesInSinglePass() throws Exception {
        byte[] data = new byte[200_000];
        for (int i = 0; i < data.length; i++) {
            data[i] = (byte) (i * 31);
        }
        Path target = tempDir.resolve("copy.bin");
        String hash = FileHashing.copyAndSha256(new ByteArrayInputStream(data), target);
        assertEquals(FileHashing.sha256Hex(data), hash);
        assertEquals(FileHashing.sha256Hex(target), hash);
        assertEquals(data.length, Files.size(target));
        assertEquals(true, java.util.Arrays.equals(data, Files.readAllBytes(target)));
    }

    @Test
    void sha256OfFileMatchesStringHash() throws Exception {
        Path file = tempDir.resolve("sample.txt");
        Files.writeString(file, "abc", StandardCharsets.UTF_8);
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                FileHashing.sha256Hex(file));
    }

    @Test
    void differentContentProducesDifferentHash() {
        assertNotEquals(FileHashing.sha256Hex("abc"), FileHashing.sha256Hex("abd"));
    }
}
