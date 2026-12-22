package com.dan.homelense.dto;
public record PaintRequest(Long id, String nickname, String brand, String colorName,
                           String colorCode, String finish, String notes) {}
