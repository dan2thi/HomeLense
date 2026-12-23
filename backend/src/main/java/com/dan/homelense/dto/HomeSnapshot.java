package com.dan.homelense.dto;

import com.dan.homelense.entity.*;
import java.time.LocalDate;
import java.util.List;

public record HomeSnapshot(House home, LocalDate today, List<Chore> tasks,
                           List<Appliance> appliances, List<GroupIconInfo> groupIcons, List<HomeRecord> records,
                           List<ServiceEntry> entries, List<PaintRoom> rooms, List<Paint> paints, List<UtilityBill> utilityBills) {}
