package io.github.athumb24.axis35;

import static android.view.KeyEvent.*;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class ControlsTest {
    @Test public void diagnosticShowsPhysicalAndMappedDirections() {
        assertEquals("→", Controls.label(KEYCODE_DPAD_RIGHT));
        assertEquals("↑", Controls.label(Controls.map(KEYCODE_DPAD_RIGHT, false, 0)));
        assertEquals("A", Controls.label(Controls.map(KEYCODE_BUTTON_X, false, 0)));
    }

    @Test public void buttonsAbove() {
        assertEquals(KEYCODE_DPAD_UP, Controls.map(KEYCODE_DPAD_RIGHT, false, 0));
        assertEquals(KEYCODE_DPAD_DOWN, Controls.map(KEYCODE_DPAD_LEFT, false, 0));
        assertEquals(KEYCODE_DPAD_LEFT, Controls.map(KEYCODE_DPAD_UP, false, 0));
        assertEquals(KEYCODE_DPAD_RIGHT, Controls.map(KEYCODE_DPAD_DOWN, false, 0));
        assertEquals(KEYCODE_BUTTON_A, Controls.map(KEYCODE_BUTTON_X, false, 0));
        assertEquals(KEYCODE_BUTTON_B, Controls.map(KEYCODE_BUTTON_Y, false, 0));
    }

    @Test public void oppositeGripAndBypass() {
        assertEquals(KEYCODE_DPAD_DOWN, Controls.map(KEYCODE_DPAD_RIGHT, false, 1));
        assertEquals(KEYCODE_BUTTON_A, Controls.map(KEYCODE_BUTTON_A, true, 0));
        assertEquals(KEYCODE_DPAD_UP, Controls.map(KEYCODE_DPAD_UP, false, 2));
        assertEquals(KEYCODE_BUTTON_START, Controls.map(KEYCODE_BUTTON_START, false, 0));
    }
}
