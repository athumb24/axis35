package io.github.athumb24.axis35;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Process;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.provider.DocumentsContract;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Hands a selected ROM to an existing RetroArch installation. */
public final class RetroArchLauncher {
    private static final List<String> PACKAGES = Arrays.asList(
            "com.retroarch.aarch64", "com.retroarch", "com.retroarch.ra32");
    private static final String GAME_ACTIVITY =
            "com.retroarch.browser.retroactivity.RetroActivityFuture";
    private static final String WONDERSWAN_CORE = "cores/mednafen_wswan_libretro_android.so";
    private static final String EXTERNAL_STORAGE_PROVIDER = "com.android.externalstorage.documents";
    private static final String APP_UNAVAILABLE = "選択したRetroArchを起動できません。設定でインストール済みの版を選んでください。";

    private RetroArchLauncher() { }

    public static List<String> installedPackages(Context context) {
        List<String> installed = new ArrayList<>();
        for (String packageName : PACKAGES) {
            if (gameActivity(context, packageName) != null) {
                installed.add(packageName);
            }
        }
        return installed;
    }

    public static String packageLabel(String packageName) {
        if (packageName == null) {
            return "自動";
        }
        return switch (packageName) {
            case "com.retroarch.aarch64" -> "RetroArch（64-bit）";
            case "com.retroarch.ra32" -> "RetroArch（32-bit）";
            default -> "RetroArch";
        };
    }

    /**
     * Returns null when Android accepts the intent, or a message the UI can display.
     * In legacy mode, RetroArch needs its own read access to the external storage path.
     */
    public static String launch(Activity activity, Uri rom, String preferredPackage, boolean useFilePath, String config) {
        if (rom == null || !ContentResolver.SCHEME_CONTENT.equals(rom.getScheme())
                || rom.getAuthority() == null || rom.getPathSegments().isEmpty()) {
            return "ROMを読み込めません。ROMフォルダーを選び直してください。";
        }
        String packageName = preferredPackage(activity, preferredPackage);
        ActivityInfo destination = gameActivity(activity, packageName);
        if (destination == null) {
            return APP_UNAVAILABLE;
        }
        String romReference = useFilePath ? externalStoragePath(activity, rom) : rom.toString();
        if (romReference == null) {
            return "このROMから互換モード用のパスを取得できません。URIモードを選ぶか、RetroArchで直接開いてください。";
        }
        Intent launch = new Intent()
                .setComponent(new ComponentName(packageName, GAME_ACTIVITY))
                .putExtra("ROM", romReference)
                .putExtra("LIBRETRO", corePath(destination.applicationInfo.dataDir));
        if (config != null) launch.putExtra("CONFIGFILE", config);
        if (!useFilePath) {
            // RetroArch reads the URI string from ROM. Android grants access via ClipData.
            launch.setClipData(ClipData.newRawUri("WonderSwan ROM", rom));
            launch.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }
        try {
            activity.startActivity(launch);
            return null;
        } catch (ActivityNotFoundException e) {
            return APP_UNAVAILABLE;
        } catch (SecurityException e) {
            return "このROMをRetroArchに共有できません。ROMフォルダーを選び直すか、RetroArchで直接開いてください。";
        }
    }

    /** Opens RetroArch's own menu so the same file can be selected there if needed. */
    public static String openMenu(Activity activity, String preferredPackage) {
        String packageName = preferredPackage(activity, preferredPackage);
        if (gameActivity(activity, packageName) == null) {
            return APP_UNAVAILABLE;
        }
        Intent menu = activity.getPackageManager().getLaunchIntentForPackage(packageName);
        if (menu == null) {
            return APP_UNAVAILABLE;
        }
        try {
            activity.startActivity(menu);
            return null;
        } catch (ActivityNotFoundException | SecurityException e) {
            return APP_UNAVAILABLE;
        }
    }

    static String selectPackage(List<String> installed, String preferredPackage) {
        if (preferredPackage != null) {
            return installed.contains(preferredPackage) ? preferredPackage : null;
        }
        return installed.isEmpty() ? null : installed.get(0);
    }

    static String corePath(String dataDirectory) {
        return new File(dataDirectory, WONDERSWAN_CORE).getPath();
    }

    static String canonicalChild(File root, String relativePath) throws IOException {
        for (String segment : relativePath.split("/", -1)) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")
                    || segment.indexOf('\0') >= 0) {
                return null;
            }
        }
        File canonicalRoot = root.getCanonicalFile();
        File child = new File(canonicalRoot, relativePath).getCanonicalFile();
        return !child.equals(canonicalRoot) && child.toPath().startsWith(canonicalRoot.toPath())
                ? child.getPath() : null;
    }

    static String externalStoragePath(Context context, Uri rom) {
        if (!EXTERNAL_STORAGE_PROVIDER.equals(rom.getAuthority())) {
            return null;
        }
        try {
            if (!DocumentsContract.isDocumentUri(context, rom)
                    || context.checkUriPermission(rom, Process.myPid(), Process.myUid(),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION) != PackageManager.PERMISSION_GRANTED) {
                return null;
            }
            String documentId = DocumentsContract.getDocumentId(rom);
            int separator = documentId.indexOf(':');
            if (separator < 1) {
                return null;
            }
            File volume = storageDirectory(context, documentId.substring(0, separator));
            return volume == null ? null : canonicalChild(volume, documentId.substring(separator + 1));
        } catch (IOException | IllegalArgumentException | SecurityException e) {
            return null;
        }
    }

    @SuppressWarnings("deprecation")
    private static File storageDirectory(Context context, String volumeId) {
        StorageManager storage = context.getSystemService(StorageManager.class);
        if (storage == null) {
            return null;
        }
        for (StorageVolume volume : storage.getStorageVolumes()) {
            String state = volume.getState();
            if (!Environment.MEDIA_MOUNTED.equals(state) && !Environment.MEDIA_MOUNTED_READ_ONLY.equals(state)) {
                continue;
            }
            if (volume.isPrimary() && "primary".equals(volumeId)) {
                return Environment.getExternalStorageDirectory();
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && volumeId.equalsIgnoreCase(volume.getUuid())) {
                return volume.getDirectory();
            }
        }
        return null;
    }

    private static String preferredPackage(Context context, String preferredPackage) {
        return selectPackage(installedPackages(context), preferredPackage);
    }

    private static ActivityInfo gameActivity(Context context, String packageName) {
        if (packageName == null || !PACKAGES.contains(packageName)) {
            return null;
        }
        try {
            ActivityInfo destination = context.getPackageManager().getActivityInfo(
                    new ComponentName(packageName, GAME_ACTIVITY), 0);
            return destination.exported && destination.enabled && destination.applicationInfo.enabled
                    && destination.applicationInfo.dataDir != null
                    ? destination : null;
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }
}
