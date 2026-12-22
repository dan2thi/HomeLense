package com.dan.homelense.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Completion(LocalDate done, String who, String notes, BigDecimal cost, Integer minutes) {}
