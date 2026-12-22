package com.dan.homelense.service;

import com.dan.homelense.dto.*;
import java.util.List;

public interface HomeService {
    HomeSnapshot state(long houseId);
    List<HomeSnapshot> homes();
    void delete(long houseId, long revision);
    void renameArea(long houseId, long revision, AreaRename request);
    long add(Profile profile);
    void update(long houseId, long revision, Profile profile);
}
