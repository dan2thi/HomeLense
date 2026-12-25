package com.dan.homelense.entity;

import jakarta.persistence.*;

@Entity
public class House {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Version public long revision;
    public String name="My home";
    public String zone="America/Regina";
    @Column(length=1500) public String details="";
    public String address, propertyType;
    public Integer yearBuilt;
    @ElementCollection(fetch=FetchType.EAGER)
    @CollectionTable(name="house_attributes", joinColumns=@JoinColumn(name="home_id"))
    @MapKeyColumn(name="setting_name", length=48)
    @Column(name="setting_text", length=300)
    public java.util.Map<String, String> attributes=new java.util.LinkedHashMap<>();
    @ElementCollection(fetch=FetchType.EAGER)
    @CollectionTable(name="home_group_names", joinColumns=@JoinColumn(name="house_id"))
    @MapKeyColumn(name="original_name", length=120)
    @Column(name="display_name", length=120)
    public java.util.Map<String, String> groupNames=new java.util.LinkedHashMap<>();
    @Lob @Column(length = Integer.MAX_VALUE) public String coverPhoto;
    public boolean configured;
    @Column(nullable=false) public boolean vehicle;
    public long changes;
}
