package com.quitters.recommendation;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "dismissals")
public class DismissalEntity {
    @EmbeddedId
    private DismissalId id;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public DismissalEntity(Long userId, Long dismissedUserId) {
        this.id = new DismissalId(userId, dismissedUserId);
    }

    protected DismissalEntity() {
    }

    public DismissalId getId() {
        return id;
    }

    public void setId(DismissalId id) {
        this.id = id;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
