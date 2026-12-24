package com.dan.homelense.entity;

import jakarta.persistence.*;

@Entity
public class SampleTask {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Version public long revision;
    @Column(nullable = false, length = 120) public String title;
    @Column(nullable = false, length = 1500) public String notes;
}
