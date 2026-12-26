package com.dan.homelense.service;

import com.dan.homelense.dto.*;
import java.util.List;

public interface RecordService {
    void save(long houseId, long revision, RecordRequest input, Upload file, List<NamedUpload> attachments);
    Attachment download(long houseId, long id);
    Attachment downloadAttachment(long houseId, long recordId, long attachmentId);
}
