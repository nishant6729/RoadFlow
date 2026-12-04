package com.roadflow.dto;

import com.roadflow.model.Layer;

public class LayerDto {
    private Long id;
    private String name;
    private String code;
    private int orderIndex;

    public static LayerDto from(Layer l) {
        LayerDto d = new LayerDto();
        d.id = l.getId();
        d.name = l.getName();
        d.code = l.getCode();
        d.orderIndex = l.getOrderIndex();
        return d;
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
