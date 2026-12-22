package com.dan.homelense.service.impl;

import com.dan.homelense.service.TaskService;
import com.dan.homelense.dto.*;
import com.dan.homelense.entity.*;
import com.dan.homelense.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;

import static com.dan.homelense.service.impl.Rules.*;

@Service
@Transactional
public class TaskServiceImpl implements TaskService {
    private final HouseAccess access;
    private final TaskWriter taskWriter;
    private final ChoreRepository tasks;
    private final ServiceEntryRepository entries;
    private final ReceiptRepository receipts;
    private final ServiceAttachmentRepository attachments;

    public TaskServiceImpl(HouseAccess access,
            TaskWriter taskWriter,
            ChoreRepository tasks,
            ServiceEntryRepository entries,
            ReceiptRepository receipts,
            ServiceAttachmentRepository attachments) {
        this.access = access;
        this.taskWriter = taskWriter;
        this.tasks = tasks;
        this.entries = entries;
        this.receipts = receipts;
        this.attachments = attachments;
    }

    @Override
    public void save(long houseId, long revision, TaskRequest input) {
        access.change(houseId, revision);
        taskWriter.save(input, houseId);
    }

    @Override
    public void complete(long houseId, long revision, long id, Completion completion, Upload file) {
        completeWithAttachments(houseId, revision, id, completion, file, java.util.List.of());
    }

    @Override
    public void completeWithAttachments(long houseId, long revision, long id, Completion completion,
                                        Upload file, java.util.List<NamedUpload> files) {
        check(files.size() + (file == null ? 0 : 1) <= 10, "Attach up to 10 files.");
        if (file != null) validateUpload(file);
        for (NamedUpload named : files) validateUpload(named.upload());
        House home = access.change(houseId, revision);
        Chore task = tasks.findByIdAndHouseId(id, houseId).orElseThrow(Rules::missing);
        LocalDate done = valid(completion.done());
        check(task.inSeason(done), "Choose a completion date within the task's seasonal window.");
        check(!task.archived && task.due != null, "This task is inactive.");
        check(!done.isAfter(today(home)) && (task.lastDone == null || done.isAfter(task.lastDone)),
                "Choose a date after the last completion and no later than today.");

        ServiceEntry entry = ServiceEntry.forTask(task, done);
        entry.who = field(completion.who(), 120, false);
        entry.notes = notes(completion.notes());
        entry.cost = amount(completion.cost());
        entry.minutes = duration(completion.minutes());
        task.lastDone = done;
        LocalDate next = task.after(done);
        if (next == null) task.archived = true;
        else task.due = valid(next);
        entries.save(entry);

        if (file != null) {
            entry.fileName = "homelense-" + entry.id + extension(file);
            Receipt receipt = new Receipt();
            receipt.id = entry.id;
            receipt.bytes = file.content();
            receipts.save(receipt);
        }
        for (NamedUpload named : files) {
            ServiceAttachment attachment = new ServiceAttachment();
            attachment.entryId = entry.id;
            attachment.fileName = safeName(named);
            attachment.bytes = named.upload().content();
            attachments.save(attachment);
        }
    }

    private static void validateUpload(Upload upload) {
        check(upload != null && upload.content() != null && upload.content().length > 0
                && upload.content().length <= 5 * 1024 * 1024, "Choose a file up to 5 MB.");
        extension(upload);
    }

    private static String safeName(NamedUpload named) {
        String name = java.util.Objects.toString(named.name(), "").replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1)
                .replaceAll("[\\p{Cntrl}\\p{Cf}<>:\"/\\\\|?*]", "_").strip();
        int dot = name.lastIndexOf('.');
        if (dot >= 0) name = name.substring(0, dot).strip();
        if (name.isBlank() || name.equals(".")) name = "attachment";
        return name.substring(0, Math.min(140, name.length())) + extension(named.upload());
    }

    @Override
    public Attachment file(long houseId, long id) {
        var entry = entries.findByIdAndHouseId(id, houseId).orElseThrow(Rules::missing);
        var receipt = receipts.findById(id).orElseThrow(Rules::missing);
        return new Attachment(entry.fileName, receipt.bytes);
    }

    @Override
    public Attachment attachment(long houseId, long entryId, long attachmentId) {
        entries.findByIdAndHouseId(entryId, houseId).orElseThrow(Rules::missing);
        var attachment = attachments.findByIdAndEntryId(attachmentId, entryId).orElseThrow(Rules::missing);
        return new Attachment(attachment.fileName, attachment.bytes);
    }

    @Override
    public void undo(long houseId, long revision, long id) {
        access.change(houseId, revision);
        var entry = entries.findByIdAndHouseId(id, houseId).orElseThrow(Rules::missing);
        var task = tasks.findByIdAndHouseId(entry.taskId, houseId).orElseThrow(Rules::missing);
        check(entry.done.equals(task.lastDone), "Only the latest completion can be undone.");
        task.lastDone = entry.previousDone;
        task.due = valid(task.rollForward(entry.previousDue));
        task.archived = false;
        entries.delete(entry);
    }
}
