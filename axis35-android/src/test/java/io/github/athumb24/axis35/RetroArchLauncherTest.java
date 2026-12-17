package io.github.athumb24.axis35;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assume.assumeNoException;

public final class RetroArchLauncherTest {
    @Rule
    public final TemporaryFolder files = new TemporaryFolder();

    @Test
    public void automaticSelectionUsesFirstAvailablePackage() {
        assertEquals("com.retroarch.aarch64", RetroArchLauncher.selectPackage(
                List.of("com.retroarch.aarch64", "com.retroarch"), null));
        assertEquals("com.retroarch.ra32", RetroArchLauncher.selectPackage(
                List.of("com.retroarch.ra32"), null));
        assertNull(RetroArchLauncher.selectPackage(List.of(), null));
    }

    @Test
    public void explicitSelectionNeverFallsBackToAnotherVariant() {
        assertEquals("com.retroarch", RetroArchLauncher.selectPackage(
                List.of("com.retroarch.aarch64", "com.retroarch"), "com.retroarch"));
        assertNull(RetroArchLauncher.selectPackage(
                List.of("com.retroarch"), "com.retroarch.aarch64"));
    }

    @Test
    public void wonderswanCorePathUsesTheSelectedAppsDataDirectory() {
        assertEquals("/data/user/10/com.retroarch.aarch64/cores/mednafen_wswan_libretro_android.so",
                RetroArchLauncher.corePath("/data/user/10/com.retroarch.aarch64"));
    }

    @Test
    public void compatibilityPathAcceptsNestedNamesAndRejectsTraversal() throws IOException {
        File volume = files.newFolder("volume");
        String relativePath = "ROMS/ワンダースワン (テスト).wsc";
        assertEquals(new File(volume, relativePath).getCanonicalPath(),
                RetroArchLauncher.canonicalChild(volume, relativePath));
        for (String invalid : List.of("", "/game.ws", "../game.ws", "roms/../game.ws",
                "roms/./game.ws", "roms//game.ws", "roms/", "bad\0.wsc")) {
            assertNull(invalid, RetroArchLauncher.canonicalChild(volume, invalid));
        }
    }

    @Test
    public void compatibilityPathRejectsSymlinkOutsideTheVolume() throws IOException {
        File volume = files.newFolder("volume");
        File outside = files.newFolder("volume-other");
        Files.createFile(new File(outside, "game.ws").toPath());
        try {
            Files.createSymbolicLink(new File(volume, "link").toPath(), outside.toPath());
        } catch (UnsupportedOperationException | FileSystemException e) {
            assumeNoException(e);
        }
        assertNull(RetroArchLauncher.canonicalChild(volume, "link/game.ws"));
    }
}
