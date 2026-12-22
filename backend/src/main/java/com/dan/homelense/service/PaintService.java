package com.dan.homelense.service;
import com.dan.homelense.dto.*;
import com.dan.homelense.entity.PaintPhoto;
import java.util.List;

public interface PaintService {
    void saveRoom(long houseId, long revision, PaintRoomRequest input);
    void savePaint(long houseId, long revision, PaintRequest input, List<NamedUpload> photos);
    void mapColors(long houseId, long revision, long roomId, List<RoomColorRequest> mappings);
    void deleteRoom(long houseId, long revision, long roomId);
    void deletePaint(long houseId, long revision, long paintId);
    void addPhotos(long houseId, long revision, long paintId, List<NamedUpload> photos);
    void deletePhoto(long houseId, long revision, long paintId, long photoId);
    PaintPhoto photo(long houseId, long paintId, long photoId);
}
