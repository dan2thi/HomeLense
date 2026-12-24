package com.dan.homelense.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
public class Appliance extends PerHouse {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String name, model, serial;
    @Column(nullable = false, length = 120) public String groupName;
    public LocalDate purchased, warranty;
    @Lob @Column(length = Integer.MAX_VALUE) public String notes;
    @Lob @Column(length = Integer.MAX_VALUE) public String notesFormat;
    public boolean retired;
}
