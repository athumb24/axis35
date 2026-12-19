/* SPDX-License-Identifier: GPL-3.0-only */
package io.github.athumb24.axis35;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public final class MainActivity extends Activity {
    private static final int PICK_ROMS = 10;
    private static final int PICK_ARTWORK = 11;
    private static final int READ = Intent.FLAG_GRANT_READ_URI_PERMISSION;
    private static final int BACKGROUND = Color.rgb(16, 23, 27);
    private static final int PANEL = Color.rgb(26, 37, 43);
    private static final int SELECTED = Color.rgb(40, 64, 66);
    private static final int TEXT = Color.rgb(243, 248, 247);
    private static final int MUTED = Color.rgb(176, 193, 195);
    private static final int ACCENT = Color.rgb(160, 244, 211);
    private static final String ROMS = "romTree";
    private static final String ARTWORK = "artworkTree";
    private static final String RETROARCH = "retroArchPackage";
    private static final String SCREEN_MODE = "screenMode";
    private static final int[] SCREEN_MODES = {
            ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR, ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT
    };
    private static final Library.Orientation[] FILTERS = {
            null, Library.Orientation.LANDSCAPE, Library.Orientation.PORTRAIT,
            Library.Orientation.UNKNOWN
    };

    private final ExecutorService scanner = Executors.newSingleThreadExecutor();
    private final ExecutorService imageReader = Executors.newSingleThreadExecutor();
    private Future<?> scanTask;
    private Future<?> imageTask;
    private int scanGeneration;
    private int imageGeneration;
    private int filter;
    private Uri selectedUri;
    private boolean landscape;
    private boolean loading;
    private String scanError;
    private SharedPreferences preferences;
    private List<Library.Game> allGames = Collections.emptyList();
    private final List<Library.Game> visibleGames = new ArrayList<>();
    private ListView list;
    private GameAdapter adapter;
    private LinearLayout preview;
    private ImageView artwork;
    private TextView previewTitle;
    private TextView previewOrientation;
    private TextView status;
    private Button folders;
    private Button filterButton;
    private Button settings;
    private ProfileSetup setup;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences("axis35", MODE_PRIVATE);
        applyScreenMode(preferences.getInt(SCREEN_MODE, 0));
        if (state != null) {
            filter = state.getInt("filter");
            String previous = state.getString("selected");
            selectedUri = previous == null ? null : Uri.parse(previous);
        }
        landscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        buildScreen();
        refresh();
    }

    @Override
    public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        boolean nextLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE;
        if (landscape == nextLandscape) return;
        boolean restoreFocus = list.hasFocus();
        list.setOnItemSelectedListener(null);
        landscape = nextLandscape;
        buildScreen();
        updateList();
        if (restoreFocus && !visibleGames.isEmpty()) list.requestFocus();
    }

    private void buildScreen() {
        LinearLayout root = column();
        root.setPadding(dp(12), dp(6), dp(12), dp(8));
        root.setBackgroundColor(BACKGROUND);
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.axis35_logo);
        logo.setContentDescription("AXIS 35");
        logo.setScaleType(ImageView.ScaleType.FIT_START);
        toolbar.addView(logo, new LinearLayout.LayoutParams(0, dp(64), 1));
        filterButton = button("すべて", () -> cycleFilter());
        settings = button("設定", this::showSettings);
        toolbar.addView(filterButton);
        toolbar.addView(settings);
        root.addView(toolbar);

        status = text("", 13, MUTED);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        status.setPadding(dp(2), dp(2), dp(2), dp(4));
        root.addView(status);

        LinearLayout main = new LinearLayout(this);
        main.setOrientation(landscape ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        preview = column();
        preview.setPadding(dp(8), dp(6), dp(8), dp(6));
        preview.setBackground(round(PANEL, 8));
        artwork = new ImageView(this);
        artwork.setScaleType(ImageView.ScaleType.FIT_CENTER);
        artwork.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        preview.addView(artwork, new LinearLayout.LayoutParams(-1, 0, 1));
        previewTitle = text("", 15, TEXT);
        previewTitle.setTypeface(Typeface.DEFAULT_BOLD);
        previewTitle.setSingleLine();
        previewTitle.setEllipsize(TextUtils.TruncateAt.END);
        preview.addView(previewTitle);
        previewOrientation = text("", 12, MUTED);
        preview.addView(previewOrientation);

        list = new ListView(this);
        list.setId(View.generateViewId());
        list.setDivider(null);
        list.setSelector(round(SELECTED, 7));
        list.setItemsCanFocus(false);
        list.setAdapter(adapter = new GameAdapter());
        list.setOnItemClickListener((parent, item, position, id) -> launch(visibleGames.get(position)));
        list.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View item, int position, long id) {
                if (position < visibleGames.size()) showPreview(visibleGames.get(position));
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });

        if (landscape) {
            main.addView(list, new LinearLayout.LayoutParams(0, -1, 3));
            LinearLayout.LayoutParams pane = new LinearLayout.LayoutParams(0, -1, 2);
            pane.setMarginStart(dp(8));
            main.addView(preview, pane);
        } else {
            LinearLayout.LayoutParams pane = new LinearLayout.LayoutParams(-1, 0, 1);
            pane.bottomMargin = dp(6);
            main.addView(preview, pane);
            main.addView(list, new LinearLayout.LayoutParams(-1, 0, 2));
        }
        root.addView(main, new LinearLayout.LayoutParams(-1, 0, 1));
        folders = button("ROMフォルダを選ぶ", () -> pickFolder(PICK_ROMS));
        root.addView(folders, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
    }

    private void pickFolder(int request) {
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                .addFlags(READ | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        Uri existing = savedTree(request == PICK_ROMS ? ROMS : ARTWORK);
        if (existing != null) picker.putExtra(DocumentsContract.EXTRA_INITIAL_URI, existing);
        try {
            startActivityForResult(picker, request);
        } catch (android.content.ActivityNotFoundException error) {
            showMessage("この端末のフォルダ選択画面を開けませんでした。");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        boolean upgrading = request == ProfileSetup.PICK_EXISTING;
        if (upgrading || request == ProfileSetup.PICK_PARENT) {
            ProfileSetup pending = upgrading ? new ProfileSetup(this) : setup;
            setup = null;
            if (result != RESULT_OK || data == null) return;
            if (pending == null || data.getData() == null) {
                showMessage("ボタン登録をやり直してください。");
                return;
            }
            scanner.submit(() -> {
                try {
                    String folder = upgrading
                            ? pending.upgrade(data.getData(), preferences.getString("profile", null))
                            : pending.install(data.getData());
                    preferences.edit().putString("profile", folder).putBoolean("fixedDisplay", true).putInt("rotation", 1).apply();
                    runOnUiThread(() -> {
                        if (!isFinishing() && !isDestroyed()) showMessage("専用設定を確認しました。縦画面が逆ならゲーム終了後に270°を選択してください。");
                    });
                } catch (IOException | RuntimeException error) {
                    runOnUiThread(() -> {
                        if (!isFinishing() && !isDestroyed()) showMessage(upgrading
                                ? "更新できません。起動情報にあるAXIS35フォルダを選んでください。"
                                : "作成できませんでした。内蔵ストレージの Documents を選んでください。");
                    });
                }
            });
            return;
        }
        if ((request != PICK_ROMS && request != PICK_ARTWORK) || result != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null || !DocumentsContract.isTreeUri(uri) || (data.getFlags() & READ) == 0) {
            showMessage("選んだフォルダの読み取り許可を取得できませんでした。");
            return;
        }
        try {
            getContentResolver().takePersistableUriPermission(uri, READ);
        } catch (SecurityException error) {
            showMessage("フォルダの読み取り許可を保存できませんでした。別のフォルダを選んでください。");
            return;
        }
        storeTree(request == PICK_ROMS ? ROMS : ARTWORK, uri);
        if (request == PICK_ROMS) selectedUri = null;
        refresh();
    }

    private Uri savedTree(String key) {
        String value = preferences.getString(key, null);
        return value == null ? null : Uri.parse(value);
    }

    private void storeTree(String key, Uri value) {
        Uri old = savedTree(key);
        preferences.edit().putString(key, value == null ? null : value.toString()).apply();
        if (old != null && !old.equals(savedTree(ROMS)) && !old.equals(savedTree(ARTWORK))) {
            try {
                getContentResolver().releasePersistableUriPermission(old, READ);
            } catch (SecurityException ignored) {
                // The old grant may already have expired.
            }
        }
    }

    private void refresh() {
        int generation = ++scanGeneration;
        if (scanTask != null) scanTask.cancel(true);
        Uri romRoot = savedTree(ROMS);
        Uri artworkRoot = savedTree(ARTWORK);
        allGames = Collections.emptyList();
        scanError = null;
        loading = romRoot != null;
        updateList();
        if (romRoot == null) return;
        scanTask = scanner.submit(() -> {
            try {
                List<Library.Game> games = new Library(getAssets()).scan(getContentResolver(), romRoot, artworkRoot);
                applyScan(generation, games, null);
            } catch (IOException | RuntimeException error) {
                applyScan(generation, Collections.emptyList(),
                        "フォルダを読み込めません。SDカードを確認し、設定からフォルダを選び直してください。");
            }
        });
    }

    private void applyScan(int generation, List<Library.Game> games, String error) {
        runOnUiThread(() -> {
            if (generation != scanGeneration || isDestroyed()) return;
            allGames = games;
            loading = false;
            scanError = error;
            updateList();
            if (!visibleGames.isEmpty() && !list.isInTouchMode()) list.requestFocus();
        });
    }

    private void cycleFilter() {
        filter = (filter + 1) % FILTERS.length;
        updateList();
    }

    private void updateList() {
        Library.Orientation selectedFilter = FILTERS[filter];
        visibleGames.clear();
        int selectedPosition = 0;
        for (Library.Game game : allGames) {
            if (selectedFilter != null && game.orientation != selectedFilter) continue;
            if (game.romUri.equals(selectedUri)) selectedPosition = visibleGames.size();
            visibleGames.add(game);
        }
        adapter.notifyDataSetChanged();
        filterButton.setText(selectedFilter == null ? "すべて" : orientationLabel(selectedFilter));
        filterButton.setContentDescription("画面向きフィルター、" + filterButton.getText());
        boolean needsFolder = savedTree(ROMS) == null;
        String message = "WonderSwan　" + visibleGames.size() + " / " + allGames.size() + " 件";
        if (needsFolder) message = "WonderSwanのROMフォルダを選んでください。";
        else if (loading) message = "ライブラリを読み込み中…";
        else if (scanError != null) message = scanError;
        else if (allGames.isEmpty()) message = "対応するROMが見つかりませんでした。";
        else if (visibleGames.isEmpty()) message = "該当なし。向きフィルターを切り替えてください。";
        status.setText(message);
        boolean hasGames = !visibleGames.isEmpty();
        folders.setVisibility(needsFolder || scanError != null ? View.VISIBLE : View.GONE);
        filterButton.setEnabled(!allGames.isEmpty());
        preview.setVisibility(hasGames ? View.VISIBLE : View.GONE);
        list.setVisibility(hasGames ? View.VISIBLE : View.GONE);
        if (hasGames) list.setSelection(selectedPosition);
        showPreview(hasGames ? visibleGames.get(selectedPosition) : null);
        if (folders.getVisibility() == View.VISIBLE && !folders.isInTouchMode()) folders.requestFocus();
    }

    private void showPreview(Library.Game game) {
        if (imageTask != null) imageTask.cancel(true);
        int generation = ++imageGeneration;
        artwork.setImageDrawable(null);
        if (game == null) return;
        selectedUri = game.romUri;
        previewTitle.setText(game.title);
        previewOrientation.setText(orientationLabel(game.orientation));
        if (game.artworkUri == null) return;
        if (isDestroyed()) return;
        imageTask = imageReader.submit(() -> {
            Bitmap image = readThumbnail(game.artworkUri);
            runOnUiThread(() -> {
                if (generation == imageGeneration && !isDestroyed()) artwork.setImageBitmap(image);
            });
        });
    }

    private Bitmap readThumbnail(Uri uri) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(input, null, bounds);
        } catch (IOException | RuntimeException error) {
            return null;
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || Thread.currentThread().isInterrupted()) return null;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / options.inSampleSize > 800) {
            options.inSampleSize *= 2;
        }
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            return BitmapFactory.decodeStream(input, null, options);
        } catch (IOException | RuntimeException error) {
            return null;
        }
    }

    private String preferredPackage() {
        return preferences.getString(RETROARCH, null);
    }

    private void launch(Library.Game game) {
        showPreview(game);
        String error = RetroArchLauncher.launch(this, game.romUri, preferredPackage(),
                preferences.getBoolean("useFilePath", true), configFor(game));
        if (error != null) showMessage(error);
    }

    private String configFor(Library.Game game) {
        String folder = preferences.getString("profile", null);
        int rotation = preferences.getInt("rotation", 0);
        if (folder == null || rotation == 0) return null;
        int angle = game.orientation == Library.Orientation.PORTRAIT ? rotation : 0;
        return folder + "/axis" + angle + ".cfg";
    }

    private void gameSettings() {
        String previous = preferences.getString("profile", null);
        boolean legacy = previous != null && !preferences.getBoolean("fixedDisplay", false);
        if (legacy) {
            String name = new java.io.File(previous).getName();
            dialogBuilder().setTitle("ゲーム用設定を更新")
                    .setMessage("Documents 内の " + name + " を選択してください。ボタンとセーブ先を引き継ぎ、新しい表示設定を追加します。")
                    .setPositiveButton("フォルダを選ぶ", (dialog, which) -> {
                        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                        picker.putExtra(DocumentsContract.EXTRA_INITIAL_URI,
                                DocumentsContract.buildDocumentUri("com.android.externalstorage.documents",
                                        "primary:Documents/" + name));
                        startActivityForResult(picker, ProfileSetup.PICK_EXISTING);
                    }).setNeutralButton("専用設定を解除", (dialog, which) ->
                            preferences.edit().putInt("rotation", 0).apply())
                    .setNegativeButton("戻る", null).show();
            return;
        }
        String[] options = {"専用設定を使わず起動", "縦ゲーム 90°", "縦ゲーム 180°",
                "縦ゲーム 270°", "縦ゲーム 0°", "ボタンを登録して新規作成"};
        dialogBuilder().setTitle("ゲーム用設定")
                .setSingleChoiceItems(options, preferences.getInt("rotation", 0), (dialog, item) -> {
            dialog.dismiss();
            if (item == 5) {
                dialogBuilder().setTitle("専用設定を作成")
                        .setMessage("ABXYを下にしてボタンを登録し、内蔵ストレージの Documents を選択してください。新しいAXIS35フォルダに設定と専用セーブ先を作ります。従来のセーブは引き継ぎません。")
                        .setPositiveButton("登録開始", (d, which) -> {
                            setup = new ProfileSetup(this);
                            setup.start();
                        }).setNegativeButton("戻る", null).show();
            } else if (item != 0 && !preferences.contains("profile")) {
                showMessage("先にボタンを登録してください。");
            } else {
                preferences.edit().putInt("rotation", item).apply();
            }
        }).setNegativeButton("戻る", null).show();
    }

    private void showLaunchInfo() {
        String target = RetroArchLauncher.selectPackage(
                RetroArchLauncher.installedPackages(this), preferredPackage());
        String gameInfo = "未選択";
        String config = null;
        for (Library.Game game : visibleGames) {
            if (game.romUri.equals(selectedUri)) {
                config = configFor(game);
                gameInfo = game.filename + "（" + orientationLabel(game.orientation) + "）";
                break;
            }
        }
        showMessage("ROM　" + gameInfo + "\nRetroArch　" + (target == null ? "未検出" : target)
                + "\nコア　mednafen_wswan\n渡し方　"
                + (preferences.getBoolean("useFilePath", true) ? "ファイルパス" : "URI")
                + "\n設定ファイル　" + (config == null ? "起動先の既定値" : config));
    }

    private void chooseControls() {
        String[] options = {"ABXYが上側（X決定・Y戻る）", "ABXYが下側（X決定・Y戻る）", "横持ちと同じ"};
        dialogBuilder().setTitle("縦持ちのボタン配置")
                .setSingleChoiceItems(options, preferences.getInt("controls", 1), (dialog, item) -> {
                    preferences.edit().putInt("controls", item).apply();
                    dialog.dismiss();
                }).setNegativeButton("戻る", null).show();
    }

    private int mappedKey(int key) {
        return Controls.map(key, landscape, preferences.getInt("controls", 1));
    }

    private KeyEvent translated(KeyEvent event, int key) {
        return new KeyEvent(event.getDownTime(), event.getEventTime(), event.getAction(), key,
                event.getRepeatCount(), event.getMetaState(), event.getDeviceId(),
                event.getScanCode(), event.getFlags(), event.getSource());
    }

    private AlertDialog.Builder dialogBuilder() {
        return new AlertDialog.Builder(this).setOnKeyListener((dialog, key, event) -> {
            int mapped = mappedKey(key);
            if (mapped == KeyEvent.KEYCODE_BUTTON_B) {
                if (event.getAction() == KeyEvent.ACTION_UP) dialog.cancel();
                return true;
            }
            if (mapped == KeyEvent.KEYCODE_BUTTON_A) mapped = KeyEvent.KEYCODE_DPAD_CENTER;
            if (mapped == key) return false;
            if (mapped == KeyEvent.KEYCODE_BUTTON_X || mapped == KeyEvent.KEYCODE_BUTTON_Y) return true;
            ((AlertDialog) dialog).getWindow().superDispatchKeyEvent(translated(event, mapped));
            return true;
        });
    }

    private void testButtons() {
        AlertDialog tester = dialogBuilder().setTitle("ボタン確認")
                .setMessage("十字キーやボタンを押してください。\nStart または Android の戻るで終了")
                .setPositiveButton("閉じる", null).create();
        tester.setOnKeyListener((dialog, key, event) -> {
            if (key == KeyEvent.KEYCODE_BACK) return false;
            if (key == KeyEvent.KEYCODE_BUTTON_START) {
                if (event.getAction() == KeyEvent.ACTION_UP) dialog.dismiss();
                return true;
            }
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                tester.setMessage("端末入力　" + Controls.label(key)
                        + "\nAXIS 35　" + Controls.label(mappedKey(key))
                        + "\nStart または Android の戻るで終了");
            }
            return true;
        });
        tester.show();
    }

    private void showSettings() {
        String[] choices = {"画面の向き", "ROMフォルダを選ぶ", "画像フォルダを選ぶ",
                "追加の画像フォルダ指定を解除", "再スキャン", "RetroArchの選択", "ROMの渡し方",
                "RetroArchのメニューを開く", "クレジット", "縦持ちのボタン配置", "起動情報", "ボタン確認", "ゲーム用設定"};
        dialogBuilder().setTitle("設定").setItems(choices, (dialog, position) -> {
            switch (position) {
                case 0: chooseScreenMode(); break;
                case 1: pickFolder(PICK_ROMS); break;
                case 2: pickFolder(PICK_ARTWORK); break;
                case 3: storeTree(ARTWORK, null); refresh(); break;
                case 4: refresh(); break;
                case 5: chooseRetroArch(); break;
                case 6: chooseRomHandoff(); break;
                case 7:
                    String error = RetroArchLauncher.openMenu(this, preferredPackage());
                    if (error != null) showMessage(error);
                    break;
                case 8:
                    showMessage("AXIS 35 · GPL-3.0\nKaripap / syach1 · Cannoli / CannoliHQ\n"
                            + "画面向きデータ · ONE35 Enhanced v0.2.4 / athumb24\n"
                            + "ソースとライセンス · github.com/athumb24/axis35");
                    break;
                case 9: chooseControls(); break;
                case 10: showLaunchInfo(); break;
                case 11: testButtons(); break;
                case 12: gameSettings(); break;
                default: throw new IllegalArgumentException("Unknown setting");
            }
        }).setNegativeButton("戻る", null).show();
    }

    private void chooseScreenMode() {
        String[] labels = {"自動回転", "横向き", "縦向き", "縦向き（反転）"};
        dialogBuilder().setTitle("画面の向き")
                .setSingleChoiceItems(labels, preferences.getInt(SCREEN_MODE, 0), (dialog, item) -> {
                    preferences.edit().putInt(SCREEN_MODE, item).apply();
                    dialog.dismiss();
                    applyScreenMode(item);
                }).setNegativeButton("戻る", null).show();
    }

    private void applyScreenMode(int mode) {
        int orientation = SCREEN_MODES[mode];
        if (getRequestedOrientation() != orientation) setRequestedOrientation(orientation);
    }

    private void chooseRetroArch() {
        List<String> packages = new ArrayList<>(RetroArchLauncher.installedPackages(this));
        String preferred = preferredPackage();
        if (preferred != null && !packages.contains(preferred)) packages.add(preferred);
        packages.add(0, null);
        String[] labels = new String[packages.size()];
        for (int index = 0; index < packages.size(); index++) {
            labels[index] = RetroArchLauncher.packageLabel(packages.get(index));
        }
        dialogBuilder().setTitle("RetroArchの選択")
                .setSingleChoiceItems(labels, packages.indexOf(preferred), (dialog, item) -> {
                    preferences.edit().putString(RETROARCH, packages.get(item)).apply();
                    dialog.dismiss();
                }).setNegativeButton("戻る", null).show();
    }

    private void chooseRomHandoff() {
        String[] methods = {"読み取りURI（対応版RetroArch）", "ファイルパス（従来版RetroArch）"};
        int checked = preferences.getBoolean("useFilePath", true) ? 1 : 0;
        dialogBuilder().setTitle("ROMの渡し方")
                .setSingleChoiceItems(methods, checked, (dialog, item) -> {
                    preferences.edit().putBoolean("useFilePath", item == 1).apply();
                    dialog.dismiss();
                }).setNegativeButton("戻る", null).show();
    }

    private void showMessage(String message) {
        dialogBuilder().setTitle("AXIS 35").setMessage(message)
                .setPositiveButton("閉じる", null).show();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int mapped = mappedKey(event.getKeyCode());
        switch (mapped) {
            case KeyEvent.KEYCODE_BUTTON_A:
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    int index = list.getSelectedItemPosition();
                    if (list.hasFocus() && index >= 0 && index < visibleGames.size()) {
                        launch(visibleGames.get(index));
                    } else if (getCurrentFocus() instanceof Button) {
                        getCurrentFocus().performClick();
                    }
                }
                return true;
            case KeyEvent.KEYCODE_BUTTON_B:
                if (event.getAction() == KeyEvent.ACTION_DOWN) settings.requestFocus();
                return true;
            case KeyEvent.KEYCODE_BUTTON_X:
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0
                        && filterButton.isEnabled()) cycleFilter();
                return true;
            case KeyEvent.KEYCODE_BUTTON_Y:
            case KeyEvent.KEYCODE_BUTTON_START:
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) showSettings();
                return true;
            default:
                return super.dispatchKeyEvent(mapped == event.getKeyCode() ? event : translated(event, mapped));
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("filter", filter);
        if (selectedUri != null) state.putString("selected", selectedUri.toString());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        scanner.shutdownNow();
        imageReader.shutdownNow();
    }

    private String orientationLabel(Library.Orientation orientation) {
        switch (orientation) {
            case LANDSCAPE: return "横向き";
            case PORTRAIT: return "縦向き";
            default: return "未分類";
        }
    }

    private LinearLayout column() {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextColor(color);
        view.setTextSize(size);
        return view;
    }

    private Button button(String label, Runnable action) {
        Button view = new Button(this);
        view.setText(label);
        view.setTextSize(13);
        view.setTextColor(ACCENT);
        view.setAllCaps(false);
        view.setMinWidth(dp(64));
        view.setMinHeight(dp(44));
        view.setPadding(dp(8), 0, dp(8), 0);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, round(SELECTED, 7));
        states.addState(new int[0], round(BACKGROUND, 7));
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(SELECTED), states, null));
        view.setOnClickListener(ignored -> action.run());
        return view;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private final class GameAdapter extends BaseAdapter {
        @Override public int getCount() { return visibleGames.size(); }
        @Override public Library.Game getItem(int position) { return visibleGames.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View recycled, ViewGroup parent) {
            TextView row = recycled == null ? text("", 15, TEXT) : (TextView) recycled;
            Library.Game game = getItem(position);
            row.setPaddingRelative(dp(8), dp(6), dp(8), dp(6));
            row.setMinHeight(dp(42));
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMaxLines(2);
            row.setEllipsize(TextUtils.TruncateAt.END);
            row.setText(game.title);
            row.setContentDescription(game.title + "、" + orientationLabel(game.orientation));
            return row;
        }
    }
}
