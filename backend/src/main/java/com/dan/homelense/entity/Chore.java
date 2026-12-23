package com.dan.homelense.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Map;

@Entity
public class Chore extends PerHouse {
    private static final Map<String, ChronoUnit> UNITS = Map.of(
            "days", ChronoUnit.DAYS, "weeks", ChronoUnit.WEEKS,
            "months", ChronoUnit.MONTHS, "years", ChronoUnit.YEARS);

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String title, unitName, timing, approach;
    @Column(nullable = false, length = 120) public String groupName;
    @Column(precision = 12, scale = 2) public BigDecimal budget;
    public Integer estimate;
    public int intervalCount;
    public int seasonMask;
    public Long applianceId;
    public LocalDate due, lastDone;
    @Column(length = 1500) public String notes;
    public boolean archived;

    public static boolean supports(String unit) {
        return unit != null && ("once".equals(unit) || UNITS.containsKey(unit));
    }

    public boolean inSeason(LocalDate date) {
        return seasonMask == 0 || (seasonMask & (1 << (date.getMonthValue() - 1))) != 0;
    }

    public LocalDate rollForward(LocalDate date) {
        // Always advance from the original day so a skipped February cannot shorten it.
        for (int offset = 0; offset < 12; offset++) {
            LocalDate candidate = date.plusMonths(offset);
            if (inSeason(candidate)) return candidate;
        }
        throw new IllegalStateException("Invalid seasonal window");
    }

    public LocalDate after(LocalDate done) {
        if ("once".equals(unitName)) return null;
        LocalDate anchor = "fixed".equals(timing) ? due : done;
        ChronoUnit unit = UNITS.get(unitName);
        // Keep month-end schedules anchored to the original date when skipping missed jobs.
        long periods = Math.max(1, unit.between(anchor, done) / intervalCount + 1);
        LocalDate next = anchor.plus(periods * intervalCount, unit);
        return rollForward(next.isAfter(done) ? next : anchor.plus((periods + 1) * intervalCount, unit));
    }
}
