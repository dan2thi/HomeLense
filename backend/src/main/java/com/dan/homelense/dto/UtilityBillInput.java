package com.dan.homelense.dto;
import java.math.BigDecimal;
import java.time.LocalDate;

public record UtilityBillInput(Long id, String kind, LocalDate periodStart, LocalDate periodEnd,
        BigDecimal usage, String unit, BigDecimal electricityCost, BigDecimal waterCost,
        BigDecimal sewerCost, BigDecimal infrastructureCost) {}
