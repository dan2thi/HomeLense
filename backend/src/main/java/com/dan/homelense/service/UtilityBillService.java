package com.dan.homelense.service;
import com.dan.homelense.dto.*;

public interface UtilityBillService {
    UtilityBillInput preview(long houseId, Upload upload);
    void save(long houseId, long revision, UtilityBillInput input, NamedUpload upload);
    void delete(long houseId, long revision, long id);
    Attachment download(long houseId, long id);
}
