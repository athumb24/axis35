package io.github.athumb24.axis35;

import org.junit.Test;
import static org.junit.Assert.*;

public class GameProfileTest {
    private final String[] keys = {"h0up", "+2", "h0down", "-2", "99", "96", "108", "109", "110"};

    @Test public void portraitUsesMeasuredInputsAndMenu() {
        String cfg = GameProfile.config("/test", 1, keys);
        assertTrue(cfg.contains("input_player1_up_btn = \"h0up\""));
        assertTrue(cfg.contains("input_player1_right_axis = \"+2\""));
        assertTrue(cfg.contains("input_player1_a_btn = \"99\""));
        assertTrue(cfg.contains("input_player1_b_btn = \"96\""));
        assertTrue(cfg.contains("input_menu_toggle_btn = \"110\""));
        assertTrue(cfg.contains("input_menu_toggle_gamepad_combo = \"4\""));
        assertTrue(cfg.contains("video_rotation = \"1\""));
        assertTrue(GameProfile.options(true).contains("wswan_rotate_keymap = \"enabled\""));
    }

    @Test public void rotationAndSavePathsAreSeparateFromExistingSettings() {
        String cfg = GameProfile.config("/test", 3, keys);
        assertTrue(cfg.contains("video_rotation = \"3\""));
        assertTrue(cfg.contains("savefile_directory = \"/test/saves\""));
        assertTrue(cfg.contains("savestate_directory = \"/test/states\""));
        assertTrue(cfg.contains("config_save_on_exit = \"false\""));
        assertFalse(GameProfile.config("/test", 0, keys).contains("input_player1_up_btn"));
    }

    @Test public void migratedDisplayProfileRetainsBindingsAndSavePaths() {
        String old = GameProfile.config("/old", 1, keys);
        assertArrayEquals(keys, GameProfile.readBindings(old));
        for (int angle = 1; angle <= 4; angle++) {
            String cfg = GameProfile.config("/old/display", "/old", angle, keys);
            assertTrue(cfg.contains("video_rotation = \"" + (angle % 4) + "\""));
            assertTrue(cfg.contains("video_allow_rotate = \"false\""));
            assertTrue(cfg.contains("menu_driver = \"rgui\""));
            assertTrue(cfg.contains("user_language = \"0\""));
            assertTrue(cfg.contains("savefile_directory = \"/old/saves\""));
            assertTrue(cfg.contains("core_options_path = \"/old/display/tall.opt\""));
        }
        assertTrue(GameProfile.options(true).contains("wswan_rotate_display = \"landscape\""));
    }

    @Test(expected = IllegalArgumentException.class)
    public void incompleteOldProfileIsRejected() {
        GameProfile.readBindings("input_player1_up_btn = \"19\"");
    }
}
