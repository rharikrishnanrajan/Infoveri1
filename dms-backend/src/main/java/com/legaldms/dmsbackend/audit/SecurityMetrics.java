package com.legaldms.dmsbackend.audit;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
public class SecurityMetrics {

    private final Counter loginSuccess;
    private final Counter loginFailure;
    private final Counter documentUploads;
    private final Counter integrityFailures;
    private final Counter accessDenials;

    public SecurityMetrics(MeterRegistry meterRegistry) {
        this.loginSuccess = Counter.builder("infoveri.auth.logins")
                .tag("outcome", "success")
                .description("Successful login attempts")
                .register(meterRegistry);
        this.loginFailure = Counter.builder("infoveri.auth.logins")
                .tag("outcome", "failure")
                .description("Failed login attempts")
                .register(meterRegistry);
        this.documentUploads = Counter.builder("infoveri.documents.uploads")
                .description("Document and version uploads")
                .register(meterRegistry);
        this.integrityFailures = Counter.builder("infoveri.documents.integrity_failures")
                .description("Document integrity verification failures")
                .register(meterRegistry);
        this.accessDenials = Counter.builder("infoveri.security.access_denials")
                .description("Access denied events")
                .register(meterRegistry);
    }

    public void recordLoginSuccess() {
        loginSuccess.increment();
    }

    public void recordLoginFailure() {
        loginFailure.increment();
    }

    public void recordDocumentUpload() {
        documentUploads.increment();
    }

    public void recordIntegrityFailure() {
        integrityFailures.increment();
    }

    public void recordAccessDenial() {
        accessDenials.increment();
    }
}
