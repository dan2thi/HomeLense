package com.dan.homelense.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.List;

@Entity
public class PaintRoom extends PerHouse {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, length = 120) public String name;
    @Column(nullable = false, length = 120) public String floorLabel;
    @Column(precision = 12, scale = 2) public BigDecimal areaSqFt;
    @Column(precision = 8, scale = 2) public BigDecimal ceilingFt;
    @Transient public List<RoomColor> colors = List.of();
}
