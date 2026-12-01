package app.morphe.extension.newx.gifavatar;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;

import app.morphe.extension.crimera.settings.SettingsUi;
import app.morphe.extension.newx.timeline.CurrentViewer;
import app.morphe.extension.newx.ui.Theme;
import app.morphe.extension.shared.Utils;

/**
 * JP v10: per-account GIF avatar section on the
 * post-filter settings screen. The section edits the CURRENT
 * account's GIF; switching accounts switches what is shown here.
 */
public final class GifAvatarSettingsSection {

    private GifAvatarSettingsSection() {
    }

    public static void addSection(Context context, LinearLayout content) {
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        content.addView(container, new LinearLayout.LayoutParams(-1, -2));
        buildInto(context, container);
    }

    private static void buildInto(final Context context, final LinearLayout container) {
        container.removeAllViews();

        TextView header = SettingsUi.titleText(context);
        header.setText("GIFアバター（自分用）");
        container.addView(header);

        TextView summary = SettingsUi.summaryText(context);
        summary.setText("自分のアイコンだけ、この端末のアプリ内で選んだGIFに差し替えて表示します。"
                + "サーバーには送信されず、他の人の画面では通常のアイコンのままです。"
                + "設定はアカウントごとです。反映は新しい読み込みからです。");
        container.addView(summary);

        final long accountId = CurrentViewer.accountId();
        if (accountId <= 0) {
            TextView status = SettingsUi.summaryText(context);
            status.setText("アカウントを確認中です。タイムラインを開いてから戻ってきてください。");
            container.addView(status);
            container.addView(SettingsUi.divider(context));
            return;
        }

        final File current = GifAvatarStore.currentGif(context, accountId);
        final boolean perAccount = GifAvatarStore.isPerAccount(context, accountId);
        TextView status = SettingsUi.summaryText(context);
        if (current != null) {
            status.setText("設定済み（" + (perAccount ? "このアカウント用" : "共通")
                    + "）: " + current.getName()
                    + "（" + (current.length() / 1024) + " KB）");
        } else {
            status.setText("未設定");
        }
        container.addView(status);

        TextView pick = textButton(context, current != null ? "GIFを選び直す" : "GIFを選ぶ");
        pick.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (context instanceof Activity) {
                    GifAvatarStore.launchPicker((Activity) context);
                }
            }
        });
        container.addView(pick);

        if (current != null) {
            TextView clear = textButton(context, perAccount
                    ? "このアカウントのGIFを解除する"
                    : "共通のGIFを解除する");
            clear.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    GifAvatarStore.clear(context, accountId);
                    Utils.showToastShort("GIFアバターを解除しました");
                    buildInto(context, container);
                }
            });
            container.addView(clear);
        }

        container.addView(SettingsUi.divider(context));
    }

    private static TextView textButton(Context context, String text) {
        TextView button = new TextView(context);
        button.setText(text);
        button.setTextColor(Theme.primaryAccent(context));
        button.setTextSize(14);
        int vertical = Theme.dpToPx(context, 10f);
        button.setPadding(Theme.dpToPx(context, 24f), vertical,
                Theme.dpToPx(context, 24f), vertical);
        button.setClickable(true);
        return button;
    }
}
