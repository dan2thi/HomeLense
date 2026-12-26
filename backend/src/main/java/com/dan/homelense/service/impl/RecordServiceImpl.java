package com.dan.homelense.service.impl;

import com.dan.homelense.service.RecordService;
import com.dan.homelense.dto.*;
import com.dan.homelense.entity.*;
import com.dan.homelense.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Set;

import static com.dan.homelense.service.impl.Rules.*;

@Service
@Transactional
public class RecordServiceImpl implements RecordService {
    private final HouseAccess access;
    private final HomeRecordRepository records;
    private final RecordFileRepository files;
    private final RecordAttachmentRepository attachments;

    public RecordServiceImpl(HouseAccess access,
            HomeRecordRepository records,
            RecordFileRepository files, RecordAttachmentRepository attachments) {
        this.access = access;
        this.records = records;
        this.files = files;
        this.attachments = attachments;
    }

    @Override
    public void save(long houseId, long revision, RecordRequest input, Upload file, List<NamedUpload> uploads) {
        House house = access.change(houseId, revision);
        if (house.vehicle && !"Documents".equals(input.kind())) throw missing();
        check(input.kind() != null && TYPES.contains(input.kind()), "Unknown record type.");
        HomeRecord record = input.id() == null ? new HomeRecord()
                : records.findByIdAndHouseId(input.id(), houseId).orElseThrow(Rules::missing);
        check(input.id() == null || input.kind().equals(record.kind), "Check the record type.");
        if (file != null || !uploads.isEmpty()) {
            long existing = record.id == null ? 0 : attachments.countByRecordId(record.id);
            if (record.fileName != null) existing++;
            check(existing + uploads.size() + (file == null ? 0 : 1) <= 10,
                    "Attach up to 10 files per record.");
            if (file != null) {
                check(record.fileName == null, "This record already has a legacy file. Use the attachments field to add files.");
                validateUpload(file);
            }
            for (NamedUpload upload : uploads) validateUpload(upload.upload());
        }
        record.houseId = houseId;
        record.kind = input.kind();
        record.title = name(input.title());
        record.recorded = valid(input.recorded());
        record.category = field(input.category(), 120, false);
        record.provider = field(input.provider(), 120, false);
        record.unit = field(input.unit(), 32, false);
        record.notes = notes(input.notes());
        record.amount = amount(input.amount());
        var usage = input.usageValue();
        check(usage == null || (usage.signum() >= 0 && usage.scale() <= 4
                && usage.precision() - usage.scale() <= 12), "Check consumption.");
        record.usageValue = usage;
        record.archived = Boolean.TRUE.equals(input.archived());
        records.save(record);

        if (file != null) {
            record.fileName = "record-" + record.id + extension(file);
            RecordFile attachment = new RecordFile();
            attachment.id = record.id;
            attachment.content = file.content();
            files.save(attachment);
        }
        for (NamedUpload upload : uploads) {
            RecordAttachment attachment = new RecordAttachment();
            attachment.recordId = record.id;
            attachment.fileName = safeName(upload);
            attachment.bytes = upload.upload().content();
            attachments.save(attachment);
        }
    }

    @Override
    public Attachment download(long houseId, long id) {
        var record = records.findByIdAndHouseId(id, houseId).orElseThrow(Rules::missing);
        var file = files.findById(id).orElseThrow(Rules::missing);
        return new Attachment(record.fileName, file.content);
    }

    @Override
    public Attachment downloadAttachment(long houseId, long recordId, long attachmentId) {
        records.findByIdAndHouseId(recordId, houseId).orElseThrow(Rules::missing);
        var attachment = attachments.findByIdAndRecordId(attachmentId, recordId).orElseThrow(Rules::missing);
        return new Attachment(attachment.fileName, attachment.bytes);
    }

    private static final Set<String> TYPES = Set.of("Documents", "Utilities", "Paint");
}

