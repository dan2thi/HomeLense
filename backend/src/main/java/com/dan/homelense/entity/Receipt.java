package com.dan.homelense.entity;

import jakarta.persistence.*;

@Entity
public class Receipt {
    @Id public Long id;
    @Lob @Column(name = "file_bytes", length = Integer.MAX_VALUE) public byte[] bytes;
}
