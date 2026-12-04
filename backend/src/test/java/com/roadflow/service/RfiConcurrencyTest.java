package com.roadflow.service;

import com.roadflow.dto.CreateRfiRequest;
import com.roadflow.dto.RfiDto;
import com.roadflow.exception.ApiException;
import com.roadflow.model.*;
import com.roadflow.repository.*;
import com.roadflow.util.Chainage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/**
 * Concurrency + repository integration test against an in-memory H2 database
 * (Flyway disabled, Hibernate creates the schema). The production database is
 * PostgreSQL; the same entities/mappings are used. Docker is not available on
 * this VM, so Testcontainers was not used — see BACKEND_NOTES.md.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:roadflow-test;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;LOCK_TIMEOUT=10000",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.globally_quoted_identifiers=true"
})
class RfiConcurrencyTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private RfiRepository rfiRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PackageRepository packageRepository;

    @Autowired
    private LayerRepository layerRepository;

    @Autowired
    private PackageAssignmentRepository assignmentRepository;

    @Autowired
    private ApprovedSegmentRepository approvedSegmentRepository;

    @Autowired
    private RejectedSegmentRepository rejectedSegmentRepository;

    @Autowired
    private InspectionRepository inspectionRepository;

    @Autowired
    private PlatformTransactionManager txManager;

    private TransactionTemplate txTemplate() {
        return new TransactionTemplate(txManager);
    }

    private RfiService realService() {
        return new RfiService(rfiRepository, packageRepository, layerRepository, userRepository,
                assignmentRepository, approvedSegmentRepository, rejectedSegmentRepository,
                inspectionRepository, new ChainageService(), mock(AuditService.class));
    }

    /**
     * Seed a package + assigned contractor in a COMMITTED transaction, so the
     * concurrent worker transactions can see them. Returns
     * {packageId, layerId, contractorId, layerCreatedFlag}. The Embankment
     * layer is shared across tests (reused when it already exists) and deleted
     * again by {@link #cleanupPackage} when this test created it — otherwise
     * the committed layer would collide with the unique code/order_index of
     * the layer {@code persistedRfi()} creates in the other tests.
     */
    private long[] seedPackageWithContractor(String code) {
        return txTemplate().execute(status -> {
            User contractor = new User("con-" + code.toLowerCase() + "@test.in", "hash",
                    "Test Contractor", Role.CONTRACTOR, "Test Infra");
            userRepository.save(contractor);
            RoadPackage pkg = new RoadPackage(code, "Test Package", 0, 20000);
            packageRepository.save(pkg);
            Layer existing = layerRepository.findAll().stream()
                    .filter(l -> l.getOrderIndex() == 1).findFirst().orElse(null);
            Layer layer;
            long layerCreated;
            if (existing != null) {
                layer = existing;
                layerCreated = 0;
            } else {
                layer = layerRepository.save(new Layer("Embankment", "EMB", 1));
                layerCreated = 1;
            }
            assignmentRepository.save(new PackageAssignment(pkg, contractor, "CONTRACTOR"));
            return new long[]{pkg.getId(), layer.getId(), contractor.getId(), layerCreated};
        });
    }

    private void cleanupPackage(long pkgId, long layerId, boolean deleteLayer) {
        txTemplate().executeWithoutResult(status -> {
            for (Rfi r : rfiRepository.findByRoadPackageId(pkgId)) {
                rfiRepository.delete(r);
            }
            for (PackageAssignment a : assignmentRepository.findByRoadPackageId(pkgId)) {
                assignmentRepository.delete(a);
            }
            packageRepository.findById(pkgId).ifPresent(packageRepository::delete);
            if (deleteLayer) {
                layerRepository.findById(layerId).ifPresent(layerRepository::delete);
            }
        });
    }

    private CreateRfiRequest createReq(long pkgId, long layerId, int start, int end) {
        CreateRfiRequest req = new CreateRfiRequest();
        req.setPackageId(pkgId);
        req.setLayerId(layerId);
        req.setStartChainage(Chainage.format(start));
        req.setEndChainage(Chainage.format(end));
        req.setDescription("concurrency test");
        return req;
    }

    private Rfi persistedRfi() {
        User contractor = new User("con@test.in", "hash", "Test Contractor", Role.CONTRACTOR, "Test Infra");
        em.persist(contractor);
        RoadPackage pkg = new RoadPackage("PKG-T", "Test Package", 0, 20000);
        em.persist(pkg);
        Layer layer = new Layer("Embankment", "EMB", 1);
        em.persist(layer);
        Rfi rfi = new Rfi();
        rfi.setRfiNumber("PKG-T/EMB/0001/R0");
        rfi.setRoadPackage(pkg);
        rfi.setLayer(layer);
        rfi.setSequenceNo(1);
        rfi.setRevision(0);
        rfi.setStatus(RfiStatus.DRAFT);
        rfi.setStartChainageM(0);
        rfi.setEndChainageM(5000);
        rfi.setCreatedBy(contractor);
        em.persist(rfi);
        em.flush();
        em.clear();
        return rfi;
    }

    @Test
    void concurrentApproveSecondSaveFailsWithOptimisticLock() {
        Rfi rfi = persistedRfi();

        // Two "users" load the same version of the RFI. Both copies must be
        // DETACHED: findById twice in one persistence context returns the
        // same managed instance (first-level cache), so without detach the
        // second save would just re-save the already-bumped instance and no
        // optimistic-lock conflict could ever occur.
        Rfi first = rfiRepository.findById(rfi.getId()).orElseThrow();
        em.detach(first);
        Rfi second = rfiRepository.findById(rfi.getId()).orElseThrow();
        em.detach(second);
        assertEquals(first.getVersion(), second.getVersion());

        // First approve succeeds and bumps @Version.
        first.setStatus(RfiStatus.APPROVED);
        rfiRepository.saveAndFlush(first);

        // Second approve on the stale copy must fail with optimistic locking.
        second.setStatus(RfiStatus.APPROVED);
        assertThrows(OptimisticLockingFailureException.class,
                () -> rfiRepository.saveAndFlush(second));
    }

    @Test
    void versionIncrementsOnSave() {
        Rfi rfi = persistedRfi();
        Rfi loaded = rfiRepository.findById(rfi.getId()).orElseThrow();
        Long v0 = loaded.getVersion();
        loaded.setStatus(RfiStatus.SUBMITTED);
        Rfi saved = rfiRepository.saveAndFlush(loaded);
        assertNotNull(saved.getVersion());
        assertTrue(saved.getVersion() > v0);
    }

    @Test
    void rfiNumberUniqueConstraintEnforced() {
        Rfi first = persistedRfi();
        assertNotNull(first.getId());
        Rfi duplicate = new Rfi();
        duplicate.setRfiNumber("PKG-T/EMB/0001/R0");
        duplicate.setRoadPackage(first.getRoadPackage());
        duplicate.setLayer(first.getLayer());
        duplicate.setSequenceNo(1);
        duplicate.setRevision(0);
        duplicate.setStatus(RfiStatus.DRAFT);
        duplicate.setStartChainageM(5000);
        duplicate.setEndChainageM(10000);
        duplicate.setCreatedBy(first.getCreatedBy());
        assertThrows(Exception.class, () -> {
            em.persist(duplicate);
            em.flush();
        });
    }

    // --- (C) concurrent creation through the real service -------------------
    // These tests run WITHOUT the @DataJpaTest surrounding transaction
    // (NOT_SUPPORTED): the seed data must be committed for the worker
    // transactions to see it, and each worker runs in its own transaction
    // via TransactionTemplate. The CountDownLatch releases all workers at
    // once so the requests genuinely overlap; without the package-row lock
    // in RfiService.create, the sequence-number test would intermittently
    // fail on the (package, layer, sequence, revision) unique constraint
    // and the overlap test would intermittently create both RFIs.

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentCreatesGetDistinctSequenceNumbers() throws Exception {
        long[] ids = seedPackageWithContractor("PKG-C1");
        long pkgId = ids[0], layerId = ids[1], contractorId = ids[2];
        boolean layerCreated = ids[3] == 1;
        RfiService service = realService();
        try {
            int threads = 5;
            ExecutorService pool = Executors.newFixedThreadPool(threads);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<RfiDto>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                final int s = i * 1000, e = s + 1000;
                futures.add(pool.submit(() -> {
                    start.await();
                    return txTemplate().execute(status -> {
                        User creator = userRepository.findById(contractorId).orElseThrow();
                        return service.create(createReq(pkgId, layerId, s, e), creator);
                    });
                }));
            }
            start.countDown();
            List<RfiDto> created = new ArrayList<>();
            for (Future<RfiDto> f : futures) {
                created.add(f.get(30, TimeUnit.SECONDS));
            }
            pool.shutdown();
            assertEquals(threads, created.size());
            assertEquals(threads, created.stream().map(RfiDto::getRfiNumber).distinct().count(),
                    "RFI numbers must be unique: " + created.stream().map(RfiDto::getRfiNumber).toList());
            assertEquals(threads, created.stream().map(RfiDto::getSequenceNo).distinct().count(),
                    "sequence numbers must be unique");
            assertEquals(List.of(1, 2, 3, 4, 5),
                    created.stream().map(RfiDto::getSequenceNo).sorted().toList());
        } finally {
            cleanupPackage(pkgId, layerId, layerCreated);
        }
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentOverlappingCreatesOnlyOneSucceeds() throws Exception {
        long[] ids = seedPackageWithContractor("PKG-C2");
        long pkgId = ids[0], layerId = ids[1], contractorId = ids[2];
        boolean layerCreated = ids[3] == 1;
        RfiService service = realService();
        try {
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<RfiDto>> futures = new ArrayList<>();
            int[][] ranges = {{0, 1000}, {500, 1500}};
            for (int[] range : ranges) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return txTemplate().execute(status -> {
                        User creator = userRepository.findById(contractorId).orElseThrow();
                        return service.create(createReq(pkgId, layerId, range[0], range[1]), creator);
                    });
                }));
            }
            start.countDown();
            int ok = 0, conflicts = 0;
            for (Future<RfiDto> f : futures) {
                try {
                    f.get(30, TimeUnit.SECONDS);
                    ok++;
                } catch (ExecutionException e) {
                    assertInstanceOf(ApiException.class, e.getCause());
                    assertEquals(409, ((ApiException) e.getCause()).getStatus().value());
                    conflicts++;
                }
            }
            pool.shutdown();
            assertEquals(1, ok, "exactly one overlapping create must succeed");
            assertEquals(1, conflicts, "the other must fail with 409");
            int persisted = txTemplate().execute(s ->
                    rfiRepository.findByRoadPackageIdAndLayerId(pkgId, layerId).size());
            assertEquals(1, persisted, "exactly one RFI must be persisted");
        } finally {
            cleanupPackage(pkgId, layerId, layerCreated);
        }
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentResubmitsCreateOnlyOneRevision() throws Exception {
        long[] ids = seedPackageWithContractor("PKG-C3");
        long pkgId = ids[0], layerId = ids[1], contractorId = ids[2];
        boolean layerCreated = ids[3] == 1;
        long rfiId = txTemplate().execute(status -> {
            RoadPackage pkg = packageRepository.findById(pkgId).orElseThrow();
            Layer layer = layerRepository.findById(layerId).orElseThrow();
            User contractor = userRepository.findById(contractorId).orElseThrow();
            Rfi rfi = new Rfi();
            rfi.setRfiNumber("PKG-C3/EMB/0001/R0");
            rfi.setRoadPackage(pkg);
            rfi.setLayer(layer);
            rfi.setSequenceNo(1);
            rfi.setRevision(0);
            rfi.setStatus(RfiStatus.REJECTED);
            rfi.setStartChainageM(0);
            rfi.setEndChainageM(1000);
            rfi.setCreatedBy(contractor);
            return rfiRepository.save(rfi).getId();
        });
        RfiService service = realService();
        try {
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<RfiDto>> futures = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return txTemplate().execute(status -> {
                        User creator = userRepository.findById(contractorId).orElseThrow();
                        return service.resubmit(rfiId, creator);
                    });
                }));
            }
            start.countDown();
            int ok = 0, conflicts = 0;
            for (Future<RfiDto> f : futures) {
                try {
                    RfiDto dto = f.get(30, TimeUnit.SECONDS);
                    assertEquals("PKG-C3/EMB/0001/R1", dto.getRfiNumber());
                    assertEquals(RfiStatus.SUBMITTED, dto.getStatus());
                    ok++;
                } catch (ExecutionException e) {
                    assertInstanceOf(ApiException.class, e.getCause());
                    assertEquals(409, ((ApiException) e.getCause()).getStatus().value());
                    conflicts++;
                }
            }
            pool.shutdown();
            assertEquals(1, ok, "exactly one resubmit must succeed");
            assertEquals(1, conflicts, "the other must fail with 409");
            boolean r1Exists = txTemplate().execute(s ->
                    rfiRepository.findByRfiNumber("PKG-C3/EMB/0001/R1").isPresent());
            assertTrue(r1Exists, "exactly one R1 must exist");
        } finally {
            cleanupPackage(pkgId, layerId, layerCreated);
        }
    }
}
