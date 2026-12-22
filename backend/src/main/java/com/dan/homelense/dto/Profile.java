package com.dan.homelense.dto;

import java.util.Map;

public record Profile(String name, String zone, String details,
                      String address, String propertyType, Integer yearBuilt,
                      Map<String, String> attributes, String coverPhoto) {}
