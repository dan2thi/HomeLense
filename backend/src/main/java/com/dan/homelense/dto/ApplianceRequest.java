package com.dan.homelense.dto;

import java.time.LocalDate;

public record ApplianceRequest(Long id, String name, String groupName, String model, String serial,
                               LocalDate purchased, LocalDate warranty, String notes, String notesFormat,
                               Boolean retired) {}
