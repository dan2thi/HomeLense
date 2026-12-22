package com.dan.homelense.entity;
import jakarta.persistence.*;

@Entity
public class PaintPhoto {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false) public long paintId;
    @Column(nullable = false, length = 150) public String fileName;
    @Column(nullable = false, length = 40) public String mediaType;
    @Lob @Column(name = "file_bytes", nullable = false, length = Integer.MAX_VALUE)
    public byte[] bytes;
}
