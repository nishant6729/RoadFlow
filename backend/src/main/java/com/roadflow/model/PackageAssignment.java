package com.roadflow.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "package_assignments",
        uniqueConstraints = @UniqueConstraint(columnNames = {"package_id", "user_id", "assignment_role"}))
public class PackageAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "package_id")
    private RoadPackage roadPackage;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    /** CONTRACTOR or ENGINEER (the role this person plays on this package). */
    @Column(name = "assignment_role", nullable = false, length = 20)
    private String assignmentRole;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public PackageAssignment() {
    }

    public PackageAssignment(RoadPackage roadPackage, User user, String assignmentRole) {
        this.roadPackage = roadPackage;
        this.user = user;
        this.assignmentRole = assignmentRole;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public RoadPackage getRoadPackage() { return roadPackage; }
    public void setRoadPackage(RoadPackage roadPackage) { this.roadPackage = roadPackage; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getAssignmentRole() { return assignmentRole; }
    public void setAssignmentRole(String assignmentRole) { this.assignmentRole = assignmentRole; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
