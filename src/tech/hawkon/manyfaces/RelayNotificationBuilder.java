package tech.hawkon.manyfaces;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.media.AudioAttributes;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.provider.Settings;
import android.view.View;
import android.widget.RemoteViews;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 用本应用自己的 RemoteViews 构造通知。
 *
 * 关键点：targetSdk=30。Android 12 对 targetSdk>=31 的自定义通知会强制套系统模板
 * （会显示系统解析出的应用名）；target 30 仍可使用完整自定义布局，
 * 因此标题栏里的名称/LOGO 可以由用户按规则设置。
 */
public final class RelayNotificationBuilder {
    /** Rule.soundUri 的“系统默认提示音”占位值。空字符串表示静音。 */
    public static final String SOUND_DEFAULT = "default";
    private static final String DISPLAY_CHANNEL_ID = "alias_display_v1";
    private static final String OLD_RULE_CHANNEL_PREFIX = "alias_rule_";
    private static final String[] LEGACY_CHANNEL_IDS = {
            "alias_relay_v1", "alias_relay_v2", "alias_relay_v3"
    };
    public static final String TEST_TAG = "alias_test";
    public static final int TEST_ID = 0x4E4F5449; // "NOTI"
    private static final String TAG_PREFIX = "alias_relay:";

    private RelayNotificationBuilder() {
    }

    /**
     * 所有规则共用一个静默展示渠道；声音和振动由 App 按规则播放。
     */
    public static String channelIdFor(Rule rule) {
        return displayChannelId();
    }

    public static String displayChannelId() {
        return DISPLAY_CHANNEL_ID;
    }

    /** null 表示静音；“default”解析为系统当前默认通知铃声；其余按 Uri 解析。 */
    public static Uri resolveSoundUri(Context ctx, String sound) {
        if (sound == null || sound.isEmpty()) return null;
        if (SOUND_DEFAULT.equals(sound)) {
            try {
                Uri actual = RingtoneManager.getActualDefaultRingtoneUri(
                        ctx, RingtoneManager.TYPE_NOTIFICATION);
                if (actual != null) return actual;
            } catch (Throwable ignored) {
            }
            return Settings.System.DEFAULT_NOTIFICATION_URI;
        }
        try {
            return Uri.parse(sound);
        } catch (Throwable t) {
            return null;
        }
    }

    private static String ringtoneTitle(Context ctx, Uri uri) {
        if (uri == null) return null;
        try {
            Ringtone r = RingtoneManager.getRingtone(ctx, uri);
            if (r != null) {
                String t = r.getTitle(ctx);
                if (t != null && !t.trim().isEmpty()) return t.trim();
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static String describeSound(Context ctx, String sound) {
        if (sound == null || sound.isEmpty()) return "静音";
        Uri uri = resolveSoundUri(ctx, sound);
        if (uri == null) return "静音";
        String title = ringtoneTitle(ctx, uri);
        if (SOUND_DEFAULT.equals(sound)) {
            return title == null ? "系统默认提示音" : "系统默认 · " + title;
        }
        return title == null ? "自定义提示音" : title;
    }

    public static void cleanupLegacyChannels(Context ctx) {
        try {
            NotificationManager nm =
                    (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) cleanupLegacyChannels(nm);
        } catch (Throwable ignored) {
        }
    }

    private static void cleanupLegacyChannels(NotificationManager nm) {
        for (String id : LEGACY_CHANNEL_IDS) {
            try {
                nm.deleteNotificationChannel(id);
            } catch (Throwable ignored) {
            }
        }
        // 旧版本每条规则一个渠道；迁移到统一展示渠道后删除，避免系统页里堆满重复渠道。
        try {
            List<NotificationChannel> channels = nm.getNotificationChannels();
            if (channels != null) {
                for (NotificationChannel c : channels) {
                    if (c != null && c.getId() != null
                            && c.getId().startsWith(OLD_RULE_CHANNEL_PREFIX)) {
                        nm.deleteNotificationChannel(c.getId());
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public static void ensureRuleChannel(Context ctx, Rule rule) {
        if (ctx == null) return;
        NotificationManager nm =
                (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        NotificationChannel ch = new NotificationChannel(
                DISPLAY_CHANNEL_ID, "千面通知", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("千面转发的通知共用展示渠道；提示音和振动由应用按规则播放");
        ch.setShowBadge(true);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        ch.setSound(null, null);
        ch.enableVibration(false);
        nm.createNotificationChannel(ch);
        cleanupLegacyChannels(nm);
    }

    public static void deleteRuleChannels(Context ctx, Rule rule) {
        // 展示渠道由所有规则共用，删除单条规则不能删除它；只清理以前遗留的每规则渠道。
        cleanupLegacyChannels(ctx);
    }

    public static String tagFor(String sourcePackage) {
        return TAG_PREFIX + sourcePackage;
    }

    public static int idForKey(String sourceKey) {
        return sourceKey != null ? sourceKey.hashCode() : 0;
    }

    /** 来源通知若带有跳转 PendingIntent 就复用；没有则打开来源 App。 */
    public static PendingIntent contentIntent(Context ctx, String sourcePkg, PendingIntent original) {
        if (original != null) return original;
        Intent launch = null;
        try {
            launch = ctx.getPackageManager().getLaunchIntentForPackage(sourcePkg);
        } catch (Throwable ignored) {
        }
        if (launch == null) {
            launch = new Intent(ctx, MainActivity.class);
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        return PendingIntent.getActivity(ctx, sourcePkg.hashCode(), launch,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static Notification build(Context ctx, Rule rule, NotificationContent c,
                                     long when, PendingIntent contentIntent,
                                     String sourceCategory, int number, int visibility) {
        ensureRuleChannel(ctx, rule);
        if (when <= 0) when = System.currentTimeMillis();
        String time = formatWhen(when);
        String title = c.title == null ? "" : c.title;
        String collapsed = c.collapsedText == null ? "" : c.collapsedText;
        String expanded = c.expandedText == null || c.expandedText.isEmpty() ? collapsed : c.expandedText;

        int logoPx = Math.max(48, Math.round(24f * ctx.getResources().getDisplayMetrics().density));
        Bitmap logo = IconUtils.loadLogo(ctx, rule, logoPx);

        RemoteViews small = new RemoteViews(ctx.getPackageName(), R.layout.notification_collapsed);
        RemoteViews big = new RemoteViews(ctx.getPackageName(), R.layout.notification_expanded);
        RemoteViews heads = new RemoteViews(ctx.getPackageName(), R.layout.notification_heads_up);
        bind(small, rule, logo, time, title, collapsed);
        bind(big, rule, logo, time, title, expanded);
        bind(heads, rule, logo, time, title, collapsed);

        Notification.Builder b = new Notification.Builder(ctx, channelIdFor(rule))
                .setSmallIcon(IconUtils.smallIcon(ctx, rule))
                .setContentTitle(title)
                .setContentText(collapsed)
                .setWhen(when)
                .setShowWhen(false)
                .setAutoCancel(true)
                .setLocalOnly(true)
                .setVisibility(visibility)
                .setContentIntent(contentIntent)
                .setCustomContentView(small)
                .setCustomBigContentView(big)
                .setCustomHeadsUpContentView(heads);
        if (sourceCategory != null) b.setCategory(sourceCategory);
        if (number > 0) b.setNumber(number);
        if (!collapsed.isEmpty()) {
            b.setStyle(new Notification.BigTextStyle().bigText(expanded));
        }
        Notification n = b.build();
        // 只有系统通知才有；作为防泄漏兜底清掉。
        n.extras.remove("android.substName");
        return n;
    }

    private static void bind(RemoteViews v, Rule rule, Bitmap logo, String time,
                             String title, String text) {
        v.setTextViewText(R.id.notif_alias, rule.aliasName);
        v.setTextViewText(R.id.notif_time, time);
        v.setTextViewText(R.id.notif_title, title);
        v.setTextViewText(R.id.notif_text, text);
        if (logo != null) {
            v.setImageViewBitmap(R.id.notif_logo, logo);
        } else {
            v.setImageViewResource(R.id.notif_logo, R.drawable.ic_app_logo);
        }
        if (title.isEmpty()) v.setViewVisibility(R.id.notif_title, View.GONE);
        if (text.isEmpty()) v.setViewVisibility(R.id.notif_text, View.GONE);
    }

    private static String formatWhen(long when) {
        Calendar now = Calendar.getInstance();
        Calendar t = Calendar.getInstance();
        t.setTimeInMillis(when);
        Locale loc = Locale.getDefault();
        boolean sameYear = now.get(Calendar.YEAR) == t.get(Calendar.YEAR);
        boolean sameDay = sameYear && now.get(Calendar.DAY_OF_YEAR) == t.get(Calendar.DAY_OF_YEAR);
        if (sameDay) return new SimpleDateFormat("HH:mm", loc).format(new Date(when));
        if (sameYear) return new SimpleDateFormat("M月d日 HH:mm", loc).format(new Date(when));
        return new SimpleDateFormat("yyyy年M月d日 HH:mm", loc).format(new Date(when));
    }

    /** 从主界面发一条测试通知，用来看锁屏和通知栏里的实际效果。 */
    public static void postTest(Context ctx, Rule rule) {
        ensureRuleChannel(ctx, rule);
        NotificationContent c = new NotificationContent();
        c.title = "测试消息";
        c.collapsedText = "这是「" + rule.aliasName + "」发出的一条测试通知。";
        c.expandedText = c.collapsedText
                + "\n真实消息到来时，这里会显示原通知的标题和内容。";
        c.messageLike = true;
        c.category = Notification.CATEGORY_MESSAGE;
        c.visibility = Notification.VISIBILITY_PUBLIC;
        PendingIntent pi = contentIntent(ctx, rule.sourcePkg, null);
        Notification n = build(ctx, rule, c, System.currentTimeMillis(), pi,
                c.category, 0, c.visibility);
        NotificationManager nm =
                (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.notify(TEST_TAG, TEST_ID, n);
            ForwardHistoryStore.add(ctx, rule, c, true);
        }
        AlertPlayer.play(ctx, rule);
    }

    public static void cancelTest(Context ctx) {
        NotificationManager nm =
                (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(TEST_TAG, TEST_ID);
    }
}
