package com.dan.homelense.service.impl;

import com.dan.homelense.dto.GroupIconInfo;
import com.dan.homelense.dto.Upload;
import com.dan.homelense.entity.GroupIcon;
import com.dan.homelense.repository.GroupIconRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
final class GroupIcons {
    private final GroupIconRepository icons;

    GroupIcons(GroupIconRepository icons) {
        this.icons = icons;
    }

    // Match the same case-insensitive labels as group renames, independent of database collation.
    private Optional<GroupIcon> find(long houseId, String name) {
        return metadata(houseId).stream()
                .filter(info -> info.groupName().equalsIgnoreCase(name))
                .findFirst().flatMap(info -> icons.findByIdAndHouseId(info.id(), houseId));
    }

    private boolean inUse(long houseId, String name) {
        return icons.findGroupNames(houseId).stream().anyMatch(name::equalsIgnoreCase);
    }

    List<GroupIconInfo> metadata(long houseId) {
        return icons.findByHouseIdOrderById(houseId);
    }

    byte[] read(long houseId, long id) {
        return icons.findByIdAndHouseId(id, houseId).orElseThrow(Rules::missing).bytes;
    }

    void save(long houseId, String name, Upload file) {
        if (!inUse(houseId, name)) throw Rules.missing();
        var icon = find(houseId, name).orElseGet(GroupIcon::new);
        icon.houseId = houseId;
        icon.groupName = name;
        icon.bytes = Images.thumbnail(file);
        icons.save(icon);
    }

    void rename(long houseId, String current, String replacement) {
        find(houseId, current).ifPresent(icon -> icon.groupName = replacement);
    }

    void afterMove(long houseId, String previous, String current) {
        if (previous == null || previous.equalsIgnoreCase(current)) return;
        removeIfUnused(houseId, previous);
    }

    // Moving or deleting the last device or standalone task removes the derived custom group.
    void removeIfUnused(long houseId, String name) {
        find(houseId, name).ifPresent(icon -> {
            if (!inUse(houseId, name)) icons.delete(icon);
        });
    }
}
