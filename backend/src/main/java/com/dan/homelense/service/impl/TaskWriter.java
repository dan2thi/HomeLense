package com.dan.homelense.service.impl;

import com.dan.homelense.dto.TaskRequest;
import com.dan.homelense.entity.Chore;
import com.dan.homelense.repository.ApplianceRepository;
import com.dan.homelense.repository.ChoreRepository;
import org.springframework.stereotype.Component;

import static com.dan.homelense.service.impl.Rules.*;

@Component
final class TaskWriter {
    private final ChoreRepository tasks;
    private final ApplianceRepository appliances;

    TaskWriter(ChoreRepository tasks, ApplianceRepository appliances) {
        this.tasks = tasks;
        this.appliances = appliances;
    }

    Chore save(TaskRequest input, long houseId) {
        Chore task = input.id() == null ? new Chore()
                : tasks.findByIdAndHouseId(input.id(), houseId).orElseThrow(Rules::missing);
        String area = input.applianceId() == null ? name(input.area())
                : appliances.findByIdAndHouseId(input.applianceId(), houseId).orElseThrow(Rules::missing).area;
        check(input.intervalCount() >= 1 && input.intervalCount() <= 3650, "Check the repeat interval.");
        check(Chore.supports(input.unitName()), "Choose a repeat unit.");
        check("fixed".equals(input.timing()) || "floating".equals(input.timing()), "Choose a schedule.");

        task.houseId = houseId;
        task.title = name(input.title());
        task.area = area;
        task.notes = notes(input.notes());
        task.budget = amount(input.budget());
        task.estimate = duration(input.estimate());
        task.approach = field(input.approach(), 40, false);
        if (input.seasonMask() != null) {
            check(input.seasonMask() >= 0 && input.seasonMask() <= 0xfff, "Invalid seasonal window.");
            task.seasonMask = input.seasonMask();
        }
        task.due = valid(task.rollForward(valid(input.due())));
        task.archived = Boolean.TRUE.equals(input.archived());
        task.applianceId = input.applianceId();
        task.unitName = input.unitName();
        task.intervalCount = input.intervalCount();
        task.timing = input.timing();
        return tasks.save(task);
    }
}
