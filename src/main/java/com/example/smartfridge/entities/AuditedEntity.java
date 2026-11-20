package com.example.smartfridge.entities;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;
import org.javers.core.metamodel.annotation.DiffIgnore;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

/**
 * Columns every editable household entity shares: an optimistic-locking version and audit timestamps that
 * are filled in automatically. None of them are part of the JaVers change history.
 */
@Getter
@Setter
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class AuditedEntity {

    @Version
    @Column(nullable = false)
    @DiffIgnore
    private Long version;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    @DiffIgnore
    private Instant createdAt;

    @LastModifiedDate
    @Column(nullable = false)
    @DiffIgnore
    private Instant updatedAt;

    @CreatedBy
    @Column(updatable = false)
    @DiffIgnore
    private String createdBy;
}
