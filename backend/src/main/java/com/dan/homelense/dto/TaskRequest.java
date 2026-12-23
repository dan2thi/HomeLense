package com.dan.homelense.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TaskRequest(Long id, String title, String groupName, LocalDate due, String unitName,
                          int intervalCount, String timing, Long applianceId, String approach,
                          BigDecimal budget, Integer estimate, String notes, Boolean archived,
                          Integer seasonMask) {}
