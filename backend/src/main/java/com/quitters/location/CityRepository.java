package com.quitters.location;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CityRepository extends JpaRepository<CityEntity, Long> {
    List<CityEntity> findAllByOrderByNameAsc();

    Optional<CityEntity> findByName(String name);
}
