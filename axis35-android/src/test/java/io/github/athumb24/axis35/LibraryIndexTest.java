package io.github.athumb24.axis35;

import static io.github.athumb24.axis35.Library.Orientation.LANDSCAPE;
import static io.github.athumb24.axis35.Library.Orientation.PORTRAIT;
import static io.github.athumb24.axis35.Library.Orientation.UNKNOWN;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.Test;

public class LibraryIndexTest {
    @Test
    public void bundledOrientationsMatchOne35EnhancedV024() throws IOException {
        LibraryIndex index = new LibraryIndex(Files.newInputStream(
                Path.of("src", "main", "assets", "one35-orientations.tsv")));
        assertEquals(171, index.count(LANDSCAPE));
        assertEquals(29, index.count(PORTRAIT));
        assertEquals(PORTRAIT, index.orientation("gunpey (japan)"));
        assertEquals(PORTRAIT, index.orientation("GunPey EX (Japan)"));
        assertEquals(LANDSCAPE, index.orientation("Final Fantasy (Japan)"));
        assertEquals(UNKNOWN, index.orientation("GunPey (Unrecognized Variant)"));
        assertEquals(UNKNOWN, index.orientation("Homebrew Sample"));
    }

    @Test
    public void fileTypesAndMultiDotStemsMatchExistingArtwork() {
        assertTrue(LibraryIndex.isRom("GunPey (Japan).WS"));
        assertTrue(LibraryIndex.isRom("GunPey EX (Japan).wsc"));
        assertFalse(LibraryIndex.isRom("backup.sav"));
        assertFalse(LibraryIndex.isRom("GunPey (Japan).ws.png"));
        assertTrue(LibraryIndex.isImage("GunPey (Japan).PNG"));
        assertEquals("Title v1.2", LibraryIndex.stem("Title v1.2.WSC"));
        assertEquals("caf\u00e9", LibraryIndex.key("CAFE\u0301"));
        assertEquals(0, LibraryIndex.artworkRank("WS/", "WS/image/"));
        assertEquals(1, LibraryIndex.artworkRank("WS/", "WS/"));
        assertEquals(2, LibraryIndex.artworkRank("WS/", "WSC/image/"));
        assertEquals(0, LibraryIndex.artworkRank("", "image/"));
    }

    @Test
    public void archiveInspectionUsesEntryNameAndLeavesDataUntouched() throws IOException {
        byte[] data = zip("__MACOSX/._Game.ws", "notes.txt", "nested/GunPey EX (Japan).WSC");
        byte[] original = data.clone();
        assertEquals("GunPey EX (Japan).WSC",
                LibraryIndex.firstArchiveRom(new ByteArrayInputStream(data)));
        assertArrayEquals(original, data);
        assertNull(LibraryIndex.firstArchiveRom(new ByteArrayInputStream(zip("unrelated.gba"))));
        assertNull(LibraryIndex.firstArchiveRom(new ByteArrayInputStream(new byte[] { 1, 2, 3 })));
    }

    private static byte[] zip(String... names) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            for (String name : names) {
                zip.putNextEntry(new ZipEntry(name));
                zip.write(new byte[] { 1, 2, 3 });
                zip.closeEntry();
            }
        }
        return output.toByteArray();
    }
}
