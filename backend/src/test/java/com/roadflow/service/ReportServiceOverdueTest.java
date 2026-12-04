package com.roadflow.service;

import com.roadflow.dto.OverdueRfiDto;
import com.roadflow.model.*;
import com.roadflow.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * (E) Overdue must be measured from submittedAt, not updatedAt.
 * Runs against real H2 so the JPQL in RfiRepository.findOverdue is exercised,
 * not a mock of it. The discriminating cases:
 * - SUBMITTED 50 h ago but edited 1 h ago -> overdue (updatedAt must not save it).
 * - SUBMITTED 1 h ago but last edited 50 h ago -> NOT overdue (updatedAt must not condemn it).
 * - SCHEDULED 49 h after submission but scheduled (updatedAt) 1 h ago -> overdue:
 *   scheduling the inspection must not reset the 48 h clock.
 * - DRAFT / APPROVED with old timestamps -> never overdue (status filter).
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:roadflow-overdue;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.globally_quoted_identifiers=true"
})
class ReportServiceOverdueTest {

    @Autowired
    private RfiRepository rfiRepository;

    @Autowired
    private PackageRepository packageRepository;

    @Autowired
    private LayerRepository layerRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ApprovedSegmentRepository approvedSegmentRepository;

    @Autowired
    private PlatformTransactionManager txManager;

    private TransactionTemplate txTemplate() {
        return new TransactionTemplate(txManager);
    }

    private ReportService reportService() {
        return new ReportService(approvedSegmentRepository, layerRepository, rfiRepository,
                packageRepository, new ChainageService());
    }

    private Rfi seedRfi(RoadPackage pkg, Layer layer, User creator, String number, int seq,
                        RfiStatus status, Instant submittedAt, Instant updatedAt) {
        Rfi rfi = new Rfi();
        rfi.setRfiNumber(number);
        rfi.setRoadPackage(pkg);
        rfi.setLayer(layer);
        rfi.setSequenceNo(seq);
        rfi.setRevision(0);
        rfi.setStatus(status);
        rfi.setStartChainageM(0);
        rfi.setEndChainageM(1000);
        rfi.setCreatedBy(creator);
        rfi.setSubmittedAt(submittedAt);
        rfi.setUpdatedAt(updatedAt);
        rfi.setCreatedAt(updatedAt);
        return rfiRepository.save(rfi);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void overdueUsesSubmittedAtNotUpdatedAt() {
        Instant now = Instant.now();
        txTemplate().executeWithoutResult(status -> {
            User contractor = userRepository.save(new User("con-ov@test.in", "hash",
                    "Test Contractor", Role.CONTRACTOR, "Test Infra"));
            RoadPackage pkg = packageRepository.save(new RoadPackage("PKG-O", "Test Package", 0, 20000));
            Layer layer = layerRepository.save(new Layer("Embankment", "EMB", 1));
            // Overdue: submitted 50 h ago, edited 1 h ago.
            seedRfi(pkg, layer, contractor, "PKG-O/EMB/0001/R0", 1, RfiStatus.SUBMITTED,
                    now.minus(50, ChronoUnit.HOURS), now.minus(1, ChronoUnit.HOURS));
            // Not overdue: submitted 1 h ago, last edited 50 h ago.
            seedRfi(pkg, layer, contractor, "PKG-O/EMB/0002/R0", 2, RfiStatus.SUBMITTED,
                    now.minus(1, ChronoUnit.HOURS), now.minus(50, ChronoUnit.HOURS));
            // Overdue: submitted 49 h ago, scheduled (updated) 1 h ago.
            seedRfi(pkg, layer, contractor, "PKG-O/EMB/0003/R0", 3, RfiStatus.SCHEDULED,
                    now.minus(49, ChronoUnit.HOURS), now.minus(1, ChronoUnit.HOURS));
            // Never overdue: DRAFT and APPROVED are outside the status filter.
            seedRfi(pkg, layer, contractor, "PKG-O/EMB/0004/R0", 4, RfiStatus.DRAFT,
                    null, now.minus(100, ChronoUnit.HOURS));
            seedRfi(pkg, layer, contractor, "PKG-O/EMB/0005/R0", 5, RfiStatus.APPROVED,
                    now.minus(100, ChronoUnit.HOURS), now.minus(100, ChronoUnit.HOURS));
        });

        List<OverdueRfiDto> overdue = txTemplate().execute(s -> reportService().overdueRfIs());
        assertNotNull(overdue);
        List<String> numbers = overdue.stream().map(OverdueRfiDto::getRfiNumber).sorted().toList();
        assertEquals(List.of("PKG-O/EMB/0001/R0", "PKG-O/EMB/0003/R0"), numbers,
                "only the RFIs submitted >48 h ago are overdue, regardless of updatedAt");

        OverdueRfiDto first = overdue.stream()
                .filter(d -> d.getRfiNumber().equals("PKG-O/EMB/0001/R0")).findFirst().orElseThrow();
        assertTrue(first.getHoursWaiting() >= 49 && first.getHoursWaiting() <= 51,
                "hoursWaiting must count from submission (~50 h), was: " + first.getHoursWaiting());
        assertNotNull(first.getSubmittedAt(), "DTO must expose submittedAt");
        assertEquals(now.minus(50, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS),
                first.getSubmittedAt().truncatedTo(ChronoUnit.SECONDS));
    }
}
