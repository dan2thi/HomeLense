package com.dan.homelense.dto;

public record SampleTaskRequest(Long id, Long revision, String title, String notes, String notesFormat,
                                Integer intervalCount, String unitName) {}
