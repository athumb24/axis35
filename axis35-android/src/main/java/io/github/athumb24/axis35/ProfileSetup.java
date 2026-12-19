package io.github.athumb24.axis35;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.Intent;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.widget.Toast;

import java.io.IOException;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

final class ProfileSetup {
    static final int PICK_EXISTING = 13;
    static final int PICK_PARENT = 12;
    private final Activity activity;
    private final ContentResolver resolver;
    private final String[] bindings = new String[GameProfile.BUTTONS.length];
    private int step;
    private AlertDialog dialog;
    private boolean neutral = true;

    ProfileSetup(Activity activity) {
        this.activity = activity;
        resolver = activity.getContentResolver();
    }

    void start() {
        dialog = new AlertDialog(activity) {
            @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
                if (!event.isFromSource(android.view.InputDevice.SOURCE_JOYSTICK)) {
                    return super.dispatchGenericMotionEvent(event);
                }
                String binding = direction(event);
                if (binding == null) neutral = true;
                else if (neutral && step < 4) {
                    neutral = false;
                    accept(binding);
                }
                return true;
            }
        };
        dialog.setTitle("ゲーム用ボタン登録");
        dialog.setMessage(prompt());
        dialog.setButton(AlertDialog.BUTTON_NEGATIVE, "中止", (d, which) -> d.dismiss());
        dialog.setButton(AlertDialog.BUTTON_NEUTRAL, "ホームを省略", (d, which) -> {});
        dialog.setOnKeyListener((d, key, event) -> {
            if (event.getAction() != KeyEvent.ACTION_UP || step >= bindings.length) return true;
            if (key == KeyEvent.KEYCODE_BACK && step != 8) {
                dialog.cancel();
            } else if (key > 0 && key < 219 && key != KeyEvent.KEYCODE_VOLUME_UP
                    && key != KeyEvent.KEYCODE_VOLUME_DOWN) {
                accept(Integer.toString(key));
            }
            return true;
        });
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(false);
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> accept("110"));
    }

    private String prompt() {
        return (step + 1) + " / 9　" + GameProfile.PROMPTS[step] + " を押してください。"
                + (step == 8 ? "\n反応しない場合は「ホームを省略」をタップ。Start＋Selectも使えます。" : "");
    }

    private static String direction(MotionEvent event) {
        int[] axes = {MotionEvent.AXIS_HAT_X, MotionEvent.AXIS_HAT_Y, MotionEvent.AXIS_X,
                MotionEvent.AXIS_Y, MotionEvent.AXIS_Z, MotionEvent.AXIS_RZ};
        for (int i = 0; i < axes.length; i++) {
            float value = event.getAxisValue(axes[i]);
            if (Math.abs(value) < 0.7f) continue;
            if (i == 0) return value < 0 ? "h0left" : "h0right";
            if (i == 1) return value < 0 ? "h0up" : "h0down";
            return (value < 0 ? "-" : "+") + (i - 2);
        }
        return null;
    }

    private void accept(String binding) {
        for (int i = 0; i < step; i++) {
            if (binding.equals(bindings[i])) {
                Toast.makeText(activity, "登録済みの入力です", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        bindings[step++] = binding;
        if (step < bindings.length) {
            dialog.setMessage(prompt());
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(step == 8);
            return;
        }
        dialog.dismiss();
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        picker.putExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri.parse(
                "content://com.android.externalstorage.documents/document/primary%3ADocuments"));
        activity.startActivityForResult(picker, PICK_PARENT);
    }

    private Uri create(Uri parent, String name, String type) throws IOException {
        Uri child = DocumentsContract.createDocument(resolver, parent, type, name);
        if (child == null || !DocumentsContract.getDocumentId(child).equals(
                DocumentsContract.getDocumentId(parent) + "/" + name)) throw new IOException();
        return child;
    }

    private String read(Uri uri) throws IOException {
        try (InputStream input = resolver.openInputStream(uri)) {
            if (input == null) throw new IOException();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[2048];
            int size;
            while ((size = input.read(buffer)) != -1) {
                if (bytes.size() + size > 65536) throw new IOException();
                bytes.write(buffer, 0, size);
            }
            return bytes.toString("UTF-8");
        }
    }

    private void write(Uri folder, String name, String content) throws IOException {
        Uri file = create(folder, name, "application/octet-stream");
        try (OutputStream output = resolver.openOutputStream(file, "w")) {
            if (output == null) throw new IOException();
            output.write(content.getBytes(StandardCharsets.UTF_8));
        }
        if (!content.equals(read(file))) throw new IOException();
    }

    String upgrade(Uri tree, String previous) throws IOException {
        String id = DocumentsContract.getTreeDocumentId(tree);
        if (!"com.android.externalstorage.documents".equals(tree.getAuthority())
                || !id.matches("primary:Documents/AXIS35-[0-9a-f]{8}")) throw new IOException();
        Uri parent = DocumentsContract.buildDocumentUriUsingTree(tree, id);
        String oldPath = RetroArchLauncher.externalStoragePath(activity, parent);
        if (oldPath == null || !oldPath.equals(previous)) throw new IOException();
        String original = read(DocumentsContract.buildDocumentUriUsingTree(tree, id + "/axis1.cfg"));
        String[] keys = GameProfile.readBindings(original);
        Uri folder = create(parent, "display-" + UUID.randomUUID().toString().substring(0, 8),
                DocumentsContract.Document.MIME_TYPE_DIR);
        String path = RetroArchLauncher.externalStoragePath(activity, folder);
        if (path == null) throw new IOException();
        return generate(folder, path, oldPath, keys);
    }

    String install(Uri tree) throws IOException {
        if (!"com.android.externalstorage.documents".equals(tree.getAuthority())
                || !"primary:Documents".equals(DocumentsContract.getTreeDocumentId(tree))) {
            throw new IOException();
        }
        Uri parent = DocumentsContract.buildDocumentUriUsingTree(tree, "primary:Documents");
        String dir = DocumentsContract.Document.MIME_TYPE_DIR;
        Uri folder = create(parent, "AXIS35-" + UUID.randomUUID().toString().substring(0, 8), dir);
        String path = RetroArchLauncher.externalStoragePath(activity, folder);
        if (path == null) throw new IOException();
        create(folder, "saves", dir);
        create(folder, "states", dir);
        return generate(folder, path, path, bindings);
    }

    private String generate(Uri folder, String path, String saves, String[] keys) throws IOException {
        write(folder, "wide.opt", GameProfile.options(false));
        write(folder, "tall.opt", GameProfile.options(true));
        for (int rotation : new int[]{0, 1, 2, 3, 4}) {
            write(folder, "axis" + rotation + ".cfg", GameProfile.config(path, saves, rotation, keys));
        }
        return path;
    }
}
