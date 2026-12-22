package com.dan.homelense.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecordRequest(Long id, String kind, String title, LocalDate recorded,
                            String category, String provider, String unit, String notes,
                            BigDecimal amount, BigDecimal usageValue, Boolean archived) {}

