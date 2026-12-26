package com.dan.homelense.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
public class SampleTask {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Version public long revision;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 16) public ReferenceList taskList;
    @Column(nullable = false, length = 120) public String title;
    public Integer intervalCount;
    @Column(length = 16) public String unitName;
    @Lob @Column(nullable = false, length = Integer.MAX_VALUE) public String notes;
    @Lob @Column(length = Integer.MAX_VALUE) public String notesFormat;
}
