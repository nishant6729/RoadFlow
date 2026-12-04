package com.roadflow.model;

import jakarta.persistence.*;

@Entity
@Table(name = "layers")
public class Layer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** e.g. Embankment, Subgrade, GSB, WMM, DBM, BC */
    @Column(nullable = false, length = 50)
    private String name;

    /** Short code used in RFI numbers, e.g. GSB. */
    @Column(nullable = false, unique = true, length = 10)
    private String code;

    /** Bottom-to-top build order: 1 Embankment … 6 BC. */
    @Column(name = "order_index", nullable = false, unique = true)
    private int orderIndex;

    public Layer() {
    }

    public Layer(String name, String code, int orderIndex) {
        this.name = name;
        this.code = code;
        this.orderIndex = orderIndex;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public int getOrderIndex() { return orderIndex; }
    public void setOrderIndex(int orderIndex) { this.orderIndex = orderIndex; }
}
