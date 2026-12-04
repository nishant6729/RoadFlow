package com.roadflow.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "inspections")
public class Inspection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rfi_id")
    private Rfi rfi;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspector_id")
    private User inspector;

    @Column(name = "inspected_at", nullable = false)
    private Instant inspectedAt = Instant.now();

    /** PASS / FAIL / PARTIAL */
    @Column(nullable = false, length = 20)
    private String result;

    @Column(length = 1000)
    private String remarks;

    public Inspection() {
    }

    public Inspection(Rfi rfi, User inspector, String result, String remarks) {
        this.rfi = rfi;
        this.inspector = inspector;
        this.result = result;
        this.remarks = remarks;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Rfi getRfi() { return rfi; }
    public void setRfi(Rfi rfi) { this.rfi = rfi; }
    public User getInspector() { return inspector; }
    public void setInspector(User inspector) { this.inspector = inspector; }
    public Instant getInspectedAt() { return inspectedAt; }
    public void setInspectedAt(Instant inspectedAt) { this.inspectedAt = inspectedAt; }
    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
