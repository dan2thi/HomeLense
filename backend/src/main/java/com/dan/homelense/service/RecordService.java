package com.dan.homelense.service;

import com.dan.homelense.dto.*;

public interface RecordService {
    void save(long houseId, long revision, RecordRequest input, Upload file);
    Attachment download(long houseId, long id);
}
