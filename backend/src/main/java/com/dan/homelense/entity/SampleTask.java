package com.dan.homelense.entity;

import jakarta.persistence.*;

@Entity
public class SampleTask {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Version public long revision;
    @Column(nullable = false, length = 120) public String title;
    @Lob @Column(nullable = false, length = Integer.MAX_VALUE) public String notes;
    @Lob @Column(length = Integer.MAX_VALUE) public String notesFormat;
}
