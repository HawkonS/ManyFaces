package tech.hawkon.manyfaces;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import java.util.HashSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 通知监听服务：
 * 1. 监听来源 App 通知；
 * 2. 读取标题/正文；
 * 3. 取消来源通知；
 * 4. 用本应用 + 当前规则的 RemoteViews 重新发出。
 *
 * 不读取或上传任何联网数据；本应用没有 INTERNET 权限。
 */
public class RelayService extends NotificationListenerService {
    private static final String TAG = "NotifyAlias";
    private static volatile boolean connected = false;
    private NotificationManager nm;
    private final Set<String> suppressedRemovals = new HashSet<>();
    private boolean receiverRegistered = false;

    private final BroadcastReceiver reloadReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshFromActive();
        }
    };

    /** 供同进程的 MainActivity 判断是否需要请求系统重新绑定监听服务。 */
    public static boolean isConnected() {
        return connected;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        RelayNotificationBuilder.cleanupLegacyChannels(this);
        IntentFilter f = new IntentFilter(RuleStore.ACTION_RELOAD);
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(reloadReceiver, f, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(reloadReceiver, f);
            }
            receiverRegistered = true;
        } catch (Throwable t) {
            Log.w(TAG, "registerReceiver failed", t);
        }
    }

    @Override
    public void onDestroy() {
        connected = false;
        if (receiverRegistered) {
            try {
                unregisterReceiver(reloadReceiver);
            } catch (Throwable ignored) {
            }
            receiverRegistered = false;
        }
        super.onDestroy();
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        connected = true;
        refreshFromActive();
    }

    @Override
    public void onListenerDisconnected() {
        connected = false;
        AlertPlayer.stop();
        // 权限被撤销或系统解绑时清掉我们发出的千面通知，避免留下无法管理的残留。
        try {
            if (nm != null) nm.cancelAll();
        } catch (Throwable ignored) {
        }
        super.onListenerDisconnected();
    }

    /** 重新同步：清掉本应用已发的千面通知，再处理当前仍然活跃的来源通知。 */
    private void refreshFromActive() {
        if (nm == null) return;
        try {
            nm.cancelAll();
        } catch (Throwable ignored) {
        }
        // 确保每条规则都有独立通知渠道（即使还没有收到过通知）。
        try {
            for (Rule r : RuleStore.loadRules(this)) {
                RelayNotificationBuilder.ensureRuleChannel(this, r);
            }
        } catch (Throwable ignored) {
        }
        if (!RuleStore.isMasterEnabled(this)) return;
        StatusBarNotification[] active;
        try {
            active = getActiveNotifications();
        } catch (Throwable t) {
            Log.w(TAG, "getActiveNotifications failed", t);
            return;
        }
        if (active == null) return;
        for (StatusBarNotification sbn : active) {
            if (sbn == null) continue;
            if (getPackageName().equals(sbn.getPackageName())) continue;
            handlePosted(sbn, false);
        }
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        handlePosted(sbn, true);
    }

    private void handlePosted(StatusBarNotification sbn, boolean allowAlert) {
        if (sbn == null || nm == null) return;
        String pkg;
        try {
            pkg = sbn.getPackageName();
        } catch (Throwable t) {
            return;
        }
        if (pkg == null || pkg.isEmpty() || getPackageName().equals(pkg)) return;
        if (!RuleStore.isMasterEnabled(this)) return;

        Rule rule;
        try {
            rule = RuleStore.findRuleBySource(this, pkg);
        } catch (Throwable t) {
            rule = null;
        }
        if (rule == null || !rule.enabled) return;

        Notification source;
        try {
            source = sbn.getNotification();
        } catch (Throwable t) {
            return;
        }
        if (source == null) return;
        int flags = source.flags;

        // 分组摘要没有可读内容，但标题栏会暴露原应用名称；直接撤回。
        if ((flags & Notification.FLAG_GROUP_SUMMARY) != 0) {
            safeCancel(sbn.getKey());
            return;
        }
        // 前台服务/常驻通知不动，避免影响来源 App 的正常运行。
        if ((flags & Notification.FLAG_FOREGROUND_SERVICE) != 0 || !sbn.isClearable()) return;

        NotificationContent c;
        try {
            c = NotificationContent.extract(source);
        } catch (Throwable t) {
            Log.w(TAG, "extract failed", t);
            return;
        }
        if (c == null) return;
        if (rule.onlyMessage && !c.messageLike) return;
        if (rule.scrubSourceName) scrubSourceName(rule, c);

        try {
            PendingIntent pi;
            try {
                pi = source.contentIntent;
            } catch (Throwable t) {
                pi = null;
            }
            if (pi == null) pi = RelayNotificationBuilder.contentIntent(this, pkg, null);

            Notification relay = RelayNotificationBuilder.build(
                    this, rule, c, sbn.getPostTime(), pi, c.category,
                    source.number, Notification.VISIBILITY_PUBLIC);
            nm.notify(RelayNotificationBuilder.tagFor(pkg),
                    RelayNotificationBuilder.idForKey(sbn.getKey()), relay);

            // 之后系统会回调对应 key 的 onNotificationRemoved；那是我们自己撤回造成的，
            // 不能误伤刚发出去的千面通知。
            synchronized (suppressedRemovals) {
                suppressedRemovals.add(sbn.getKey());
            }
            safeCancel(sbn.getKey());
            if (allowAlert) {
                ForwardHistoryStore.add(this, rule, c, false);
                AlertPlayer.play(this, rule);
            }
        } catch (Throwable t) {
            Log.w(TAG, "relay failed for " + pkg, t);
        }
    }

    private void safeCancel(String key) {
        try {
            cancelNotification(key);
        } catch (Throwable t) {
            Log.w(TAG, "cancelNotification failed", t);
        }
    }

    /**
     * 把通知标题/正文中出现的来源 App 名（含去掉空格、去掉短后缀这类型常见变体）
     * 替换为规则里设置的显示名称。仅使用一次正则替换，避免在别名里递归替换。
     */
    private static void scrubSourceName(Rule rule, NotificationContent c) {
        if (rule == null || c == null) return;
        String label = rule.sourceLabel == null ? "" : rule.sourceLabel.trim();
        String alias = rule.aliasName == null ? "" : rule.aliasName.trim();
        if (label.isEmpty() || alias.isEmpty()) return;

        LinkedHashSet<String> variants = new LinkedHashSet<>();
        variants.add(label);
        variants.add(label.replaceAll("\\s+", ""));
        // 去掉末尾的短英文后缀：例如「XX X」→「XX」、「XX Lite」→「XX」。
        String base = label.replaceAll("\\s+[A-Za-z0-9]{1,3}$", "").trim();
        if (!base.isEmpty() && base.length() >= 2) variants.add(base);
        // 去掉末尾括号内容。
        String noParen = label.replaceAll("\\s*[（(][^）)]*[）)]\\s*$", "").trim();
        if (!noParen.isEmpty() && noParen.length() >= 2) variants.add(noParen);

        List<String> candidates = new ArrayList<>();
        for (String v : variants) {
            if (v != null && v.length() >= 2) candidates.add(v);
        }
        if (candidates.isEmpty()) return;
        Collections.sort(candidates, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                return Integer.compare(b.length(), a.length());
            }
        });

        StringBuilder alt = new StringBuilder();
        for (String v : candidates) {
            if (alt.length() > 0) alt.append('|');
            alt.append(Pattern.quote(v));
        }
        Pattern pattern = Pattern.compile(alt.toString(),
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

        c.title = scrubText(pattern, c.title, alias);
        c.collapsedText = scrubText(pattern, c.collapsedText, alias);
        c.expandedText = scrubText(pattern, c.expandedText, alias);

        // 如果原标题只是 App 名，替换后等于显示名；这时标题和头部别名重复，直接隐藏标题。
        if (c.collapsedText != null && !c.collapsedText.trim().isEmpty()
                && c.title != null && c.title.trim().equals(alias)) {
            c.title = "";
        }
    }

    private static String scrubText(Pattern pattern, String text, String alias) {
        if (text == null || text.isEmpty()) return text;
        return pattern.matcher(text).replaceAll(Matcher.quoteReplacement(alias));
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        handleRemoved(sbn);
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn, RankingMap rankingMap) {
        handleRemoved(sbn);
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn, RankingMap rankingMap, int reason) {
        handleRemoved(sbn);
    }

    private void handleRemoved(StatusBarNotification sbn) {
        if (sbn == null || nm == null) return;
        String pkg;
        try {
            pkg = sbn.getPackageName();
        } catch (Throwable t) {
            return;
        }
        if (pkg == null || pkg.isEmpty() || getPackageName().equals(pkg)) return;
        String key = sbn.getKey();
        synchronized (suppressedRemovals) {
            if (suppressedRemovals.remove(key)) {
                // 这是我们自己撤回来源通知触发的移除事件。
                return;
            }
        }
        try {
            nm.cancel(RelayNotificationBuilder.tagFor(pkg), RelayNotificationBuilder.idForKey(key));
        } catch (Throwable ignored) {
        }
    }
}
