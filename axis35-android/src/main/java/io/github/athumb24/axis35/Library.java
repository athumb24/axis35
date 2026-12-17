package io.github.athumb24.axis35;

import android.content.ContentResolver;
import android.content.res.AssetManager;
import android.net.Uri;

import io.github.athumb24.axis35.DocumentTree.FileEntry;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class Library {
    enum Orientation { UNKNOWN, LANDSCAPE, PORTRAIT }

    static final class Game {
        final String title;
        final String filename;
        final Uri romUri;
        final Uri artworkUri;
        final Orientation orientation;

        Game(String title, String filename, Uri romUri, Uri artworkUri, Orientation orientation) {
            this.title = title;
            this.filename = filename;
            this.romUri = romUri;
            this.artworkUri = artworkUri;
            this.orientation = orientation;
        }
    }

    private final AssetManager assets;

    Library(AssetManager assets) {
        this.assets = assets;
    }

    List<Game> scan(ContentResolver resolver, Uri romTree, Uri artworkTree) throws IOException {
        LibraryIndex index = new LibraryIndex(assets.open("one35-orientations.tsv"));
        List<FileEntry> files = DocumentTree.read(resolver, romTree);
        Map<String, List<FileEntry>> localImages = indexArtwork(files);
        Map<String, List<FileEntry>> selectedImages = readSelectedArtwork(resolver, romTree, artworkTree);
        List<Game> games = new ArrayList<>();
        for (FileEntry file : files) {
            if (Thread.currentThread().isInterrupted()) {
                throw new IOException("Library scan interrupted");
            }
            String internalName = romName(resolver, file);
            if (internalName == null) {
                continue;
            }
            String stem = LibraryIndex.stem(file.name);
            String internalStem = LibraryIndex.stem(internalName);
            Orientation orientation = index.orientation(internalStem);
            String title = internalStem;
            if (orientation == Orientation.UNKNOWN) {
                orientation = index.orientation(stem);
                title = stem;
            }
            Uri artwork = findArtwork(file, internalName, selectedImages);
            if (artwork == null) {
                artwork = findArtwork(file, internalName, localImages);
            }
            games.add(new Game(title, file.name, file.uri, artwork, orientation));
        }
        games.sort(Comparator.comparing((Game game) -> game.title, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(game -> game.romUri.toString()));
        return games;
    }

    private static String romName(ContentResolver resolver, FileEntry file) {
        if (LibraryIndex.isRom(file.name)) {
            return file.name;
        }
        if (!LibraryIndex.extension(file.name).equals("zip")) {
            return null;
        }
        try {
            InputStream stream = resolver.openInputStream(file.uri);
            return stream == null ? null : LibraryIndex.firstArchiveRom(stream);
        } catch (IOException | IllegalArgumentException ignored) {
            // Unreadable archives and entries with unsupported filename encodings are skipped.
            return null;
        }
    }

    private static Map<String, List<FileEntry>> readSelectedArtwork(
            ContentResolver resolver, Uri romTree, Uri artworkTree) throws IOException {
        if (artworkTree == null || artworkTree.equals(romTree)) {
            return Collections.emptyMap();
        }
        try {
            return indexArtwork(DocumentTree.read(resolver, artworkTree));
        } catch (IOException | SecurityException error) {
            if (Thread.currentThread().isInterrupted()) {
                throw new IOException("Artwork scan interrupted", error);
            }
            return Collections.emptyMap();
        }
    }

    private static Map<String, List<FileEntry>> indexArtwork(List<FileEntry> files) {
        Map<String, List<FileEntry>> images = new HashMap<>();
        for (FileEntry file : files) {
            if (LibraryIndex.isImage(file.name)) {
                String stem = LibraryIndex.key(LibraryIndex.stem(file.name));
                images.computeIfAbsent(stem, unused -> new ArrayList<>()).add(file);
            }
        }
        return images;
    }

    private static Uri findArtwork(FileEntry rom, String internalName, Map<String, List<FileEntry>> images) {
        String[] names = { LibraryIndex.stem(rom.name), rom.name,
                LibraryIndex.stem(internalName), internalName };
        Comparator<FileEntry> order = Comparator
                .comparingInt((FileEntry image) -> LibraryIndex.artworkRank(rom.directory, image.directory))
                .thenComparing(image -> image.directory + image.name)
                .thenComparing(image -> image.uri.toString());
        for (String name : names) {
            List<FileEntry> matches = images.get(LibraryIndex.key(name));
            if (matches != null) {
                return Collections.min(matches, order).uri;
            }
        }
        return null;
    }
}
