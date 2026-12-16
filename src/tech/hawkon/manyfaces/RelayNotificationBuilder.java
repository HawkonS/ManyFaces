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
import java.util.List;

/**
 * 用系统标准通知模板构造通知。
 *
 * 关键点：不使用自定义 contentView。HyperOS 的 MiuiPromoter 会把所有带自定义
 * contentView 的通知提升到顶层，导致同一来源的通知无法折叠成组。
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
    private static final String GROUP_KEY_PREFIX = "manyfaces:";
    private static final String GROUP_TAG_PREFIX = "alias_group:";
    public static final int GROUP_SUMMARY_ID = 0x4D46534D; // "MFSM"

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

    public static String groupKeyFor(String sourcePkg) {
        return GROUP_KEY_PREFIX + (sourcePkg == null ? "" : sourcePkg);
    }

    public static String groupTagFor(String sourcePkg) {
        return GROUP_TAG_PREFIX + (sourcePkg == null ? "" : sourcePkg);
    }

    public static String sourcePkgFromRelayTag(String tag) {
        if (tag == null || !tag.startsWith(TAG_PREFIX)) return null;
        return tag.substring(TAG_PREFIX.length());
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

    /** 点击千面通知时先经过透明跳板清理同源替代通知，再交回来源通知原来的跳转目标。 */
    public static PendingIntent relayOpenIntent(Context ctx, String sourcePkg,
                                                PendingIntent original, int requestCode) {
        Intent intent = new Intent(ctx, RelayOpenActivity.class);
        intent.setData(Uri.parse("manyfaces://relay-open/"
                + Uri.encode(sourcePkg == null ? "" : sourcePkg) + "/" + requestCode));
        intent.putExtra(RelayOpenActivity.EXTRA_SOURCE_PACKAGE, sourcePkg);
        intent.putExtra(RelayOpenActivity.EXTRA_ORIGINAL_INTENT, original);
        return PendingIntent.getActivity(ctx, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static Notification build(Context ctx, Rule rule, NotificationContent c,
                                     long when, PendingIntent contentIntent,
                                     String sourceCategory, int number, int visibility) {
        return build(ctx, rule, c, when, contentIntent, sourceCategory, number, visibility, false);
    }

    public static Notification build(Context ctx, Rule rule, NotificationContent c,
                                     long when, PendingIntent contentIntent,
                                     String sourceCategory, int number, int visibility,
                                     boolean grouped) {
        ensureRuleChannel(ctx, rule);
        if (when <= 0) when = System.currentTimeMillis();
        String title = c.title == null ? "" : c.title;
        String collapsed = c.collapsedText == null ? "" : c.collapsedText;
        String expanded = c.expandedText == null || c.expandedText.isEmpty() ? collapsed : c.expandedText;
        String displayTitle = rule.aliasName == null ? "" : rule.aliasName;
        String body = collapsed;
        String bigBody = expanded;
        if (!title.isEmpty() && !title.equals(displayTitle)) {
            body = collapsed.isEmpty() ? title : title + "：" + collapsed;
            bigBody = expanded.isEmpty() ? title : title + "：" + expanded;
        }

        int logoPx = Math.max(64, Math.round(36f * ctx.getResources().getDisplayMetrics().density));
        Bitmap logo = IconUtils.loadLogo(ctx, rule, logoPx);

        // HyperOS 的 MiuiPromoter 会把带自定义 contentView 的通知提升出组，
        // 因此使用系统标准模板（contentView 为 null），才能让同一来源的通知正常折叠。
        Notification.Builder b = new Notification.Builder(ctx, channelIdFor(rule))
                .setSmallIcon(IconUtils.smallIcon(ctx, rule))
                .setContentTitle(displayTitle)
                .setContentText(body)
                .setWhen(when)
                .setShowWhen(false)
                .setAutoCancel(true)
                .setLocalOnly(true)
                .setVisibility(visibility)
                .setContentIntent(contentIntent);
        if (logo != null) {
            b.setLargeIcon(logo);
        }
        if (sourceCategory != null) b.setCategory(sourceCategory);
        if (number > 0) b.setNumber(number);
        if (grouped) {
            b.setGroup(groupKeyFor(rule.sourcePkg));
            // 系统提醒交给组摘要，避免每个子通知各弹一次 HeadsUp、被逐条提升出组。
            b.setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY);
        }
        if (!body.isEmpty()) {
            b.setStyle(new Notification.BigTextStyle().bigText(bigBody));
        }
        Notification n = b.build();
        // 只有系统通知才有；作为防泄漏兜底清掉。
        n.extras.remove("android.substName");
        return n;
    }

    /** 同一来源的一组替代通知的组摘要；真实文案由系统从各子通知中提取。 */
    public static Notification buildGroupSummary(Context ctx, Rule rule, int count) {
        ensureRuleChannel(ctx, rule);
        String title = Math.max(1, count) + " 条新通知";
        Notification.Builder b = new Notification.Builder(ctx, channelIdFor(rule))
                .setSmallIcon(IconUtils.smallIcon(ctx, rule))
                .setContentTitle(rule.aliasName == null ? "" : rule.aliasName)
                .setContentText(title + " · 点击展开")
                .setContentIntent(relayOpenIntent(ctx, rule.sourcePkg, null,
                        GROUP_SUMMARY_ID))
                .setWhen(System.currentTimeMillis())
                .setShowWhen(false)
                .setAutoCancel(true)
                .setLocalOnly(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setNumber(Math.max(1, count))
                .setGroup(groupKeyFor(rule.sourcePkg))
                .setGroupSummary(true)
                .setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY);
        Notification n = b.build();
        n.extras.remove("android.substName");
        return n;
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
