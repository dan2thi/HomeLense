package com.dan.homelense.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
public class UtilityBill extends PerHouse {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, length = 16) public String kind;
    @Column(nullable = false) public LocalDate periodStart, periodEnd;
    @Column(name = "usage_value", nullable = false, precision = 16, scale = 4) public BigDecimal usage;
    @Column(nullable = false, length = 8) public String unit;
    @Column(precision = 12, scale = 2) public BigDecimal electricityCost, waterCost, sewerCost, infrastructureCost;
    @Column(length = 150) public String fileName;
}
