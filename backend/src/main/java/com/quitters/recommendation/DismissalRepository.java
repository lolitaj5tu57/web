package com.quitters.recommendation;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DismissalRepository extends JpaRepository<DismissalEntity, DismissalId> {
    boolean existsByIdUserIdAndIdDismissedUserId(Long userId, Long dismissedUserId);

    // dismissals in either direction: mine and the ones against me
    @Query("""
            SELECT dismissal FROM DismissalEntity dismissal
            WHERE dismissal.id.userId = :userId OR dismissal.id.dismissedUserId = :userId
            """)
    List<DismissalEntity> findAllInvolving(@Param("userId") Long userId);
}
