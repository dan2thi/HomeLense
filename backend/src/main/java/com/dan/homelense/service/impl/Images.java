package com.dan.homelense.service.impl;

import com.dan.homelense.dto.Upload;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static com.dan.homelense.service.impl.Rules.check;

final class Images {
    private static final int ICON_SIZE = 120;

    private Images() {}

    static void validate(Upload upload) {
        read(upload, false);
    }

    static byte[] thumbnail(Upload upload) {
        return read(upload, true);
    }

    private static byte[] read(Upload upload, boolean thumbnail) {
        check(upload != null && upload.content() != null && upload.content().length > 0 &&
                upload.content().length <= 5 * 1024 * 1024, "Choose a non-empty image up to 5 MB.");
        String mime = upload.mediaType();
        check("image/jpeg".equals(mime) || "image/png".equals(mime), "Choose a JPG or PNG image.");
        try (var stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(upload.content()))) {
            var readers = ImageIO.getImageReaders(stream);
            check(readers.hasNext(), "Invalid image.");
            var reader = readers.next();
            try {
                reader.setInput(stream);
                String format = reader.getFormatName();
                check(("image/png".equals(mime) && "png".equalsIgnoreCase(format)) ||
                        ("image/jpeg".equals(mime) && "JPEG".equalsIgnoreCase(format)), "Invalid image format.");
                int width = reader.getWidth(0), height = reader.getHeight(0);
                check(width > 0 && height > 0 && (long) width * height <= 40_000_000L, "Choose an image up to 40 megapixels.");
                return thumbnail ? resize(reader, width, height) : upload.content();
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid image.");
        }
    }

    private static byte[] resize(ImageReader reader, int width, int height) throws IOException {
        // Subsample during decoding to bound memory, then preserve aspect ratio and transparency.
        int longest = Math.max(width, height);
        int step = Math.max(1, longest / (ICON_SIZE * 2));
        var params = reader.getDefaultReadParam();
        params.setSourceSubsampling(step, step, 0, 0);
        var source = reader.read(0, params);
        double scale = Math.min(1, (double) ICON_SIZE / longest);
        var image = new BufferedImage(Math.max(1, (int) Math.round(width * scale)),
                Math.max(1, (int) Math.round(height * scale)), BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.drawImage(source, 0, 0, image.getWidth(), image.getHeight(), null);
        } finally {
            graphics.dispose();
        }
        var output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
