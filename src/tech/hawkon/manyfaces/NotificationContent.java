package tech.hawkon.manyfaces;

import android.app.Notification;
import android.app.Person;
import android.os.Bundle;
import android.os.Parcelable;

import java.util.ArrayList;
import java.util.List;

/** 从来源通知中提取需要转发的文字；不转发原通知的布局/图片，避免跨应用布局限制。 */
public final class NotificationContent {
    public String title = "";
    public String collapsedText = "";
    public String expandedText = "";
    public boolean messageLike = false;
    public int visibility = Notification.VISIBILITY_PRIVATE;
    public String category = null;

    private static String str(CharSequence cs) {
        return cs == null ? "" : cs.toString();
    }

    private static String limit(String s, int max) {
        if (s == null) return "";
        // 避免把过长的营销文案通过 Binder 传给 SystemUI。
        return s.length() > max ? s.substring(0, max) + "…" : s;
    }

    private static String join(List<String> lines) {
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            if (line == null || line.isEmpty()) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(line);
        }
        return sb.toString();
    }

    /** 没有可显示的文字时返回 null。 */
    public static NotificationContent extract(Notification n) {
        if (n == null) return null;
        Bundle extras;
        try {
            extras = n.extras;
        } catch (Throwable t) {
            return null;
        }
        if (extras == null) return null;

        NotificationContent out = new NotificationContent();
        out.visibility = n.visibility;
        out.category = n.category;
        boolean isMessage = Notification.CATEGORY_MESSAGE.equals(n.category);

        String title = str(extras.getCharSequence(Notification.EXTRA_TITLE));
        String titleBig = str(extras.getCharSequence(Notification.EXTRA_TITLE_BIG));
        if (title.isEmpty()) title = titleBig;
        String text = str(extras.getCharSequence(Notification.EXTRA_TEXT));
        String bigText = str(extras.getCharSequence(Notification.EXTRA_BIG_TEXT));

        StringBuilder lineBuf = new StringBuilder();
        CharSequence[] lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
        if (lines != null) {
            for (CharSequence line : lines) {
                String s = str(line);
                if (s.isEmpty()) continue;
                if (lineBuf.length() > 0) lineBuf.append('\n');
                lineBuf.append(s);
            }
        }
        String textLines = lineBuf.toString();

        // MessagingStyle 的消息以 Bundle 数组存在 android.messages 中。
        List<String> messages = new ArrayList<>();
        try {
            Parcelable[] arr = extras.getParcelableArray(Notification.EXTRA_MESSAGES);
            if (arr != null) {
                for (Parcelable p : arr) {
                    if (!(p instanceof Bundle)) continue;
                    Bundle mb = (Bundle) p;
                    CharSequence mt = mb.getCharSequence("text");
                    if (mt == null) continue;
                    String sender = "";
                    Object person = mb.getParcelable("sender_person");
                    if (person instanceof Person) {
                        CharSequence pn = ((Person) person).getName();
                        if (pn != null) sender = pn.toString();
                    }
                    if (sender.isEmpty()) {
                        CharSequence sn = mb.getCharSequence("sender");
                        if (sn != null) sender = sn.toString();
                    }
                    String mtStr = mt.toString();
                    messages.add(sender.isEmpty() ? mtStr : sender + "：" + mtStr);
                    isMessage = true;
                }
            }
        } catch (Throwable ignored) {
        }
        String conversationTitle = str(extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE));
        if (!conversationTitle.isEmpty()) isMessage = true;

        String messagesText = join(messages);

        // 标题缺失时，尽量从会话标题/最后一位发送者补齐。
        if (title.isEmpty() && !conversationTitle.isEmpty()) title = conversationTitle;
        if (title.isEmpty() && !messages.isEmpty()) {
            try {
                Parcelable[] arr = extras.getParcelableArray(Notification.EXTRA_MESSAGES);
                if (arr != null && arr.length > 0 && arr[arr.length - 1] instanceof Bundle) {
                    Bundle mb = (Bundle) arr[arr.length - 1];
                    String sender = "";
                    Object person = mb.getParcelable("sender_person");
                    if (person instanceof Person && ((Person) person).getName() != null) {
                        sender = ((Person) person).getName().toString();
                    }
                    if (sender.isEmpty()) {
                        CharSequence sn = mb.getCharSequence("sender");
                        if (sn != null) sender = sn.toString();
                    }
                    if (!sender.isEmpty()) title = sender;
                }
            } catch (Throwable ignored) {
            }
        }

        if (text.isEmpty()) {
            if (!messages.isEmpty()) text = messages.get(messages.size() - 1);
            else if (!textLines.isEmpty()) text = textLines;
        }

        // 展开后的正文优先取更完整的内容。
        String expanded = text;
        if (!messages.isEmpty() && messages.size() > 1) {
            expanded = messagesText;
        } else if (bigText.length() > expanded.length()) {
            expanded = bigText;
        } else if (textLines.length() > expanded.length()) {
            expanded = textLines;
        } else if (messagesText.length() > expanded.length()) {
            expanded = messagesText;
        }

        out.title = limit(title.trim(), 200);
        out.collapsedText = limit(text.trim(), 1000);
        out.expandedText = limit(expanded.trim(), 4000);
        out.messageLike = isMessage;
        if (out.title.isEmpty() && out.collapsedText.isEmpty()) return null;
        if (out.title.isEmpty()) {
            out.title = out.collapsedText;
            out.collapsedText = "";
            if (out.expandedText.equals(out.title)) out.expandedText = "";
        }
        return out;
    }
}
