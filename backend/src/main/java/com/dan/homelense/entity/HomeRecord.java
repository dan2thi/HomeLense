package com.dan.homelense.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.math.BigDecimal;

@Entity
public class HomeRecord extends PerHouse {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String kind, title, category, provider, unit, fileName;
    public LocalDate recorded;
    @Column(precision = 12, scale = 2) public BigDecimal amount;
    @Column(precision=16, scale=4) public BigDecimal usageValue;
    @Column(length=1500) public String notes;
    public boolean archived;
}
