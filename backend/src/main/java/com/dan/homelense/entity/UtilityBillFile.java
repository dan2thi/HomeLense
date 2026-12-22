package com.dan.homelense.entity;
import jakarta.persistence.*;

@Entity
public class UtilityBillFile {
    @Id public Long id;
    @Column(nullable = false, length = 64) public String fileHash;
    @Lob @Column(nullable = false, length = Integer.MAX_VALUE) public byte[] content;
}
