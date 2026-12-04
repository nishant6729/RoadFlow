package com.roadflow.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "packages")
public class RoadPackage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** e.g. PKG-1 */
    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 200)
    private String name;

    /** Chainage stored as integer metres. 0+000 = 0, 20+000 = 20000. */
    @Column(name = "start_chainage_m", nullable = false)
    private int startChainageM;

    @Column(name = "end_chainage_m", nullable = false)
    private int endChainageM;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public RoadPackage() {
    }

    public RoadPackage(String code, String name, int startChainageM, int endChainageM) {
        this.code = code;
        this.name = name;
        this.startChainageM = startChainageM;
        this.endChainageM = endChainageM;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getStartChainageM() { return startChainageM; }
    public void setStartChainageM(int startChainageM) { this.startChainageM = startChainageM; }
    public int getEndChainageM() { return endChainageM; }
    public void setEndChainageM(int endChainageM) { this.endChainageM = endChainageM; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
