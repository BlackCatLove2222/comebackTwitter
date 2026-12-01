package app.morphe.extension.newx.gifavatar;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.annotation.Nullable;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;

import app.morphe.extension.newx.timeline.CurrentViewer;
import app.morphe.extension.shared.Utils;

/**
 * JP v10: per-account storage and picker plumbing for the
 * local GIF avatar.
 *
 * Files live in the app files dir:
 *   gif_avatar_<accountId>_<millis>.gif  — per-account pick
 *   gif_avatar_<millis>.gif              — legacy shared pick (24.9)
 * Resolution for an account: its newest per-account file, else the
 * newest legacy shared file, else unset. File existence is the
 * enabled state. Scans are cached against the files-dir mtime, which
 * changes whenever a pick is written or cleared.
 */
public final class GifAvatarStore {

    public static final int PICK_GIF_REQUEST_CODE = 0x5081;

    private static final String FILE_PREFIX = "gif_avatar_";
    private static final String FILE_SUFFIX = ".gif";
    private static final long MAX_BYTES = 10L * 1024 * 1024;

    private static volatile Map<Long, File> cachedPerAccount;
    private static volatile File cachedLegacy;
    private static volatile long cachedDirStamp = Long.MIN_VALUE;

    // JP 24.15: the set of the user's own account ids (every account
    // that has been the active viewer at least once). Substitution
    // applies to any own account, each with its own picked GIF, so
    // other own accounts in the switcher/drawer also show their GIF.
    private static final String OWN_ACCOUNTS_FILE = "gif_own_accounts.txt";
    private static volatile java.util.Set<Long> cachedOwnAccounts;

    public static void rememberOwnAccount(Context context, long accountId) {
        if (accountId <= 0) {
            return;
        }
        java.util.Set<Long> own = ownAccounts(context);
        synchronized (GifAvatarStore.class) {
            if (own.add(accountId)) {
                try {
                    StringBuilder out = new StringBuilder();
                    for (Long id : own) {
                        out.append(id).append('\n');
                    }
                    java.io.FileWriter writer = new java.io.FileWriter(
                            new File(context.getFilesDir(), OWN_ACCOUNTS_FILE));
                    try {
                        writer.write(out.toString());
                    } finally {
                        writer.close();
                    }
                } catch (Throwable ignored) {
                    // In-memory set still applies for this session.
                }
            }
        }
    }

    public static boolean isOwnAccount(Context context, long accountId) {
        if (accountId <= 0) {
            return false;
        }
        return ownAccounts(context).contains(accountId);
    }

    private static java.util.Set<Long> ownAccounts(Context context) {
        java.util.Set<Long> own = cachedOwnAccounts;
        if (own != null) {
            return own;
        }
        own = new java.util.HashSet<>();
        try {
            File file = new File(context.getFilesDir(), OWN_ACCOUNTS_FILE);
            if (file.isFile()) {
                java.io.BufferedReader reader = new java.io.BufferedReader(
                        new java.io.FileReader(file));
                try {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        try {
                            own.add(Long.parseLong(line.trim()));
                        } catch (NumberFormatException ignored) {
                        }
                    }
                } finally {
                    reader.close();
                }
            }
        } catch (Throwable ignored) {
        }
        cachedOwnAccounts = own;
        return own;
    }

    private GifAvatarStore() {
    }

    private static void scan(Context context) {
        File dir = context.getFilesDir();
        if (dir == null) {
            cachedPerAccount = new HashMap<>();
            cachedLegacy = null;
            cachedDirStamp = Long.MIN_VALUE;
            return;
        }
        long stamp = dir.lastModified();
        if (stamp == cachedDirStamp && cachedPerAccount != null) {
            return;
        }
        Map<Long, File> perAccount = new HashMap<>();
        File legacy = null;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (!isGifAvatarFile(f)) {
                    continue;
                }
                Long uid = accountOf(f.getName());
                if (uid != null) {
                    File cur = perAccount.get(uid);
                    if (cur == null || f.lastModified() > cur.lastModified()) {
                        perAccount.put(uid, f);
                    }
                } else if (legacy == null || f.lastModified() > legacy.lastModified()) {
                    legacy = f;
                }
            }
        }
        cachedPerAccount = perAccount;
        cachedLegacy = legacy;
        cachedDirStamp = stamp;
    }

    /** Parses the account id out of a file name; null for legacy shared files. */
    @Nullable
    private static Long accountOf(String name) {
        // gif_avatar_<uid>_<millis>.gif  vs  gif_avatar_<millis>.gif
        String core = name.substring(FILE_PREFIX.length(),
                name.length() - FILE_SUFFIX.length());
        int sep = core.indexOf('_');
        if (sep <= 0) {
            return null;
        }
        try {
            return Long.parseLong(core.substring(0, sep));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean isGifAvatarFile(File f) {
        String name = f.getName();
        return name.startsWith(FILE_PREFIX) && name.endsWith(FILE_SUFFIX) && f.isFile();
    }

    /** The effective GIF file for an account, or null when unset. */
    @Nullable
    public static File currentGif(Context context, long accountId) {
        scan(context);
        Map<Long, File> perAccount = cachedPerAccount;
        if (perAccount != null && accountId > 0) {
            File own = perAccount.get(accountId);
            if (own != null && own.isFile()) {
                return own;
            }
        }
        File legacy = cachedLegacy;
        return legacy != null && legacy.isFile() ? legacy : null;
    }

    /** True when the effective file for the account is its own per-account pick. */
    public static boolean isPerAccount(Context context, long accountId) {
        scan(context);
        Map<Long, File> perAccount = cachedPerAccount;
        return perAccount != null && accountId > 0 && perAccount.containsKey(accountId);
    }

    /** file:// URL of the account's effective GIF, or null when unset. */
    @Nullable
    public static String currentGifUrl(Context context, long accountId) {
        File f = currentGif(context, accountId);
        return f == null ? null : "file://" + f.getAbsolutePath();
    }

    public static void launchPicker(Activity activity) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/gif");
        activity.startActivityForResult(intent, PICK_GIF_REQUEST_CODE);
    }

    public static boolean handleActivityResult(
            Activity activity, int requestCode, int resultCode, @Nullable Intent data) {
        if (requestCode != PICK_GIF_REQUEST_CODE) {
            return false;
        }
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            return true;
        }
        if (copyPicked(activity, data.getData())) {
            Utils.showToastShort("GIFアバターを設定しました");
        } else {
            Utils.showToastShort("GIFの読み込みに失敗しました");
        }
        return true;
    }

    private static boolean copyPicked(Context context, Uri uri) {
        File dir = context.getFilesDir();
        long accountId = CurrentViewer.accountId();
        String name = accountId > 0
                ? FILE_PREFIX + accountId + "_" + System.currentTimeMillis() + FILE_SUFFIX
                : FILE_PREFIX + System.currentTimeMillis() + FILE_SUFFIX;
        File out = new File(dir, name);
        try (InputStream in = context.getContentResolver().openInputStream(uri);
             OutputStream os = new FileOutputStream(out)) {
            if (in == null) {
                return false;
            }
            byte[] header = new byte[6];
            int head = readFully(in, header);
            if (head < 6
                    || header[0] != 'G' || header[1] != 'I' || header[2] != 'F'
                    || header[3] != '8') {
                out.delete();
                return false;
            }
            os.write(header, 0, head);
            byte[] buf = new byte[8192];
            long total = head;
            int len;
            while ((len = in.read(buf)) > 0) {
                total += len;
                if (total > MAX_BYTES) {
                    out.delete();
                    return false;
                }
                os.write(buf, 0, len);
            }
            os.flush();
        } catch (Exception e) {
            out.delete();
            return false;
        }
        // Remove older picks of the same scope (this account, or legacy).
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (f.equals(out) || !isGifAvatarFile(f)) {
                    continue;
                }
                Long uid = accountOf(f.getName());
                boolean sameScope = accountId > 0
                        ? (uid != null && uid == accountId)
                        : (uid == null);
                if (sameScope) {
                    f.delete();
                }
            }
        }
        cachedDirStamp = Long.MIN_VALUE;
        return true;
    }

    private static int readFully(InputStream in, byte[] buf) throws IOException {
        int off = 0;
        while (off < buf.length) {
            int n = in.read(buf, off, buf.length - off);
            if (n < 0) {
                break;
            }
            off += n;
        }
        return off;
    }

    /**
     * Clears the account's own per-account picks. When the account has
     * none, clears the legacy shared picks instead (they are what the
     * account effectively uses).
     */
    public static void clear(Context context, long accountId) {
        File dir = context.getFilesDir();
        if (dir == null) {
            return;
        }
        boolean hasOwn = accountId > 0 && isPerAccount(context, accountId);
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (!isGifAvatarFile(f)) {
                    continue;
                }
                Long uid = accountOf(f.getName());
                if (hasOwn ? (uid != null && uid == accountId) : (uid == null)) {
                    f.delete();
                }
            }
        }
        cachedDirStamp = Long.MIN_VALUE;
    }
}
