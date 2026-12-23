package com.dan.homelense.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
public class ServiceEntry extends PerHouse {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public Long taskId, applianceId;
    @Transient public java.util.List<com.dan.homelense.dto.ServiceAttachmentInfo> attachments = java.util.List.of();
    public String title, who, fileName;
    @Column(nullable = false, length = 120) public String groupName;
    public LocalDate done, previousDue, previousDone;
    @Column(precision = 12, scale = 2) public BigDecimal cost;
    public Integer minutes;
    @Column(length = 1500) public String notes;

    // Take the snapshot before advancing the schedule so undo can restore it.
    public static ServiceEntry forTask(Chore task, LocalDate done) {
        ServiceEntry entry = new ServiceEntry();
        entry.houseId = task.houseId;
        entry.taskId = task.id;
        entry.title = task.title;
        entry.groupName = task.groupName;
        entry.applianceId = task.applianceId;
        entry.done = done;
        entry.previousDue = task.due;
        entry.previousDone = task.lastDone;
        return entry;
    }
}
