package tech.hawkon.manyfaces;

import android.app.NotificationManager;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

/**
 * HyperOS 会默认关闭新通知渠道的声音和振动，因此这里按规则自行播放。
 * 只负责提醒，不修改展示渠道；会遵循铃声模式与勿扰状态。
 */
final class AlertPlayer {
    private static final long[] VIBRATION_PATTERN = new long[]{0, 200, 100, 200};
    private static Ringtone currentRingtone;

    private AlertPlayer() {
    }

    static void play(Context context, Rule rule) {
        if (context == null || rule == null) return;
        try {
            NotificationManager nm = (NotificationManager)
                    context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                if (!nm.areNotificationsEnabled()) return;
                if (nm.getCurrentInterruptionFilter()
                        != NotificationManager.INTERRUPTION_FILTER_ALL) return;
            }
            AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            int ringer = am == null ? AudioManager.RINGER_MODE_NORMAL : am.getRingerMode();
            if (ringer == AudioManager.RINGER_MODE_SILENT) return;
            if (ringer == AudioManager.RINGER_MODE_NORMAL
                    && rule.soundUri != null && !rule.soundUri.isEmpty()) {
                playSound(context, rule.soundUri);
            }
            if (rule.vibrate) vibrate(context);
        } catch (Throwable ignored) {
            // 提醒播放失败不能影响通知转发。
        }
    }

    private static synchronized void playSound(Context context, String soundUri) {
        try {
            Uri uri = RelayNotificationBuilder.resolveSoundUri(context, soundUri);
            if (uri == null) return;
            Ringtone ringtone = RingtoneManager.getRingtone(context, uri);
            if (ringtone == null) return;
            if (currentRingtone != null) {
                try {
                    currentRingtone.stop();
                } catch (Throwable ignored) {
                }
            }
            currentRingtone = ringtone;
            ringtone.play();
        } catch (Throwable ignored) {
        }
    }

    private static void vibrate(Context context) {
        try {
            VibrationEffect effect = VibrationEffect.createWaveform(VIBRATION_PATTERN, -1);
            if (Build.VERSION.SDK_INT >= 31) {
                VibratorManager manager = (VibratorManager)
                        context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                if (manager == null) return;
                VibrationAttributes attributes = new VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_NOTIFICATION)
                        .build();
                manager.getDefaultVibrator().vibrate(effect, attributes);
            } else {
                Vibrator vibrator = (Vibrator)
                        context.getSystemService(Context.VIBRATOR_SERVICE);
                if (vibrator == null) return;
                AudioAttributes attributes = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build();
                vibrator.vibrate(effect, attributes);
            }
        } catch (Throwable ignored) {
        }
    }

    static synchronized void stop() {
        if (currentRingtone != null) {
            try {
                currentRingtone.stop();
            } catch (Throwable ignored) {
            }
            currentRingtone = null;
        }
    }
}
