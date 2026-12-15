package com.legaldms.dmsbackend.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SignatureVerifierTest {

    private static final String SHA256_HEX =
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    private static KeyPair rsaKeyPair;
    private static KeyPair ecKeyPair;
    private final SignatureVerifier verifier = new SignatureVerifier();

    @BeforeAll
    static void generateKeys() throws Exception {
        KeyPairGenerator rsaGenerator = KeyPairGenerator.getInstance("RSA");
        rsaGenerator.initialize(2048);
        rsaKeyPair = rsaGenerator.generateKeyPair();

        KeyPairGenerator ecGenerator = KeyPairGenerator.getInstance("EC");
        ecGenerator.initialize(new ECGenParameterSpec("secp256r1"));
        ecKeyPair = ecGenerator.generateKeyPair();
    }

    private static String sign(String algorithm, PrivateKey key, String data) throws Exception {
        Signature signer = Signature.getInstance(algorithm);
        signer.initSign(key);
        signer.update(data.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(signer.sign());
    }

    private static String rawPublicKey(KeyPair keyPair) {
        return Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded());
    }

    private static String pemPublicKey(KeyPair keyPair) {
        String body = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.UTF_8))
                .encodeToString(keyPair.getPublic().getEncoded());
        return "-----BEGIN PUBLIC KEY-----\n" + body + "\n-----END PUBLIC KEY-----\n";
    }

    @Test
    void verifiesRsaSignatureOverSha256Hex() throws Exception {
        String signature = sign("SHA256withRSA", rsaKeyPair.getPrivate(), SHA256_HEX);
        assertTrue(verifier.verify(SHA256_HEX, signature, rawPublicKey(rsaKeyPair)));
        assertTrue(verifier.verify(SHA256_HEX, signature, pemPublicKey(rsaKeyPair)));
    }

    @Test
    void verifiesEcdsaSignatureOverSha256Hex() throws Exception {
        String signature = sign("SHA256withECDSA", ecKeyPair.getPrivate(), SHA256_HEX);
        assertTrue(verifier.verify(SHA256_HEX, signature, rawPublicKey(ecKeyPair)));
        assertTrue(verifier.verify(SHA256_HEX, signature, pemPublicKey(ecKeyPair)));
    }

    @Test
    void rejectsSignatureForDifferentHash() throws Exception {
        String signature = sign("SHA256withRSA", rsaKeyPair.getPrivate(), SHA256_HEX);
        String otherHash = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";
        assertFalse(verifier.verify(otherHash, signature, rawPublicKey(rsaKeyPair)));
        String ecSignature = sign("SHA256withECDSA", ecKeyPair.getPrivate(), SHA256_HEX);
        assertFalse(verifier.verify(otherHash, ecSignature, rawPublicKey(ecKeyPair)));
    }

    @Test
    void rejectsSignatureFromDifferentKey() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair other = generator.generateKeyPair();
        String signature = sign("SHA256withRSA", other.getPrivate(), SHA256_HEX);
        assertFalse(verifier.verify(SHA256_HEX, signature, rawPublicKey(rsaKeyPair)));
    }

    @Test
    void rejectsMalformedInputs() throws Exception {
        String signature = sign("SHA256withRSA", rsaKeyPair.getPrivate(), SHA256_HEX);
        assertFalse(verifier.verify(null, signature, rawPublicKey(rsaKeyPair)));
        assertFalse(verifier.verify("", signature, rawPublicKey(rsaKeyPair)));
        assertFalse(verifier.verify(SHA256_HEX, null, rawPublicKey(rsaKeyPair)));
        assertFalse(verifier.verify(SHA256_HEX, "not base64!!!", rawPublicKey(rsaKeyPair)));
        assertFalse(verifier.verify(SHA256_HEX, Base64.getEncoder().encodeToString(new byte[0]),
                rawPublicKey(rsaKeyPair)));
        assertFalse(verifier.verify(SHA256_HEX, signature, "not a key"));
        assertFalse(verifier.verify(SHA256_HEX, signature, rawPublicKey(ecKeyPair)));
    }

    @Test
    void validatesPublicKeys() {
        assertTrue(verifier.isValidPublicKey(rawPublicKey(rsaKeyPair)));
        assertTrue(verifier.isValidPublicKey(pemPublicKey(rsaKeyPair)));
        assertTrue(verifier.isValidPublicKey(rawPublicKey(ecKeyPair)));
        assertFalse(verifier.isValidPublicKey(null));
        assertFalse(verifier.isValidPublicKey(""));
        assertFalse(verifier.isValidPublicKey("bm90IGEga2V5"));
    }
}
