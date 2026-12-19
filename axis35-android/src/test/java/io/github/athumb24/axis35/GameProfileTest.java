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
}
