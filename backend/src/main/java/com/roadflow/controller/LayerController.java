package com.roadflow.controller;

import com.roadflow.dto.ApiResponse;
import com.roadflow.dto.LayerDto;
import com.roadflow.repository.LayerRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/layers")
public class LayerController {

    private final LayerRepository layerRepository;

    public LayerController(LayerRepository layerRepository) {
        this.layerRepository = layerRepository;
    }

    @GetMapping
    public ApiResponse<List<LayerDto>> list() {
        List<LayerDto> layers = layerRepository.findAll().stream()
                .sorted((a, b) -> Integer.compare(a.getOrderIndex(), b.getOrderIndex()))
                .map(LayerDto::from)
                .toList();
        return ApiResponse.ok(layers);
    }
}
