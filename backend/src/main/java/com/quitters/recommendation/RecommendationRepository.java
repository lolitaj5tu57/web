package com.quitters.recommendation;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecommendationRepository
        extends JpaRepository<RecommendationEntity, RecommendationId> {
    List<RecommendationEntity> findTop10ByIdUserIdOrderByScoreDescIdRecommendedUserIdAsc(
            Long userId);

    boolean existsByIdUserIdAndIdRecommendedUserId(Long userId, Long recommendedUserId);

    void deleteByIdUserIdAndIdRecommendedUserId(Long userId, Long recommendedUserId);

    void deleteAllByIdUserId(Long userId);

    // one DELETE statement, so the new list can be saved right after with the same ids
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM RecommendationEntity row WHERE row.id.userId = :userId")
    int deleteAllForUser(@Param("userId") Long userId);
}
