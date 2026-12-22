package com.dan.homelense.entity;
import jakarta.persistence.*;
import java.util.List;
import com.dan.homelense.dto.PaintPhotoInfo;

@Entity
public class Paint extends PerHouse {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, length = 120) public String nickname;
    @Column(nullable = false, length = 120) public String brand, colorName, colorCode;
    @Column(nullable = false, length = 40) public String finish;
    @Column(nullable = false, length = 1500) public String notes;
    @Transient public List<PaintPhotoInfo> photos = List.of();
}
