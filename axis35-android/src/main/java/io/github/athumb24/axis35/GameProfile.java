package io.github.athumb24.axis35;

import java.util.LinkedHashMap;
import java.util.Map;

final class GameProfile {
    static final String[] BUTTONS = {"up", "right", "down", "left", "a", "b", "start", "select", "menu"};
    static final String[] PROMPTS = {"下側の十字キー ↑", "下側の十字キー →", "下側の十字キー ↓",
            "下側の十字キー ←", "X（決定）", "A（戻る）", "Start", "Select", "ホーム"};

    private GameProfile() {}

    static String[] readBindings(String config) {
        Map<String, String> values = new LinkedHashMap<>();
        for (String line : config.split("\\R")) {
            String[] parts = line.split("=", 2);
            if (parts.length == 2) values.put(parts[0].trim(), parts[1].trim().replace("\"", ""));
        }
        String[] result = new String[BUTTONS.length];
        for (int i = 0; i < result.length; i++) {
            String key = i == 8 ? "input_menu_toggle" : "input_player1_" + BUTTONS[i];
            String value = values.get(key + "_btn");
            if ("nul".equals(value)) value = values.get(key + "_axis");
            if (value == null || !value.matches("[0-9]{1,3}|[+-][0-3]|h0(up|down|left|right)")) {
                throw new IllegalArgumentException("Missing or invalid button");
            }
            result[i] = value;
        }
        return result;
    }

    static String options(boolean portrait) {
        return "wswan_rotate_display = \"" + (portrait ? "landscape" : "manual")
                + "\"\nwswan_rotate_keymap = \""
                + (portrait ? "enabled" : "auto") + "\"\n";
    }

    static String config(String folder, int rotation, String[] bindings) {
        return config(folder, folder, rotation, bindings);
    }

    // 0 is the horizontal library category. 1..4 are quarter turns for portrait titles.
    static String config(String folder, String saves, int rotation, String[] bindings) {
        if (rotation < 0 || rotation > 4) throw new IllegalArgumentException();
        if (folder.matches("(?s).*[\\r\\n\"].*") || bindings.length != BUTTONS.length) {
            throw new IllegalArgumentException();
        }
        Map<String, String> values = new LinkedHashMap<>();
        values.put("config_save_on_exit", "false");
        values.put("auto_overrides_enable", "false");
        values.put("auto_remaps_enable", "false");
        values.put("game_specific_options", "false");
        values.put("global_core_options", "true");
        values.put("core_options_path", folder + (rotation == 0 ? "/wide.opt" : "/tall.opt"));
        values.put("rgui_config_directory", folder);
        values.put("savefile_directory", saves + "/saves");
        values.put("savestate_directory", saves + "/states");
        values.put("savefiles_in_content_dir", "false");
        values.put("savestates_in_content_dir", "false");
        values.put("menu_driver", "rgui");
        values.put("user_language", "0");
        values.put("video_rotation", Integer.toString(rotation % 4));
        if (rotation != 0) {
            values.put("video_allow_rotate", "false");
            values.put("screen_orientation", "3");
        }
        values.put("aspect_ratio_index", rotation == 0 ? "22" : "21");
        values.put("input_enable_hotkey_btn", "nul");
        values.put("input_menu_toggle_btn", bindings[8]);
        values.put("input_menu_toggle_gamepad_combo", "4");
        // The horizontal layout uses RetroArch's native controller bindings.
        if (rotation != 0) {
            for (int index = 0; index < 8; index++) {
                String key = "input_player1_" + BUTTONS[index];
                String binding = bindings[index];
                boolean axis = binding.startsWith("+") || binding.startsWith("-");
                values.put(key + "_btn", axis ? "nul" : binding);
                values.put(key + "_axis", axis ? binding : "nul");
            }
        }
        StringBuilder result = new StringBuilder();
        values.forEach((key, value) -> result.append(key).append(" = \"").append(value).append("\"\n"));
        return result.toString();
    }
}
