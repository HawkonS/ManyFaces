package tech.hawkon.manyfaces;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;

/**
 * 点击千面通知时的透明跳板：先清掉同一来源的千面替代通知，再打开原来的来源 App。
 * 来源 App 被我们提前撤回了通知，读完后无法再回调千面，所以在进入 App 时清掉残留。
 */
public final class RelayOpenActivity extends Activity {
    public static final String EXTRA_SOURCE_PACKAGE =
            "tech.hawkon.manyfaces.extra.SOURCE_PACKAGE";
    public static final String EXTRA_ORIGINAL_INTENT =
            "tech.hawkon.manyfaces.extra.ORIGINAL_INTENT";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent launch = getIntent();
        String sourcePkg = launch == null ? null
                : launch.getStringExtra(EXTRA_SOURCE_PACKAGE);
        PendingIntent original = launch == null ? null : readPendingIntent(launch);
        if (sourcePkg != null && !sourcePkg.isEmpty()) {
            RelayService.clearRelaysForSource(this, sourcePkg);
        }
        boolean opened = false;
        if (original != null) {
            try {
                original.send(this, 0, null);
                opened = true;
            } catch (Throwable ignored) {
            }
        }
        if (!opened && sourcePkg != null && !sourcePkg.isEmpty()) {
            try {
                Intent fallback = getPackageManager().getLaunchIntentForPackage(sourcePkg);
                if (fallback == null) {
                    fallback = new Intent(this, MainActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                }
                startActivity(fallback);
            } catch (Throwable ignored) {
            }
        }
        finish();
    }

    @SuppressWarnings("deprecation")
    private static PendingIntent readPendingIntent(Intent intent) {
        if (Build.VERSION.SDK_INT >= 33) {
            return intent.getParcelableExtra(EXTRA_ORIGINAL_INTENT, PendingIntent.class);
        }
        return intent.getParcelableExtra(EXTRA_ORIGINAL_INTENT);
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(0, 0);
    }
}
