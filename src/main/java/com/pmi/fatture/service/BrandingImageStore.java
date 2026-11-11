package com.pmi.fatture.service;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Iterator;
import java.util.Set;

public final class BrandingImageStore {
    private static final long MAX_FILE_BYTES = 5 * 1024 * 1024;
    private static final int MAX_DIMENSION = 8000;
    private static final long MAX_PIXELS = 20_000_000L;

    private BrandingImageStore() {
    }

    public static Path importImage(Path source, String name) {
        if (!"logo".equals(name) && !"firma".equals(name)) {
            throw new IllegalArgumentException("Tipo di immagine aziendale non valido.");
        }
        try {
            if (!Files.isRegularFile(source) || Files.size(source) == 0
                    || Files.size(source) > MAX_FILE_BYTES) {
                throw new IllegalArgumentException("L'immagine deve essere un file valido di massimo 5 MB.");
            }
            String filename = source.getFileName().toString().toLowerCase();
            if (!(filename.endsWith(".png") || filename.endsWith(".jpg") || filename.endsWith(".jpeg"))) {
                throw new IllegalArgumentException("Sono supportate immagini PNG e JPEG.");
            }
            String extension;
            try (ImageInputStream input = ImageIO.createImageInputStream(source.toFile())) {
                if (input == null) throw new IllegalArgumentException("Impossibile leggere il file immagine selezionato.");
                Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
                if (!readers.hasNext()) throw new IllegalArgumentException("Il file selezionato non è un'immagine valida.");
                ImageReader reader = readers.next();
                try {
                    reader.setInput(input, true, true);
                    int width = reader.getWidth(0);
                    int height = reader.getHeight(0);
                    if (width > MAX_DIMENSION || height > MAX_DIMENSION
                            || (long) width * height > MAX_PIXELS) {
                        throw new IllegalArgumentException("Immagine troppo grande (massimo 8000×8000 e 20 MP).");
                    }
                    String format = reader.getFormatName().toLowerCase();
                    extension = switch (format) {
                        case "png" -> ".png";
                        case "jpg", "jpeg" -> ".jpg";
                        default -> throw new IllegalArgumentException("Sono supportate immagini PNG e JPEG.");
                    };
                    BufferedImage image = reader.read(0);
                    if (image == null) throw new IllegalArgumentException("Immagine non valida.");
                } finally {
                    reader.dispose();
                }
            }
            Path directory = Path.of(System.getProperty("user.home"), ".fatturazione", "branding");
            Files.createDirectories(directory);
            Path target = directory.resolve(name + extension);
            Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
            try {
                Files.setPosixFilePermissions(target, Set.of(
                        PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
            } catch (UnsupportedOperationException ignored) {
                // File system senza permessi POSIX: si applicano i permessi del sistema.
            }
            return target;
        } catch (IOException e) {
            throw new IllegalStateException("Impossibile importare l'immagine aziendale: " + e.getMessage(), e);
        }
    }
}
