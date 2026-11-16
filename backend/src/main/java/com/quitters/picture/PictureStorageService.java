package com.quitters.picture;

import com.quitters.config.AppProperties;
import com.quitters.exception.ApiException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** Decodes uploads and stores bounded PNG images under server-generated names. */
@Service
public class PictureStorageService {

    private static final long MAX_BYTES = 5 * 1024 * 1024;
    private static final long MAX_PIXELS = 20_000_000;
    private static final int MAX_SIDE = 512;
    private final Path directory;

    public PictureStorageService(AppProperties properties) {
        directory = Path.of(properties.uploadsDir()).toAbsolutePath().normalize();
    }

    public String store(MultipartFile file) {
        if (file.isEmpty()) {
            throw invalidImage();
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "FILE_TOO_LARGE",
                    "File is larger than 5 MB");
        }
        BufferedImage image = decode(file);
        String name = UUID.randomUUID() + ".png";
        Path target = resolve(name);
        try {
            Files.createDirectories(directory);
            try (var output = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW)) {
                if (!ImageIO.write(image, "png", output)) {
                    throw new IOException("PNG encoder unavailable");
                }
            }
            return name;
        } catch (IOException e) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException cleanup) {
                e.addSuppressed(cleanup);
            }
            throw new UncheckedIOException("Could not save picture", e);
        }
    }

    public byte[] read(String name) {
        try {
            return Files.readAllBytes(resolve(name));
        } catch (java.nio.file.NoSuchFileException e) {
            throw ApiException.notFound();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read picture", e);
        }
    }

    public void delete(String name) {
        if (name == null) {
            return;
        }
        try {
            Files.deleteIfExists(resolve(name));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not delete picture", e);
        }
    }

    private Path resolve(String name) {
        if (name == null || !name.matches("[0-9a-fA-F-]{36}\\.png")) {
            throw ApiException.notFound();
        }
        return directory.resolve(name);
    }

    private static BufferedImage decode(MultipartFile file) {
        try (var input = file.getInputStream();
                ImageInputStream images = ImageIO.createImageInputStream(input)) {
            if (images == null) {
                throw invalidImage();
            }
            var readers = ImageIO.getImageReaders(images);
            if (!readers.hasNext()) {
                throw invalidImage();
            }
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName();
                if (!format.equalsIgnoreCase("JPEG") && !format.equalsIgnoreCase("PNG")) {
                    throw invalidImage();
                }
                reader.setInput(images, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || (long) width * height > MAX_PIXELS) {
                    throw invalidImage();
                }
                var parameters = reader.getDefaultReadParam();
                int sample = Math.max(1,
                        (int)Math.ceil((double) Math.max(width, height) / MAX_SIDE));
                parameters.setSourceSubsampling(sample, sample, 0, 0);
                BufferedImage decoded = reader.read(0, parameters);
                double scale = Math.min(1.0, (double) MAX_SIDE / Math.max(width, height));
                int resizedWidth = Math.max(1, (int) (width * scale));
                BufferedImage resized = new BufferedImage(resizedWidth,
                        Math.max(1, (int) (height * scale)), BufferedImage.TYPE_INT_ARGB);
                Graphics2D graphics = resized.createGraphics();
                try {
                    graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                            RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    graphics.drawImage(decoded, 0, 0,
                            resized.getWidth(), resized.getHeight(), null);
                } finally {
                    graphics.dispose();
                }
                return resized;
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException e) {
            throw invalidImage();
        }
    }

    private static ApiException invalidImage() {
        return ApiException.badRequest("INVALID_PICTURE", "Upload a valid image");
    }
}
