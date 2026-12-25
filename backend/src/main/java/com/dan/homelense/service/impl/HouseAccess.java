package com.dan.homelense.service.impl;

import com.dan.homelense.entity.House;
import com.dan.homelense.repository.HouseRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
final class HouseAccess {
    private final HouseRepository houses;

    HouseAccess(HouseRepository houses) {
        this.houses = houses;
    }

    House changeHome(long houseId, long revision) {
        House house = change(houseId, revision);
        if (house.vehicle) throw Rules.missing();
        return house;
    }

    // All writes for one home or vehicle share a revision, including edits to child rows.
    House change(long houseId, long revision) {
        House house = houses.findForUpdateById(houseId).orElseThrow(Rules::missing);
        if (house.revision != revision) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Refresh to see the latest data.");
        }
        house.changes++;
        return house;
    }
}
