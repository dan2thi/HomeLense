package com.dan.homelense.dto;

import java.time.LocalDate;

public record TaskRequest(Long id, String title, String groupName, LocalDate due, String unitName,
                          int intervalCount, String timing, Long applianceId, String approach,
                          String notes, String notesFormat, Boolean archived,
                          Integer seasonMask) {}
