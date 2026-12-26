package com.dan.homelense.service;

import com.dan.homelense.dto.*;

public interface TaskService {
    void save(long houseId, long revision, TaskRequest input);
    void delete(long houseId, long revision, long id);
    void complete(long houseId, long revision, long id, Completion completion, Upload file);
    void completeWithAttachments(long houseId, long revision, long id, Completion completion,
                                 Upload legacyFile, java.util.List<NamedUpload> attachments);
    Attachment file(long houseId, long id);
    Attachment attachment(long houseId, long entryId, long attachmentId);
    void undo(long houseId, long revision, long id);
}
