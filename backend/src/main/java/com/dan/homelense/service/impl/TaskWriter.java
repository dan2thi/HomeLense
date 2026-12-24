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
    private final GroupIcons icons;

    TaskWriter(ChoreRepository tasks, ApplianceRepository appliances, GroupIcons icons) {
        this.tasks = tasks;
        this.appliances = appliances;
        this.icons = icons;
    }

    Chore save(TaskRequest input, long houseId) {
        Chore task = input.id() == null ? new Chore()
                : tasks.findByIdAndHouseId(input.id(), houseId).orElseThrow(Rules::missing);
        String groupName = input.applianceId() == null ? name(input.groupName())
                : appliances.findByIdAndHouseId(input.applianceId(), houseId).orElseThrow(Rules::missing).groupName;
        check(input.intervalCount() >= 1 && input.intervalCount() <= 3650, "Check the repeat interval.");
        check(Chore.supports(input.unitName()), "Choose a repeat unit.");
        check("fixed".equals(input.timing()) || "floating".equals(input.timing()), "Choose a schedule.");

        task.houseId = houseId;
        task.title = name(input.title());
        String previousGroup = task.groupName;
        task.groupName = groupName;
        var notes = FormattedNotes.validate(input.notes(), input.notesFormat());
        task.notes = notes.text();
        task.notesFormat = notes.format();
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
        tasks.save(task);
        icons.afterMove(houseId, previousGroup, groupName);
        return task;
    }
}
