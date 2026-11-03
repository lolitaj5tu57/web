package com.quitters.location;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CityRepository extends JpaRepository<CityEntity, Long> {
    List<CityEntity> findAllByOrderByNameAsc();
}
