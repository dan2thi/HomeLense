package com.dan.homelense.service.impl;

import com.dan.homelense.dto.*;
import com.dan.homelense.entity.*;
import com.dan.homelense.repository.*;
import com.dan.homelense.service.PaintService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.dan.homelense.service.impl.Rules.*;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class PaintServiceImpl implements PaintService {
    private static final int MAX_PHOTOS = 10;
    private static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final Set<String> FINISHES = Set.of("", "Flat", "Matte", "Eggshell", "Satin", "Semi-gloss", "Gloss", "High-gloss", "Other");
    private final HouseAccess access;
    private final PaintRoomRepository rooms;
    private final PaintRepository paints;
    private final RoomColorRepository colors;
    private final PaintPhotoRepository photos;

    public PaintServiceImpl(HouseAccess access, PaintRoomRepository rooms, PaintRepository paints,
                            RoomColorRepository colors, PaintPhotoRepository photos) {
        this.access = access; this.rooms = rooms; this.paints = paints; this.colors = colors; this.photos = photos;
    }
    private void change(long houseId, long revision) {
        if (!access.change(houseId, revision).configured) throw missing();
    }
    private PaintRoom room(long houseId, long id) {
        return rooms.findByIdAndHouseId(id, houseId).orElseThrow(Rules::missing);
    }
    private Paint paint(long houseId, long id) {
        return paints.findByIdAndHouseId(id, houseId).orElseThrow(Rules::missing);
    }
    private static BigDecimal measurement(BigDecimal value, BigDecimal max) {
        check(value == null || (value.signum() > 0 && value.scale() <= 2 && value.compareTo(max) <= 0),
                "Enter a positive measurement with up to two decimal places.");
        return value;
    }

    @Override public void saveRoom(long houseId, long revision, PaintRoomRequest input) {
        change(houseId, revision);
        PaintRoom room = input.id() == null ? new PaintRoom() : room(houseId, input.id());
        room.houseId = houseId;
        room.name = name(input.name());
        room.floorLabel = field(input.floorLabel(), 120, false);
        room.areaSqFt = measurement(input.areaSqFt(), new BigDecimal("9999999999.99"));
        room.ceilingFt = measurement(input.ceilingFt(), new BigDecimal("999999.99"));
        rooms.save(room);
    }
    @Override public void savePaint(long houseId, long revision, PaintRequest input, List<NamedUpload> files) {
        change(houseId, revision);
        Paint paint = input.id() == null ? new Paint() : paint(houseId, input.id());
        paint.houseId = houseId;
        paint.nickname = name(input.nickname());
        paint.brand = field(input.brand(), 120, false);
        paint.colorName = field(input.colorName(), 120, false);
        paint.colorCode = field(input.colorCode(), 120, false);
        paint.finish = field(input.finish(), 40, false);
        check(FINISHES.contains(paint.finish), "Choose a valid finish.");
        paint.notes = notes(input.notes());
        paints.save(paint);
        storePhotos(paint.id, files);
    }
    @Override public void mapColors(long houseId, long revision, long roomId, List<RoomColorRequest> mappings) {
        change(houseId, revision);
        room(houseId, roomId);
        check(mappings != null && mappings.size() <= 100, "Choose up to 100 surface colors.");
        var rows = new java.util.ArrayList<RoomColor>();
        for (var mapping : mappings) {
            check(mapping != null && mapping.paintId() != null, "Choose a paint for each surface.");
            paint(houseId, mapping.paintId());
            RoomColor row = new RoomColor();
            row.roomId = roomId;
            row.paintId = mapping.paintId();
            row.surface = name(mapping.surface());
            row.surfaceLabel = field(mapping.surfaceLabel(), 120, false);
            row.sortOrder = rows.size();
            rows.add(row);
        }
        colors.deleteForRoom(roomId);
        colors.saveAll(rows);
    }
    @Override public void deleteRoom(long houseId, long revision, long roomId) {
        change(houseId, revision);
        rooms.delete(room(houseId, roomId));
    }
    @Override public void deletePaint(long houseId, long revision, long paintId) {
        change(houseId, revision);
        Paint paint = paint(houseId, paintId);
        check(!colors.existsByPaintId(paintId), "Remove this paint from all room surfaces before deleting it.");
        paints.delete(paint);
    }
    @Override public void addPhotos(long houseId, long revision, long paintId, List<NamedUpload> files) {
        change(houseId, revision);
        paint(houseId, paintId);
        check(!files.isEmpty(), "Choose at least one photo.");
        storePhotos(paintId, files);
    }
    private void storePhotos(long paintId, List<NamedUpload> files) {
        check(files.size() + photos.countByPaintId(paintId) <= MAX_PHOTOS, "Choose up to 10 photos per paint.");
        for (var file : files) {
            Upload upload = file.upload();
            check(upload != null && upload.content() != null && upload.content().length > 0 &&
                    upload.content().length <= MAX_BYTES, "Choose a non-empty photo up to 5 MB.");
            String mime = upload.mediaType();
            check("image/jpeg".equals(mime) || "image/png".equals(mime), "Choose JPG or PNG photos.");
            validatePhoto(upload.content(), mime);
            PaintPhoto photo = new PaintPhoto();
            photo.paintId = paintId;
            String filename = java.util.Objects.toString(file.name(), "").replace('\\', '/');
            filename = filename.substring(filename.lastIndexOf('/') + 1).replaceAll("\\p{Cntrl}", "").strip();
            if (filename.isEmpty()) filename = "Photo" + ("image/png".equals(mime) ? ".png" : ".jpg");
            photo.fileName = filename.substring(0, Math.min(filename.length(), 150));
            photo.mediaType = mime;
            photo.bytes = upload.content();
            photos.save(photo);
        }
    }
    private static void validatePhoto(byte[] bytes, String mime) {
        try (var stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(stream);
            check(readers.hasNext(), "Invalid photo.");
            var reader = readers.next();
            try {
                reader.setInput(stream);
                String format = reader.getFormatName();
                check(("image/png".equals(mime) && "png".equalsIgnoreCase(format)) ||
                        ("image/jpeg".equals(mime) && "JPEG".equalsIgnoreCase(format)), "Invalid photo format.");
                check((long) reader.getWidth(0) * reader.getHeight(0) <= 40_000_000L, "Choose a photo below 40 megapixels.");
            } finally { reader.dispose(); }
        } catch (IOException e) { check(false, "Invalid photo."); }
    }
    @Override public void deletePhoto(long houseId, long revision, long paintId, long photoId) {
        change(houseId, revision);
        photos.delete(photo(houseId, paintId, photoId));
    }
    @Override @Transactional(readOnly = true)
    public PaintPhoto photo(long houseId, long paintId, long photoId) {
        paint(houseId, paintId);
        return photos.findByIdAndPaintId(photoId, paintId).orElseThrow(Rules::missing);
    }
}
