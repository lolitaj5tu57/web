package com.quitters.bio;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BioRepository extends JpaRepository<BioEntity, Long> {
}
