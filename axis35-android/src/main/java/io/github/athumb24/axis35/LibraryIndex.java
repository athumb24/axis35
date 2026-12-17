package io.github.athumb24.axis35;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

final class LibraryIndex {
    private static final int MAX_SKIPPED_ZIP_BYTES = 8 * 1024 * 1024;

    private final Map<String, Library.Orientation> orientations;

    LibraryIndex(InputStream input) throws IOException {
        orientations = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                int separator = line.indexOf('\t');
                if (separator <= 0) {
                    throw new IOException("Invalid orientation entry");
                }
                Library.Orientation orientation;
                switch (line.substring(separator + 1)) {
                    case "horizontal":
                        orientation = Library.Orientation.LANDSCAPE;
                        break;
                    case "vertical":
                        orientation = Library.Orientation.PORTRAIT;
                        break;
                    default:
                        throw new IOException("Invalid catalog orientation");
                }
                if (orientations.put(key(line.substring(0, separator)), orientation) != null) {
                    throw new IOException("Duplicate catalog title");
                }
            }
        }
    }

    Library.Orientation orientation(String stem) {
        return orientations.getOrDefault(key(stem), Library.Orientation.UNKNOWN);
    }

    int count(Library.Orientation orientation) {
        int count = 0;
        for (Library.Orientation entry : orientations.values()) {
            if (entry == orientation) {
                count++;
            }
        }
        return count;
    }

    static String key(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
    }

    static String stem(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : filename;
    }

    static String extension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
    }

    static boolean isRom(String filename) {
        String extension = extension(filename);
        return extension.equals("ws") || extension.equals("wsc");
    }

    static boolean isImage(String filename) {
        switch (extension(filename)) {
            case "png":
            case "jpg":
            case "jpeg":
            case "webp":
                return true;
            default:
                return false;
        }
    }

    static String firstArchiveRom(InputStream input) throws IOException {
        int skippedBytes = 0;
        byte[] buffer = new byte[8192];
        try (ZipInputStream zip = new ZipInputStream(input)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (Thread.currentThread().isInterrupted()) {
                    throw new IOException("Archive scan interrupted");
                }
                String path = entry.getName().replace('\\', '/');
                String name = path.substring(path.lastIndexOf('/') + 1);
                if (!entry.isDirectory() && !name.startsWith(".") && !path.startsWith("__MACOSX/")
                        && isRom(name)) {
                    return name;
                }
                int bytesRead;
                while ((bytesRead = zip.read(buffer)) != -1) {
                    skippedBytes += bytesRead;
                    if (skippedBytes > MAX_SKIPPED_ZIP_BYTES) {
                        return null;
                    }
                }
            }
        }
        return null;
    }

    static int artworkRank(String romDirectory, String imageDirectory) {
        if (imageDirectory.isEmpty()) {
            return romDirectory.isEmpty() ? 1 : 2;
        }
        String path = imageDirectory.substring(0, imageDirectory.length() - 1);
        int parentEnd = path.lastIndexOf('/') + 1;
        if (romDirectory.equals(path.substring(0, parentEnd))) {
            switch (key(path.substring(parentEnd))) {
                case "image":
                case "images":
                case "imgs":
                case ".images":
                    return 0;
                default:
                    break;
            }
        }
        return romDirectory.equals(imageDirectory) ? 1 : 2;
    }
}
