package com.quitters.recommendation;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DismissalRepository extends JpaRepository<DismissalEntity, DismissalId> {
    boolean existsByIdUserIdAndIdDismissedUserId(Long userId, Long dismissedUserId);
}
