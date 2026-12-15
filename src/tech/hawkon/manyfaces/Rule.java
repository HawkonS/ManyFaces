package tech.hawkon.manyfaces;

import org.json.JSONException;
import org.json.JSONObject;

/** 一条转发规则：把某个来源 App 的通知，用自定义名称和 LOGO 重新发出。 */
public final class Rule {
    public String id = "";
    public String sourcePkg = "";
    public String sourceLabel = "";
    public String aliasName = "";
    public String logoPath = "";
    public boolean enabled = true;
    public boolean onlyMessage = false;
    /** "default" = 系统默认提示音；"" = 静音；其他 = 具体铃声音 Uri。 */
    public String soundUri = RelayNotificationBuilder.SOUND_DEFAULT;
    public boolean vibrate = true;
    /** 把标题/正文中出现的来源 App 名称替换为 aliasName。 */
    public boolean scrubSourceName = true;

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("sourcePkg", sourcePkg);
            o.put("sourceLabel", sourceLabel);
            o.put("aliasName", aliasName);
            o.put("logoPath", logoPath);
            o.put("enabled", enabled);
            o.put("onlyMessage", onlyMessage);
            o.put("soundUri", soundUri == null ? RelayNotificationBuilder.SOUND_DEFAULT : soundUri);
            o.put("vibrate", vibrate);
            o.put("scrubSourceName", scrubSourceName);
        } catch (JSONException ignored) {
        }
        return o;
    }

    public static Rule fromJson(JSONObject o) {
        Rule r = new Rule();
        r.id = o.optString("id", "");
        r.sourcePkg = o.optString("sourcePkg", "");
        r.sourceLabel = o.optString("sourceLabel", "");
        r.aliasName = o.optString("aliasName", "");
        r.logoPath = o.optString("logoPath", "");
        r.enabled = o.optBoolean("enabled", true);
        r.onlyMessage = o.optBoolean("onlyMessage", false);
        r.soundUri = o.optString("soundUri", RelayNotificationBuilder.SOUND_DEFAULT);
        r.vibrate = o.optBoolean("vibrate", true);
        r.scrubSourceName = o.optBoolean("scrubSourceName", true);
        return r;
    }
}
