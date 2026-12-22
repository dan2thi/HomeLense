package com.dan.homelense.entity;

import jakarta.persistence.*;

@Entity
public class RecordFile {
    @Id public Long id;
    @Lob @Column(length = Integer.MAX_VALUE) public byte[] content;
}
