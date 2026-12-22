package com.dan.homelense.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
public class Appliance extends PerHouse {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String name, model, serial, area;
    public LocalDate purchased, warranty;
    @Column(length=1500) public String notes;
    public boolean retired;
}
