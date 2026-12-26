package com.dan.homelense.service.impl;

import com.dan.homelense.service.HomeService;
import com.dan.homelense.dto.*;
import com.dan.homelense.entity.*;
import com.dan.homelense.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.ZoneId;
import java.util.Base64;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static com.dan.homelense.service.impl.Rules.*;

@Service
@Transactional
public class HomeServiceImpl implements HomeService {
    private static final List<String> DEFAULT_GROUPS = List.of(
            "Exterior", "Lawn", "Interior", "HVAC & Climate", "Plumbing", "Electrical",
            "Safety", "Appliances", "Structural", "Laundry room", "Pest Control");
    private final HouseRepository houses;
    private final HouseAccess access;
    private final GroupIcons groupIcons;
    private final ChoreRepository tasks;
    private final ApplianceRepository appliances;
    private final ServiceEntryRepository entries;
    private final HomeRecordRepository records;
    private final RecordAttachmentRepository recordAttachments;
    private final ServiceAttachmentRepository attachments;
    private final PaintRoomRepository rooms;
    private final PaintRepository paints;
    private final RoomColorRepository colors;
    private final PaintPhotoRepository photos;
    private final UtilityBillRepository utilityBills;

    public HomeServiceImpl(HouseRepository houses,
            HouseAccess access, GroupIcons groupIcons,
            ChoreRepository tasks,
            ApplianceRepository appliances,
            ServiceEntryRepository entries,
            HomeRecordRepository records, RecordAttachmentRepository recordAttachments,
            ServiceAttachmentRepository attachments, PaintRoomRepository rooms, PaintRepository paints,
            RoomColorRepository colors, PaintPhotoRepository photos, UtilityBillRepository utilityBills) {
        this.houses = houses;
        this.access = access;
        this.groupIcons = groupIcons;
        this.tasks = tasks;
        this.appliances = appliances;
        this.entries = entries;
        this.records = records;
        this.recordAttachments = recordAttachments;
        this.attachments = attachments;
        this.rooms = rooms;
        this.paints = paints;
        this.colors = colors;
        this.photos = photos;
        this.utilityBills = utilityBills;
    }

    @Override
    public HomeSnapshot state(long houseId) {
        return snapshot(houses.findForReadById(houseId).orElseThrow(Rules::missing));
    }

    @Override
    public List<HomeSnapshot> homes() {
        return houses.findByConfiguredTrueOrderById().stream().map(this::snapshot).toList();
    }

    @Override
    public long add(Profile profile) {
        check(profile.address() != null && !profile.address().isBlank() && profile.yearBuilt() != null,
                "Enter the address and year built.");
        House house = houses.findForUpdateById(1L)
                .filter(existing -> !existing.configured)
                .orElseGet(() -> houses.save(new House()));
        configure(house, profile);
        return house.id;
    }

    @Override
    public void update(long houseId, long revision, Profile profile) {
        configure(access.changeHome(houseId, revision), profile);
    }

    @Override
    public long addVehicle(VehicleProfile profile) {
        // ID 1 is reserved for the legacy home setup API.
        House vehicle = new House();
        vehicle.vehicle = true;
        configureVehicle(vehicle, profile);
        return houses.save(vehicle).id;
    }

    @Override
    public void updateVehicle(long houseId, long revision, VehicleProfile profile) {
        House vehicle = access.change(houseId, revision);
        if (!vehicle.vehicle) throw missing();
        configureVehicle(vehicle, profile);
    }

    private static List<String> defaultGroups(House house) {
        // An empty display name suppresses this built-in slot for this home only.
        return house.vehicle ? List.of() : DEFAULT_GROUPS.stream()
                .filter(key -> !"".equals(house.groupNames.get(key))).toList();
    }

    @Override
    public void deleteGroup(long houseId, long revision, GroupDelete request) {
        House house = access.change(houseId, revision);
        if (!house.configured) throw missing();
        String display = name(request.groupName());
        check(!tasks.existsByHouseIdAndGroupNameIgnoreCase(houseId, display)
                && !appliances.existsByHouseIdAndGroupNameIgnoreCase(houseId, display),
                "Move all tasks and appliances out of this group before deleting it.");

        // Custom groups cease to exist as soon as their last task or appliance moves.
        String original = defaultGroups(house).stream()
                .filter(key -> display.equalsIgnoreCase(house.groupNames.getOrDefault(key, key)))
                .findFirst().orElseThrow(Rules::missing);
        house.groupNames.put(original, "");
    }

    @Override
    public void renameGroup(long houseId, long revision, GroupRename request) {
        String current = name(request.currentName());
        String replacement = name(request.newName());
        House house = access.change(houseId, revision);
        if (!house.configured) throw Rules.missing();
        var devices = appliances.findByHouseIdOrderByName(houseId);
        var jobs = tasks.findByHouseIdOrderByDueAscTitleAsc(houseId);
        var names = new java.util.TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        String original = null;
        for (String key : defaultGroups(house)) {
            String display = house.groupNames.getOrDefault(key, key);
            names.add(display);
            if (current.equalsIgnoreCase(display)) original = key;
        }
        devices.forEach(device -> names.add(device.groupName));
        jobs.stream().filter(job -> job.applianceId == null).forEach(job -> names.add(job.groupName));
        if (!names.remove(current)) throw Rules.missing();
        check(!names.contains(replacement), "A group with that name already exists.");

        // Keep the built-in slot and icon even when this group has no tasks or devices.
        if (original != null) {
            if (original.equals(replacement)) house.groupNames.remove(original);
            else house.groupNames.put(original, replacement);
        } else {
            groupIcons.rename(houseId, current, replacement);
        }
        var deviceGroups = new java.util.HashMap<Long, String>();
        for (Appliance device : devices) {
            if (current.equalsIgnoreCase(device.groupName)) device.groupName = replacement;
            deviceGroups.put(device.id, device.groupName);
        }
        for (Chore job : jobs) {
            if (job.applianceId != null) job.groupName = deviceGroups.getOrDefault(job.applianceId, job.groupName);
            else if (current.equalsIgnoreCase(job.groupName)) job.groupName = replacement;
        }
        for (ServiceEntry entry : entries.findByHouseIdOrderByDoneDescIdDesc(houseId)) {
            if (current.equalsIgnoreCase(entry.groupName)) entry.groupName = replacement;
        }
    }

    @Override
    public void saveGroupIcon(long houseId, long revision, String groupName, Upload file) {
        House house = access.change(houseId, revision);
        if (!house.configured) throw missing();
        String display = name(groupName);
        check(defaultGroups(house).stream().noneMatch(key -> display.equalsIgnoreCase(house.groupNames.getOrDefault(key, key))),
                "Built-in groups keep their original icons.");
        groupIcons.save(houseId, display, file);
    }

    @Override
    public byte[] groupIcon(long houseId, long id) {
        return groupIcons.read(houseId, id);
    }

    @Override
    public void delete(long houseId, long revision) {
        House house = access.change(houseId, revision);
        if (!house.configured) throw Rules.missing();
        // Receipts and record files cascade from their parent rows.
        entries.deleteForHouse(houseId);
        records.deleteForHouse(houseId);
        tasks.deleteForHouse(houseId);
        appliances.deleteForHouse(houseId);
        rooms.deleteForHouse(houseId);
        paints.deleteForHouse(houseId);
        utilityBills.deleteForHouse(houseId);
        houses.delete(house); // Group icons cascade from the house.
    }

    private HomeSnapshot snapshot(House house) {
        var history = entries.findByHouseIdOrderByDoneDescIdDesc(house.id);
        var byEntry = attachments.findMetadataForHouse(house.id).stream()
                .collect(java.util.stream.Collectors.groupingBy(ServiceAttachmentInfo::entryId));
        history.forEach(entry -> entry.attachments = byEntry.getOrDefault(entry.id, List.of()));
        var jobs = tasks.findByHouseIdOrderByDueAscTitleAsc(house.id);
        var icons = groupIcons.metadata(house.id);
        var documents = records.findByHouseIdOrderByRecordedDescIdDesc(house.id);
        var byRecord = recordAttachments.findMetadataForHouse(house.id).stream()
                .collect(java.util.stream.Collectors.groupingBy(RecordAttachmentInfo::recordId));
        documents.forEach(record -> record.attachments = byRecord.getOrDefault(record.id, List.of()));
        if (house.vehicle) {
            return new HomeSnapshot(house, today(house), jobs, List.of(), icons, documents,
                    history, List.of(), List.of(), List.of());
        }
        var roomList = rooms.findByHouseIdOrderById(house.id);
        var roomColors = colors.findForHouse(house.id).stream()
                .collect(java.util.stream.Collectors.groupingBy(row -> row.roomId));
        roomList.forEach(room -> room.colors = roomColors.getOrDefault(room.id, List.of()));
        var paintList = paints.findByHouseIdOrderById(house.id);
        var paintPhotos = photos.findMetadataForHouse(house.id).stream()
                .collect(java.util.stream.Collectors.groupingBy(PaintPhotoInfo::paintId));
        paintList.forEach(paint -> paint.photos = paintPhotos.getOrDefault(paint.id, List.of()));
        return new HomeSnapshot(house, today(house), jobs,
                appliances.findByHouseIdOrderByName(house.id), icons, documents,
                history, roomList, paintList, utilityBills.findByHouseIdOrderByPeriodEndDescIdDesc(house.id));
    }

    private static String validateCover(String value) {
        if (value.isBlank()) return null;
        String prefix = "data:image/jpeg;base64,";
        check(value.startsWith(prefix) && value.length() <= 900000, "Choose a smaller JPEG cover.");
        try {
            byte[] raw = Base64.getDecoder().decode(value.substring(prefix.length()));
            check(raw.length > 10 && raw[0] == (byte) 255 && raw[1] == (byte) 216 && raw[2] == (byte) 255
                    && raw[raw.length - 2] == (byte) 255 && raw[raw.length - 1] == (byte) 217,
                    "Invalid cover photo.");
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid cover photo.");
        }
        return value;
    }

    private void configure(House house, Profile profile) {
        house.address = field(profile.address(), 200, false);
        house.propertyType = field(profile.propertyType(), 70, false);
        house.yearBuilt = profile.yearBuilt();
        check(house.yearBuilt == null || (house.yearBuilt >= 1000 && house.yearBuilt <= 2500),
                "Check the year built.");
        house.name = profile.name() == null || profile.name().isBlank()
                ? name(house.address.substring(0, Math.min(120, house.address.length()))) : name(profile.name());
        if (profile.attributes() != null) {
            check(profile.attributes().size() <= 75, "Too many home fields.");
            house.attributes.clear();
            profile.attributes().forEach((key, value) -> {
                check(key.matches("[a-zA-Z][a-zA-Z0-9]{0,47}"), "Invalid home field.");
                house.attributes.put(key, field(value, 300, false));
            });
        }
        configureShared(house, profile.zone(), profile.details(), profile.coverPhoto());
    }

    private void configureVehicle(House vehicle, VehicleProfile profile) {
        String make = field(profile.make(), 50, true);
        String model = field(profile.model(), 60, true);
        Integer year = profile.year();
        check(year != null && year >= 1886 && year <= 2500, "Check the vehicle year.");
        String nickname = field(profile.nickname(), 120, false);
        vehicle.name = nickname.isEmpty() ? year + " " + make + " " + model : nickname;
        vehicle.attributes.put("make", make);
        vehicle.attributes.put("model", model);
        vehicle.attributes.put("year", year.toString());
        vehicle.attributes.put("color", field(profile.color(), 60, false));
        vehicle.attributes.put("licensePlate", field(profile.licensePlate(), 32, false));
        configureShared(vehicle, profile.zone(), profile.details(), profile.coverPhoto());
    }

    private void configureShared(House house, String zone, String details, String coverPhoto) {
        if (coverPhoto != null) house.coverPhoto = validateCover(coverPhoto);
        check(zone != null && ZoneId.getAvailableZoneIds().contains(zone), "Unknown time zone.");
        house.zone = zone;
        house.details = notes(details);
        house.configured = true;
    }
}
