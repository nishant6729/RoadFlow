package com.roadflow.service;

import com.roadflow.dto.CreatePackageRequest;
import com.roadflow.dto.PackageDto;
import com.roadflow.exception.ApiException;
import com.roadflow.model.RoadPackage;
import com.roadflow.model.User;
import com.roadflow.repository.PackageRepository;
import com.roadflow.util.Chainage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PackageService {

    private final PackageRepository packageRepository;
    private final AuditService auditService;

    public PackageService(PackageRepository packageRepository, AuditService auditService) {
        this.packageRepository = packageRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<PackageDto> list() {
        return packageRepository.findAll().stream().map(PackageDto::from).toList();
    }

    @Transactional(readOnly = true)
    public PackageDto get(Long id) {
        return PackageDto.from(find(id));
    }

    @Transactional
    public PackageDto create(CreatePackageRequest req, User actor) {
        if (packageRepository.findByCode(req.getCode()).isPresent()) {
            throw ApiException.conflict("Package code already exists: " + req.getCode());
        }
        int start = Chainage.parse(req.getStartChainage());
        int end = Chainage.parse(req.getEndChainage());
        if (start >= end) {
            throw ApiException.badRequest("Package start chainage must be before end chainage");
        }
        RoadPackage pkg = new RoadPackage(req.getCode(), req.getName(), start, end);
        RoadPackage saved = packageRepository.save(pkg);
        auditService.log(actor, "PACKAGE_CREATED", "PACKAGE", saved.getId(), null, saved.getCode());
        return PackageDto.from(saved);
    }

    @Transactional
    public PackageDto update(Long id, CreatePackageRequest req, User actor) {
        RoadPackage pkg = find(id);
        String old = pkg.getCode() + " " + pkg.getName();
        pkg.setName(req.getName());
        int start = Chainage.parse(req.getStartChainage());
        int end = Chainage.parse(req.getEndChainage());
        if (start >= end) {
            throw ApiException.badRequest("Package start chainage must be before end chainage");
        }
        pkg.setStartChainageM(start);
        pkg.setEndChainageM(end);
        RoadPackage saved = packageRepository.save(pkg);
        auditService.log(actor, "PACKAGE_UPDATED", "PACKAGE", saved.getId(), old, saved.getCode() + " " + saved.getName());
        return PackageDto.from(saved);
    }

    @Transactional
    public PackageDto setActive(Long id, boolean active, User actor) {
        RoadPackage pkg = find(id);
        pkg.setActive(active);
        RoadPackage saved = packageRepository.save(pkg);
        auditService.log(actor, active ? "PACKAGE_ACTIVATED" : "PACKAGE_DEACTIVATED",
                "PACKAGE", saved.getId(), String.valueOf(!active), String.valueOf(active));
        return PackageDto.from(saved);
    }

    private RoadPackage find(Long id) {
        return packageRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Package not found: " + id));
    }
}
