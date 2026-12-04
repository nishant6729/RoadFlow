package com.roadflow.repository;

import com.roadflow.model.Layer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LayerRepository extends JpaRepository<Layer, Long> {
    Optional<Layer> findByCode(String code);
    Optional<Layer> findByOrderIndex(int orderIndex);
}
