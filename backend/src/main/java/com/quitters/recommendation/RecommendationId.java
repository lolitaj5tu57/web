package com.quitters.recommendation;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class RecommendationId implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "recommended_user_id")
    private Long recommendedUserId;

    protected RecommendationId() {
    }

    public RecommendationId(Long userId, Long recommendedUserId) {
        this.userId = userId;
        this.recommendedUserId = recommendedUserId;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getRecommendedUserId() {
        return recommendedUserId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof RecommendationId that)) {
            return false;
        }
        return Objects.equals(userId, that.userId)
                && Objects.equals(recommendedUserId, that.recommendedUserId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, recommendedUserId);
    }
}
