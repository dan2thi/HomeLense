package com.dan.homelense.service;

import com.dan.homelense.dto.ApplianceRequest;

public interface ApplianceService {
    void save(long houseId, long revision, ApplianceRequest input);
}
