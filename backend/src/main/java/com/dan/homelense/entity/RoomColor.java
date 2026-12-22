package com.dan.homelense.entity;
import jakarta.persistence.*;

@Entity
public class RoomColor {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false) public long roomId, paintId;
    @Column(nullable = false, length = 120) public String surface, surfaceLabel;
    @Column(nullable = false) public int sortOrder;
}
