package tech.hawkon.manyfaces;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 规则和总开关都保存到私有 SharedPreferences 中，不联网。 */
public final class RuleStore {
    public static final String ACTION_RELOAD = "tech.hawkon.manyfaces.ACTION_RELOAD";

    private static final String PREFS = "manyfaces";
    private static final String KEY_RULES = "rules_v1";
    private static final String KEY_MASTER = "master_enabled";

    private RuleStore() {
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized List<Rule> loadRules(Context c) {
        List<Rule> out = new ArrayList<>();
        String raw = prefs(c).getString(KEY_RULES, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Rule r = Rule.fromJson(o);
                if (r.id.isEmpty() || r.sourcePkg.isEmpty()) continue;
                out.add(r);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public static synchronized void saveRules(Context c, List<Rule> rules) {
        JSONArray arr = new JSONArray();
        for (Rule r : rules) arr.put(r.toJson());
        prefs(c).edit().putString(KEY_RULES, arr.toString()).apply();
        notifyReload(c);
    }

    public static synchronized void saveRule(Context c, Rule rule) {
        List<Rule> list = loadRules(c);
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(rule.id)) {
                list.set(i, rule);
                replaced = true;
                break;
            }
        }
        if (!replaced) list.add(rule);
        saveRules(c, list);
    }

    public static synchronized void deleteRule(Context c, String id) {
        List<Rule> list = loadRules(c);
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).id.equals(id)) list.remove(i);
        }
        saveRules(c, list);
    }

    public static synchronized Rule findById(Context c, String id) {
        for (Rule r : loadRules(c)) {
            if (r.id.equals(id)) return r;
        }
        return null;
    }

    public static synchronized Rule findRuleBySource(Context c, String pkg) {
        for (Rule r : loadRules(c)) {
            if (r.sourcePkg.equals(pkg)) return r;
        }
        return null;
    }

    public static boolean isMasterEnabled(Context c) {
        return prefs(c).getBoolean(KEY_MASTER, true);
    }

    public static void setMasterEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean(KEY_MASTER, enabled).apply();
        notifyReload(c);
    }

    /** 提醒正在运行的监听服务重新读取规则。 */
    public static void notifyReload(Context c) {
        Intent i = new Intent(ACTION_RELOAD);
        i.setPackage(c.getPackageName());
        c.sendBroadcast(i);
    }
}
