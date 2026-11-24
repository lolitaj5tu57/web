package com.quitters.bio;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BioRepository extends JpaRepository<BioEntity, Long> {
    List<BioEntity> findAllByCityId(Long cityId);

    /** GPS takes priority over city centre; geography distances are measured in metres. */
    @Query(value = """
            SELECT candidate.*
            FROM bios candidate
            JOIN cities candidate_city ON candidate_city.id = candidate.city_id
            LEFT JOIN user_locations candidate_location
                ON candidate_location.user_id = candidate.user_id
            JOIN bios viewer ON viewer.user_id = :userId
            JOIN cities viewer_city ON viewer_city.id = viewer.city_id
            LEFT JOIN user_locations viewer_location ON viewer_location.user_id = viewer.user_id
            WHERE candidate.user_id <> :userId
              AND ST_DWithin(
                  COALESCE(candidate_location.location, candidate_city.location),
                  COALESCE(viewer_location.location, viewer_city.location),
                  LEAST(COALESCE(candidate_location.max_radius_km, 25),
                        COALESCE(viewer_location.max_radius_km, 25)) * 1000.0
              )
            """, nativeQuery = true)
    List<BioEntity> findWithinMutualRadius(@Param("userId") Long userId);
}
