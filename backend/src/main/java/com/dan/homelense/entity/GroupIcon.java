package com.dan.homelense.entity;

import jakarta.persistence.*;

@Entity
public class GroupIcon extends PerHouse {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, length = 120) public String groupName;
    @Lob @Column(name = "file_bytes", nullable = false, length = Integer.MAX_VALUE)
    public byte[] bytes;
}
