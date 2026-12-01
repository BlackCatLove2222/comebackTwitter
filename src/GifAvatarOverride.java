package app.morphe.extension.newx.gifavatar;

import android.content.Context;

import app.morphe.extension.newx.timeline.CurrentViewer;
import app.morphe.extension.shared.Utils;
import com.x.models.g5;
import com.x.models.i8;

/**
 * JP v10/24.10: display-layer avatar substitution.
 *
 * Two entry points, both fail-open:
 * - override(g5): called from MinimalUser's profileImageUrl getter
 *   (g5.d, classes19 splice); returns the local GIF URL for the
 *   viewer's own posts, null otherwise.
 * - rewrite(i8): called at the end of ProfileUser's field-assigning
 *   constructors (classes6 splices); replaces the stored
 *   profileImageUrl with the local GIF URL when the user is the
 *   viewer, so every reader of ProfileUser — getter or direct field
 *   access (drawer header, profile header, mini profile) — sees the
 *   substituted URL.
 *
 * The server-side avatar is never touched; the substitution is
 * visible only inside this app on this device, and the GIF is
 * resolved per account (see GifAvatarStore).
 */
public final class GifAvatarOverride {

    private GifAvatarOverride() {
    }

    public static String override(g5 user) {
        try {
            if (user == null || user.a == null) {
                return null;
            }
            return resolveForViewer(user.a.a);
        } catch (Throwable t) {
            return null;
        }
    }

    public static void rewrite(i8 user) {
        try {
            if (user == null || user.a == null) {
                return;
            }
            String url = resolveForViewer(user.a.a);
            if (url != null) {
                user.g = url;
            }
        } catch (Throwable t) {
            // fail open: keep the original URL
        }
    }

    /** Read-time entry for the i8.d() getter splice (24.15). */
    public static String overrideProfile(i8 user) {
        try {
            if (user == null || user.a == null) {
                return null;
            }
            return resolveForViewer(user.a.a);
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * Full getter replacement for MinimalUser.d() (bundle patch form):
     * returns the GIF URL for own accounts, otherwise the stored URL.
     * Lets the patch replace the getter body without extra registers.
     */
    public static String resolveMinimal(g5 user) {
        String gif = override(user);
        if (gif != null) {
            return gif;
        }
        return user == null ? null : user.d;
    }

    /** Full getter replacement for ProfileUser.d() (bundle patch form). */
    public static String resolveProfile(i8 user) {
        String gif = overrideProfile(user);
        if (gif != null) {
            return gif;
        }
        return user == null ? null : user.g;
    }

    /**
     * Read-time transform for direct field readers (24.15): returns
     * the GIF URL when the user is one of the user's own accounts
     * with a pick, otherwise the URL that was read, unchanged.
     */
    public static String substitute(i8 user, String url) {
        try {
            if (user == null || user.a == null) {
                return url;
            }
            String gif = resolveForViewer(user.a.a);
            return gif != null ? gif : url;
        } catch (Throwable t) {
            return url;
        }
    }

    private static String resolveForViewer(long userId) {
        Context context = Utils.getContext();
        if (context == null) {
            return null;
        }
        long viewer = CurrentViewer.accountId();
        if (viewer > 0) {
            // Learn the own-account set from the active viewer, so
            // substitution covers every own account (24.15), each
            // with its own picked GIF.
            GifAvatarStore.rememberOwnAccount(context, viewer);
        }
        if (!GifAvatarStore.isOwnAccount(context, userId)) {
            return null;
        }
        return GifAvatarStore.currentGifUrl(context, userId);
    }
}
