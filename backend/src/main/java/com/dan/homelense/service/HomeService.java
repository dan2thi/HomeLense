package com.dan.homelense.service;

import com.dan.homelense.dto.*;
import java.util.List;

public interface HomeService {
    HomeSnapshot state(long houseId);
    List<HomeSnapshot> homes();
    void delete(long houseId, long revision);
    void renameGroup(long houseId, long revision, GroupRename request);
    void deleteGroup(long houseId, long revision, GroupDelete request);
    void saveGroupIcon(long houseId, long revision, String groupName, Upload file);
    byte[] groupIcon(long houseId, long id);
    long add(Profile profile);
    void update(long houseId, long revision, Profile profile);
    long addVehicle(VehicleProfile profile);
    void updateVehicle(long houseId, long revision, VehicleProfile profile);
}
