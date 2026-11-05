package com.quitters.recommendation;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "recommendations")
public class RecommendationEntity {
    @EmbeddedId
    private RecommendationId id;

    @Column(nullable = false)
    private double score;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected RecommendationEntity() {
    }

    public RecommendationId getId() {
        return id;
    }

    public void setId(RecommendationId id) {
        this.id = id;
    }

    public Double getScore() {
        return score;
    }

    public void setScore(Double score) {
        this.score = score;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
