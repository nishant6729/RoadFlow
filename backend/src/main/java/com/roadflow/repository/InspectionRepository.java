package com.roadflow.repository;

import com.roadflow.model.Inspection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InspectionRepository extends JpaRepository<Inspection, Long> {
    List<Inspection> findByRfiIdOrderByInspectedAtDesc(Long rfiId);
}
