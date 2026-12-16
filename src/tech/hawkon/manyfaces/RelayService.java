package tech.hawkon.manyfaces;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 通知监听服务：
 * 1. 监听来源 App 通知；
 * 2. 读取标题/正文；
 * 3. 取消来源通知；
 * 4. 用本应用 + 当前规则的身份，通过系统标准通知模板重新发出。
 *
 * 不读取或上传任何联网数据；本应用没有 INTERNET 权限。
 */
public class RelayService extends NotificationListenerService {
    private static final String TAG = "NotifyAlias";
    private static final long USAGE_POLL_INTERVAL_MS = 1000L;
    private static final long USAGE_POLL_INTERVAL_NO_ACCESS_MS = 5000L;
    private static volatile boolean connected = false;
    private static volatile RelayService instance;
    private NotificationManager nm;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Set<String> suppressedRemovals = new HashSet<>();
    private final Set<String> regroupedSources = new HashSet<>();
    private final Map<String, Integer> relayIdBySourceKey = new HashMap<>();
    private final Map<Integer, String> relayKeyById = new HashMap<>();
    private int nextFreshRelayId = 0x40000000;
    private boolean receiverRegistered = false;
    private boolean usagePolling = false;
    private long lastUsagePollAt = 0L;
    private final Runnable usagePollRunnable = new Runnable() {
        @Override
        public void run() {
            pollUsageForForegroundSource();
        }
    };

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
        instance = this;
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
        if (instance == this) instance = null;
        stopUsagePolling();
        mainHandler.removeCallbacksAndMessages(null);
        regroupedSources.clear();
        relayIdBySourceKey.clear();
        relayKeyById.clear();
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
        stopUsagePolling();
        regroupedSources.clear();
        relayIdBySourceKey.clear();
        relayKeyById.clear();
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
        stopUsagePolling();
        try {
            nm.cancelAll();
        } catch (Throwable ignored) {
        }
        regroupedSources.clear();
        relayIdBySourceKey.clear();
        relayKeyById.clear();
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
            String sourceKey = sbn.getKey();
            Integer mappedId = relayIdBySourceKey.get(sourceKey);
            int relayId = mappedId != null ? mappedId
                    : RelayNotificationBuilder.idForKey(sourceKey);
            PendingIntent pi;
            try {
                pi = source.contentIntent;
            } catch (Throwable t) {
                pi = null;
            }
            if (pi == null) pi = RelayNotificationBuilder.contentIntent(this, pkg, null);
            pi = RelayNotificationBuilder.relayOpenIntent(this, pkg, pi, relayId);

            Notification relay = RelayNotificationBuilder.build(
                    this, rule, c, sbn.getPostTime(), pi, c.category,
                    source.number, Notification.VISIBILITY_PUBLIC, true);
            relayIdBySourceKey.put(sourceKey, relayId);
            relayKeyById.put(relayId, sourceKey);
            nm.notify(RelayNotificationBuilder.tagFor(pkg),
                    relayId, relay);
            scheduleGroupSummary(pkg);
            ensureUsagePolling();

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

    /** 从任意一条千面通知进入来源 App 时，清掉该来源的全部千面替代通知，避免读完仍显示未读。 */
    static void clearRelaysForSource(Context context, String sourcePkg) {
        if (context == null || sourcePkg == null || sourcePkg.isEmpty()) return;
        String tag = RelayNotificationBuilder.tagFor(sourcePkg);
        StatusBarNotification[] active = null;
        RelayService service = instance;
        if (service != null) service.regroupedSources.remove(sourcePkg);
        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        try {
            active = manager.getActiveNotifications();
            if (active == null) return;
            for (StatusBarNotification item : active) {
                if (item == null) continue;
                try {
                    if (context.getPackageName().equals(item.getPackageName())
                            && tag.equals(item.getTag())) {
                        if (service != null) {
                            String sourceKey = service.relayKeyById.remove(item.getId());
                            if (sourceKey != null) {
                                Integer mapped = service.relayIdBySourceKey.get(sourceKey);
                                if (mapped != null && mapped == item.getId()) {
                                    service.relayIdBySourceKey.remove(sourceKey);
                                }
                            }
                        }
                        manager.cancel(tag, item.getId());
                    }
                } catch (Throwable ignored) {
                }
            }
            manager.cancel(RelayNotificationBuilder.groupTagFor(sourcePkg),
                    RelayNotificationBuilder.GROUP_SUMMARY_ID);
        } catch (Throwable ignored) {
        }
    }

    private void scheduleGroupSummary(String sourcePkg) {
        if (sourcePkg == null || sourcePkg.isEmpty()) return;
        // NotificationListenerService 的活跃列表在 nm.notify 之后可能晚一拍；
        // 延后一点再数，避免组摘要少算一条。
        mainHandler.postDelayed(() -> updateGroupSummary(sourcePkg), 300);
    }

    /** 统计同一来源仍在显示的替代通知，并刷新或移除组摘要。 */
    private void updateGroupSummary(String sourcePkg) {
        if (nm == null || sourcePkg == null) return;
        Rule rule = RuleStore.findRuleBySource(this, sourcePkg);
        String summaryTag = RelayNotificationBuilder.groupTagFor(sourcePkg);
        if (rule == null) {
            regroupedSources.remove(sourcePkg);
            try {
                nm.cancel(summaryTag, RelayNotificationBuilder.GROUP_SUMMARY_ID);
            } catch (Throwable ignored) {
            }
            return;
        }
        String relayTag = RelayNotificationBuilder.tagFor(sourcePkg);
        List<StatusBarNotification> children = new ArrayList<>();
        try {
            StatusBarNotification[] active = nm.getActiveNotifications();
            if (active != null) {
                for (StatusBarNotification item : active) {
                    if (item == null) continue;
                    if (getPackageName().equals(item.getPackageName())
                            && relayTag.equals(item.getTag())) {
                        children.add(item);
                    }
                }
            }
        } catch (Throwable t) {
            return;
        }
        int count = children.size();
        if (count < 2) {
            regroupedSources.remove(sourcePkg);
            try {
                nm.cancel(summaryTag, RelayNotificationBuilder.GROUP_SUMMARY_ID);
            } catch (Throwable ignored) {
            }
            return;
        }
        try {
            if (!regroupedSources.contains(sourcePkg)) {
                // Android 不会在锁屏/通知栏展开时把已显示的顶部通知再移进组。
                // 首次成组时把子通知换成全新的通知 ID 重新发布，让它们成为新通知。
                regroupedSources.add(sourcePkg);
                List<Integer> freshIds = new ArrayList<>();
                for (int i = 0; i < children.size(); i++) freshIds.add(freshRelayId());
                for (StatusBarNotification child : children) {
                    nm.cancel(relayTag, child.getId());
                }
                for (int i = 0; i < children.size(); i++) {
                    StatusBarNotification child = children.get(i);
                    String sourceKey = relayKeyById.remove(child.getId());
                    int freshId = freshIds.get(i);
                    if (sourceKey != null) {
                        relayIdBySourceKey.put(sourceKey, freshId);
                        relayKeyById.put(freshId, sourceKey);
                    }
                    try {
                        nm.notify(relayTag, freshId, child.getNotification());
                    } catch (Throwable t) {
                        Log.w(TAG, "regroup child notify failed", t);
                    }
                }
                Notification summary = RelayNotificationBuilder.buildGroupSummary(
                        this, rule, count);
                nm.notify(summaryTag, RelayNotificationBuilder.GROUP_SUMMARY_ID, summary);
                return;
            }
            Notification summary = RelayNotificationBuilder.buildGroupSummary(
                    this, rule, count);
            nm.notify(summaryTag, RelayNotificationBuilder.GROUP_SUMMARY_ID, summary);
        } catch (Throwable ignored) {
        }
    }

    private int freshRelayId() {
        do {
            nextFreshRelayId++;
            if (nextFreshRelayId == 0) nextFreshRelayId = 1;
        } while (relayKeyById.containsKey(nextFreshRelayId));
        return nextFreshRelayId;
    }

    private void ensureUsagePolling() {
        if (usagePolling) return;
        usagePolling = true;
        lastUsagePollAt = System.currentTimeMillis();
        long delay = UsageAccess.isGranted(this)
                ? USAGE_POLL_INTERVAL_MS : USAGE_POLL_INTERVAL_NO_ACCESS_MS;
        mainHandler.postDelayed(usagePollRunnable, delay);
    }

    private void stopUsagePolling() {
        mainHandler.removeCallbacks(usagePollRunnable);
        usagePolling = false;
        lastUsagePollAt = 0L;
    }

    private Set<String> activeRelaySources() {
        Set<String> sources = new HashSet<>();
        try {
            StatusBarNotification[] active = nm == null ? null : nm.getActiveNotifications();
            if (active != null) {
                for (StatusBarNotification item : active) {
                    if (item == null) continue;
                    if (!getPackageName().equals(item.getPackageName())) continue;
                    String sourcePkg =
                            RelayNotificationBuilder.sourcePkgFromRelayTag(item.getTag());
                    if (sourcePkg != null && !sourcePkg.isEmpty()) sources.add(sourcePkg);
                }
            }
        } catch (Throwable ignored) {
        }
        return sources;
    }

    @SuppressWarnings("deprecation")
    private void pollUsageForForegroundSource() {
        usagePolling = false;
        if (nm == null) {
            lastUsagePollAt = 0L;
            return;
        }
        Set<String> sources = activeRelaySources();
        if (sources.isEmpty()) {
            lastUsagePollAt = 0L;
            return;
        }
        long now = System.currentTimeMillis();
        long begin = lastUsagePollAt > 0L && lastUsagePollAt <= now ? lastUsagePollAt : now;
        lastUsagePollAt = now;
        boolean granted = UsageAccess.isGranted(this);
        if (granted) {
            try {
                UsageStatsManager usage = (UsageStatsManager)
                        getSystemService(Context.USAGE_STATS_SERVICE);
                if (usage != null) {
                    UsageEvents events = usage.queryEvents(begin, now);
                    if (events != null) {
                        UsageEvents.Event event = new UsageEvents.Event();
                        while (events.hasNextEvent()) {
                            events.getNextEvent(event);
                            if (event.getEventType()
                                    != UsageEvents.Event.MOVE_TO_FOREGROUND) continue;
                            String eventPkg = event.getPackageName();
                            if (eventPkg != null && sources.remove(eventPkg)) {
                                clearRelaysForSource(this, eventPkg);
                            }
                        }
                    }
                }
            } catch (Throwable t) {
                Log.w(TAG, "usage stats poll failed", t);
            }
        }
        if (activeRelaySources().isEmpty()) {
            lastUsagePollAt = 0L;
            return;
        }
        usagePolling = true;
        long delay = granted ? USAGE_POLL_INTERVAL_MS : USAGE_POLL_INTERVAL_NO_ACCESS_MS;
        mainHandler.postDelayed(usagePollRunnable, delay);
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
        if (pkg == null || pkg.isEmpty()) return;
        if (getPackageName().equals(pkg)) {
            String sourcePkg = null;
            try {
                sourcePkg = RelayNotificationBuilder.sourcePkgFromRelayTag(sbn.getTag());
            } catch (Throwable ignored) {
            }
            if (sourcePkg != null && !sourcePkg.isEmpty()) {
                String removedKey = relayKeyById.remove(sbn.getId());
                if (removedKey != null) {
                    Integer mapped = relayIdBySourceKey.get(removedKey);
                    if (mapped != null && mapped == sbn.getId()) {
                        relayIdBySourceKey.remove(removedKey);
                    }
                }
                scheduleGroupSummary(sourcePkg);
            }
            return;
        }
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
