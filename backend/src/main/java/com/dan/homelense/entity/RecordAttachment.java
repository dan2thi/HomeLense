package com.dan.homelense.entity;

import jakarta.persistence.*;

@Entity
public class RecordAttachment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false) public Long recordId;
    @Column(nullable = false, length = 150) public String fileName;
    @Lob @Column(name = "file_bytes", nullable = false, length = Integer.MAX_VALUE) public byte[] bytes;
}
