package com.dan.homelense.dto;
import java.math.BigDecimal;
public record PaintRoomRequest(Long id, String name, String floorLabel,
                               BigDecimal areaSqFt, BigDecimal ceilingFt) {}
