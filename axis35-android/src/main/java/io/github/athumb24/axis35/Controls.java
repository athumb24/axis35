package io.github.athumb24.axis35;

import static android.view.KeyEvent.*;

final class Controls {
    private Controls() {}

    static String label(int key) {
        return switch (key) {
            case KEYCODE_DPAD_UP -> "↑";
            case KEYCODE_DPAD_DOWN -> "↓";
            case KEYCODE_DPAD_LEFT -> "←";
            case KEYCODE_DPAD_RIGHT -> "→";
            case KEYCODE_BUTTON_A -> "A";
            case KEYCODE_BUTTON_B -> "B";
            case KEYCODE_BUTTON_X -> "X";
            case KEYCODE_BUTTON_Y -> "Y";
            default -> keyCodeToString(key);
        };
    }

    static int map(int key, boolean landscape, int mode) {
        if (landscape || mode == 2) return key;
        boolean buttonsAbove = mode == 0;
        return switch (key) {
            case KEYCODE_DPAD_RIGHT -> buttonsAbove ? KEYCODE_DPAD_UP : KEYCODE_DPAD_DOWN;
            case KEYCODE_DPAD_LEFT -> buttonsAbove ? KEYCODE_DPAD_DOWN : KEYCODE_DPAD_UP;
            case KEYCODE_DPAD_UP -> buttonsAbove ? KEYCODE_DPAD_LEFT : KEYCODE_DPAD_RIGHT;
            case KEYCODE_DPAD_DOWN -> buttonsAbove ? KEYCODE_DPAD_RIGHT : KEYCODE_DPAD_LEFT;
            case KEYCODE_BUTTON_X -> KEYCODE_BUTTON_A;
            case KEYCODE_BUTTON_Y -> KEYCODE_BUTTON_B;
            case KEYCODE_BUTTON_A -> KEYCODE_BUTTON_X;
            case KEYCODE_BUTTON_B -> KEYCODE_BUTTON_Y;
            default -> key;
        };
    }
}
