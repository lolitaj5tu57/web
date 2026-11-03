package com.quitters.recommendation;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecommendationRepository
        extends JpaRepository<RecommendationEntity, RecommendationId> {
    List<RecommendationEntity> findTop10ByIdUserIdOrderByScoreDescIdRecommendedUserIdAsc(
            Long userId);

    boolean existsByIdUserIdAndIdRecommendedUserId(Long userId, Long recommendedUserId);

    void deleteByIdUserIdAndIdRecommendedUserId(Long userId, Long recommendedUserId);

    void deleteAllByIdUserId(Long userId);
}
