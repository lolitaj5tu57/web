package com.quitters.connection;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConnectionRepository extends JpaRepository<ConnectionEntity, Long> {
    @Query("""
            SELECT CASE WHEN COUNT(connection) > 0 THEN TRUE ELSE FALSE END
            FROM ConnectionEntity connection
            WHERE (connection.requesterId = :firstUserId
                   AND connection.addresseeId = :secondUserId)
               OR (connection.requesterId = :secondUserId
                   AND connection.addresseeId = :firstUserId)
            """)
    boolean existsBetweenUsers(
            @Param("firstUserId") Long firstUserId,
            @Param("secondUserId") Long secondUserId
    );

    @Query("""
            SELECT CASE WHEN COUNT(connection) > 0 THEN TRUE ELSE FALSE END
            FROM ConnectionEntity connection
            WHERE connection.status IN (
                com.quitters.connection.ConnectionStatus.PENDING,
                com.quitters.connection.ConnectionStatus.ACCEPTED
            )
              AND (
                (connection.requesterId = :viewerId
                 AND connection.addresseeId = :targetId)
                OR
                (connection.requesterId = :targetId
                 AND connection.addresseeId = :viewerId)
              )
            """)
    boolean existsVisibleConnectionBetweenUsers(
            @Param("viewerId") Long viewerId,
            @Param("targetId") Long targetId
    );

    List<ConnectionEntity> findAllByAddresseeIdAndStatusOrderByCreatedAtDesc(
            Long addresseeId,
            ConnectionStatus status);

    Optional<ConnectionEntity> findByIdAndAddresseeIdAndStatus(
            Long id,
            Long addresseeId,
            ConnectionStatus status);

    int deleteByIdAndAddresseeIdAndStatus(Long id, Long addresseeId, ConnectionStatus status);

    @Query("""
            SELECT connection
            FROM ConnectionEntity connection
            WHERE connection.status =
                      com.quitters.connection.ConnectionStatus.ACCEPTED
              AND (connection.requesterId = :userId
                OR connection.addresseeId = :userId)
            ORDER BY connection.createdAt DESC
            """)
    List<ConnectionEntity> findAcceptedConnectionsForUser(@Param("userId") Long userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            DELETE FROM ConnectionEntity connection
            WHERE connection.id = :connectionId
              AND connection.status =
                          com.quitters.connection.ConnectionStatus.ACCEPTED
              AND (connection.requesterId = :userId
                OR connection.addresseeId = :userId)
            """)
    int deleteAcceptedConnectionForUser(
            @Param("connectionId") Long connectionId,
            @Param("userId") Long userId);

    // every request or connection I am part of, either direction, any status
    @Query("""
            SELECT connection FROM ConnectionEntity connection
            WHERE connection.requesterId = :userId OR connection.addresseeId = :userId
            """)
    List<ConnectionEntity> findAllInvolving(@Param("userId") Long userId);

    // the request or connection row for exactly this direction (requester -> addressee)
    Optional<ConnectionEntity> findByRequesterIdAndAddresseeId(Long requesterId, Long addresseeId);
}
