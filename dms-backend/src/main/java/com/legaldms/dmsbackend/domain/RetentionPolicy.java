package com.legaldms.dmsbackend.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import com.legaldms.dmsbackend.domain.type.DocumentTypeArrayType;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Type;

@Entity
@Table(name = "retention_policies")
@Getter
@Setter
@NoArgsConstructor
public class RetentionPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "name", nullable = false, unique = true)
    private String name;

    @Type(DocumentTypeArrayType.class)
    @Column(name = "applies_to", nullable = false, columnDefinition = "document_type[]")
    private DocumentType[] appliesTo;

    @Column(name = "retention_years")
    private Integer retentionYears;

    @Column(name = "keep_until_case_closed", nullable = false)
    private boolean keepUntilCaseClosed;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}
