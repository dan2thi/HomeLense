package com.dan.homelense.controller;

import com.dan.homelense.service.ApplianceService;
import com.dan.homelense.dto.ApplianceRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ApplianceController {
    private final ApplianceService service;

    public ApplianceController(ApplianceService service) {
        this.service = service;
    }

    @PostMapping("/appliance")
    public void save(@RequestParam(defaultValue = "1") long houseId,
                     @RequestParam long rev, @RequestBody ApplianceRequest input) {
        service.save(houseId, rev, input);
    }
}
