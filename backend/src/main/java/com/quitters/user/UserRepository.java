package com.quitters.user;

import com.quitters.exception.ApiException;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<UserEntity, Long> {
    Optional<UserEntity> findByEmail(String email);

    boolean existsByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT user FROM UserEntity user WHERE user.id = :userId")
    Optional<UserEntity> findByIdForUpdate(@Param("userId") Long userId);

    /**
     * Lock both users' rows until the transaction ends, lower id first. Every change about
     * a pair (request, accept, dismiss, disconnect) starts with this, and a refresh locks
     * its own user, so changes about the same two people run one after the other. The fixed
     * order means two of them can never each hold one lock and wait for the other.
     */
    default void lockPair(long a, long b) {
        findByIdForUpdate(Math.min(a, b)).orElseThrow(ApiException::notFound);
        findByIdForUpdate(Math.max(a, b)).orElseThrow(ApiException::notFound);
    }
}
