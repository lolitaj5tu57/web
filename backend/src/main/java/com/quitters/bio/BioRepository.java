package com.quitters.bio;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BioRepository extends JpaRepository<BioEntity, Long> {
    List<BioEntity> findAllByCityId(Long cityId);
}
