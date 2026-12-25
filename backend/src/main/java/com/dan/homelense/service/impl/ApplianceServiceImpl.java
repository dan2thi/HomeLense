package com.dan.homelense.service.impl;

import com.dan.homelense.dto.ApplianceRequest;
import com.dan.homelense.entity.Appliance;
import com.dan.homelense.repository.ApplianceRepository;
import com.dan.homelense.repository.ChoreRepository;
import com.dan.homelense.service.ApplianceService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.dan.homelense.service.impl.Rules.*;

@Service
@Transactional
public class ApplianceServiceImpl implements ApplianceService {
    private final HouseAccess access;
    private final ApplianceRepository appliances;
    private final ChoreRepository tasks;
    private final GroupIcons icons;

    public ApplianceServiceImpl(HouseAccess access, ApplianceRepository appliances, ChoreRepository tasks, GroupIcons icons) {
        this.access = access;
        this.appliances = appliances;
        this.tasks = tasks;
        this.icons = icons;
    }

    @Override
    public void save(long houseId, long revision, ApplianceRequest input) {
        access.changeHome(houseId, revision);
        Appliance appliance = input.id() == null ? new Appliance()
                : appliances.findByIdAndHouseId(input.id(), houseId).orElseThrow(Rules::missing);
        appliance.houseId = houseId;
        appliance.name = name(input.name());
        String previousGroup = appliance.groupName;
        appliance.groupName = name(input.groupName());
        if (appliance.id != null) {
            tasks.findByHouseIdAndApplianceId(houseId, appliance.id)
                    .forEach(task -> task.groupName = appliance.groupName);
        }
        appliance.model = field(input.model(), 120, false);
        appliance.serial = field(input.serial(), 120, false);
        var notes = FormattedNotes.validate(input.notes(), input.notesFormat());
        appliance.notes = notes.text();
        appliance.notesFormat = notes.format();
        appliance.purchased = input.purchased() == null ? null : valid(input.purchased());
        appliance.warranty = input.warranty() == null ? null : valid(input.warranty());
        check(appliance.warranty == null || appliance.purchased == null
                || !appliance.warranty.isBefore(appliance.purchased), "Check warranty dates.");
        appliance.retired = Boolean.TRUE.equals(input.retired());
        appliances.save(appliance);
        icons.afterMove(houseId, previousGroup, appliance.groupName);
    }
}
