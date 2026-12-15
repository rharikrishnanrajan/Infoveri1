package com.legaldms.dmsbackend.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import org.springframework.stereotype.Component;

/**
 * Verifies a client-produced signature over the SHA-256 hex string of a
 * document version. Supports RSA (SHA256withRSA) and ECDSA (SHA256withECDSA)
 * public keys encoded as X.509 SubjectPublicKeyInfo (raw base64 or PEM).
 */
@Component
public class SignatureVerifier {

    private static final String RSA_ALGORITHM = "SHA256withRSA";
    private static final String EC_ALGORITHM = "SHA256withECDSA";

    public boolean verify(String sha256Hex, String base64Signature, String publicKeyText) {
        if (sha256Hex == null || sha256Hex.isBlank() || base64Signature == null || base64Signature.isBlank()) {
            return false;
        }
        try {
            PublicKey publicKey = parsePublicKey(publicKeyText);
            if (publicKey == null) {
                return false;
            }
            byte[] signatureBytes = decodeBase64(base64Signature);
            if (signatureBytes == null || signatureBytes.length == 0) {
                return false;
            }
            String algorithm = algorithmFor(publicKey);
            if (algorithm == null) {
                return false;
            }
            Signature verifier = Signature.getInstance(algorithm);
            verifier.initVerify(publicKey);
            verifier.update(sha256Hex.getBytes(StandardCharsets.UTF_8));
            return verifier.verify(signatureBytes);
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            return false;
        }
    }

    public boolean isValidPublicKey(String publicKeyText) {
        try {
            PublicKey key = parsePublicKey(publicKeyText);
            return key != null && algorithmFor(key) != null;
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            return false;
        }
    }

    public PublicKey parsePublicKey(String publicKeyText) throws GeneralSecurityException {
        if (publicKeyText == null || publicKeyText.isBlank()) {
            return null;
        }
        String stripped = publicKeyText
                .replaceAll("-----BEGIN [A-Z0-9 ]+-----", "")
                .replaceAll("-----END [A-Z0-9 ]+-----", "")
                .replaceAll("\\s+", "");
        byte[] der;
        try {
            der = Base64.getDecoder().decode(stripped);
        } catch (IllegalArgumentException ex) {
            return null;
        }
        X509EncodedKeySpec spec = new X509EncodedKeySpec(der);
        try {
            return KeyFactory.getInstance("RSA").generatePublic(spec);
        } catch (GeneralSecurityException ignored) {
            // Not an RSA key; try EC next.
        }
        try {
            return KeyFactory.getInstance("EC").generatePublic(spec);
        } catch (GeneralSecurityException ex) {
            return null;
        }
    }

    private String algorithmFor(PublicKey publicKey) {
        if ("RSA".equalsIgnoreCase(publicKey.getAlgorithm())) {
            return RSA_ALGORITHM;
        }
        if ("EC".equalsIgnoreCase(publicKey.getAlgorithm()) || "ECDSA".equalsIgnoreCase(publicKey.getAlgorithm())) {
            return EC_ALGORITHM;
        }
        return null;
    }

    private byte[] decodeBase64(String value) {
        String cleaned = value.replaceAll("\\s+", "");
        try {
            return Base64.getDecoder().decode(cleaned);
        } catch (IllegalArgumentException ex) {
            try {
                return Base64.getUrlDecoder().decode(cleaned);
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }
    }
}
