package com.dan.homelense.entity;

import jakarta.persistence.*;

@MappedSuperclass
public abstract class PerHouse {
    @Column(nullable = false)
    public long houseId;
}
