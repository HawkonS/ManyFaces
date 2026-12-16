package tech.hawkon.manyfaces;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 本机转发记录：存显示名称、展示文案和用于点击跳转的来源包名；不显示来源 App 名称。
 * 最多保留最近 200 条，卸载应用时随私有数据一起删除。
 */
public final class ForwardHistoryStore {
    public static final String ACTION_CHANGED =
            "tech.hawkon.manyfaces.ACTION_HISTORY_CHANGED";
    public static final int MAX_ENTRIES = 200;

    private static final String PREFS = "manyfaces";
    private static final String KEY_ENTRIES = "history_v1";

    private ForwardHistoryStore() {
    }

    public static final class Entry {
        public String id = "";
        public String aliasName = "";
        public String title = "";
        public String text = "";
        /** 仅用于点击记录时打开来源 App，不展示。 */
        public String sourcePkg = "";
        public long timestamp = 0L;
        public boolean test = false;

        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id);
                o.put("aliasName", aliasName);
                o.put("title", title);
                o.put("text", text);
                o.put("sourcePkg", sourcePkg);
                o.put("timestamp", timestamp);
                o.put("test", test);
            } catch (Throwable ignored) {
            }
            return o;
        }

        static Entry fromJson(JSONObject o) {
            Entry e = new Entry();
            e.id = o.optString("id", "");
            e.aliasName = o.optString("aliasName", "");
            e.title = o.optString("title", "");
            e.text = o.optString("text", "");
            e.sourcePkg = o.optString("sourcePkg", "");
            e.timestamp = o.optLong("timestamp", 0L);
            e.test = o.optBoolean("test", false);
            if (e.id.isEmpty()) e.id = UUID.randomUUID().toString();
            return e;
        }
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized List<Entry> load(Context c) {
        List<Entry> out = new ArrayList<>();
        String raw = prefs(c).getString(KEY_ENTRIES, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(Entry.fromJson(o));
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    /** 在转发成功后调用；新记录排在最前。 */
    public static synchronized void add(Context c, Rule rule, NotificationContent content,
                                        boolean test) {
        if (c == null || content == null) return;
        List<Entry> list = load(c);
        Entry e = new Entry();
        e.id = UUID.randomUUID().toString();
        e.aliasName = rule == null || rule.aliasName == null ? "" : rule.aliasName.trim();
        e.title = content.title == null ? "" : content.title;
        String text = content.collapsedText == null ? "" : content.collapsedText;
        if (text.isEmpty() && content.expandedText != null) {
            text = content.expandedText;
        }
        e.text = text;
        e.sourcePkg = rule == null || rule.sourcePkg == null ? "" : rule.sourcePkg.trim();
        e.timestamp = System.currentTimeMillis();
        e.test = test;
        list.add(0, e);
        if (list.size() > MAX_ENTRIES) {
            list = new ArrayList<>(list.subList(0, MAX_ENTRIES));
        }
        JSONArray arr = new JSONArray();
        for (Entry item : list) arr.put(item.toJson());
        prefs(c).edit().putString(KEY_ENTRIES, arr.toString()).apply();
        notifyChanged(c);
    }

    /**
     * 打开旧记录时找不到它自己的来源包名，就按显示名称在当前规则里回退查找；
     * 只有能唯一确定来源 App 时才返回结果。
     */
    public static String resolveSourcePkg(Context c, Entry entry) {
        if (entry == null) return "";
        if (entry.sourcePkg != null && !entry.sourcePkg.trim().isEmpty()) {
            return entry.sourcePkg.trim();
        }
        if (c == null) return "";
        String alias = entry.aliasName == null ? "" : entry.aliasName.trim();
        if (alias.isEmpty()) return "";
        String found = "";
        for (Rule rule : RuleStore.loadRules(c)) {
            if (rule == null || rule.aliasName == null || rule.sourcePkg == null) continue;
            if (!alias.equals(rule.aliasName.trim())) continue;
            String pkg = rule.sourcePkg.trim();
            if (pkg.isEmpty()) continue;
            if (!found.isEmpty() && !found.equals(pkg)) return "";
            found = pkg;
        }
        return found;
    }

    public static synchronized void clear(Context c) {
        if (c == null) return;
        prefs(c).edit().remove(KEY_ENTRIES).apply();
        notifyChanged(c);
    }

    private static void notifyChanged(Context c) {
        try {
            Intent i = new Intent(ACTION_CHANGED);
            i.setPackage(c.getPackageName());
            c.sendBroadcast(i);
        } catch (Throwable ignored) {
        }
    }
}
