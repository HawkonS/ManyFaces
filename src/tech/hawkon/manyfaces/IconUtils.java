package tech.hawkon.manyfaces;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Icon;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * 处理用户选择的 LOGO：
 * - 保存为 256x256 的 PNG（等比居中，透明底）；
 * - 给自定义通知的 RemoteViews 生成彩色 LOGO；
 * - 给状态栏生成白色轮廓小图标。
 */
public final class IconUtils {
    public static final int LOGO_SIZE = 256;

    private IconUtils() {
    }

    public static Bitmap decodeFile(String path, int maxPx) {
        if (path == null || path.isEmpty()) return null;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, o);
            if (o.outWidth <= 0 || o.outHeight <= 0) return null;
            int sample = 1;
            while (o.outWidth / (sample * 2) >= maxPx && o.outHeight / (sample * 2) >= maxPx) {
                sample *= 2;
            }
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = sample;
            o2.inPreferredConfig = Bitmap.Config.ARGB_8888;
            return BitmapFactory.decodeFile(path, o2);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 把用户挑的图片导入为规则的方形 LOGO，返回本地文件绝对路径。 */
    public static String importLogo(Context ctx, Uri uri, String ruleId) throws IOException {
        InputStream in = ctx.getContentResolver().openInputStream(uri);
        if (in == null) throw new IOException("无法读取图片");
        byte[] data;
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            data = bos.toByteArray();
        } finally {
            try { in.close(); } catch (Exception ignored) { }
        }

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw new IOException("这不是一张有效图片");

        int sample = 1;
        while (bounds.outWidth / (sample * 2) >= LOGO_SIZE * 2
                && bounds.outHeight / (sample * 2) >= LOGO_SIZE * 2) {
            sample *= 2;
        }
        BitmapFactory.Options opt = new BitmapFactory.Options();
        opt.inSampleSize = sample;
        opt.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap src = BitmapFactory.decodeByteArray(data, 0, data.length, opt);
        if (src == null) throw new IOException("解码图片失败");

        Bitmap out = Bitmap.createBitmap(LOGO_SIZE, LOGO_SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        float pad = LOGO_SIZE * 0.06f;
        float scale = Math.min((LOGO_SIZE - pad * 2) / (float) src.getWidth(),
                (LOGO_SIZE - pad * 2) / (float) src.getHeight());
        float w = src.getWidth() * scale;
        float h = src.getHeight() * scale;
        RectF dst = new RectF((LOGO_SIZE - w) / 2f, (LOGO_SIZE - h) / 2f,
                (LOGO_SIZE + w) / 2f, (LOGO_SIZE + h) / 2f);
        canvas.drawBitmap(src, null, dst, paint);

        File dir = new File(ctx.getFilesDir(), "logos");
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("无法创建 LOGO 目录");
        File file = new File(dir, ruleId + ".png");
        File tmp = new File(dir, ruleId + ".tmp");
        OutputStream os = new FileOutputStream(tmp);
        boolean ok;
        try {
            ok = out.compress(Bitmap.CompressFormat.PNG, 100, os);
            os.flush();
        } finally {
            try { os.close(); } catch (Exception ignored) { }
        }
        if (!ok) {
            tmp.delete();
            throw new IOException("保存图片失败");
        }
        if (file.exists()) file.delete();
        if (!tmp.renameTo(file)) {
            tmp.delete();
            throw new IOException("保存 LOGO 文件失败");
        }
        src.recycle();
        out.recycle();
        return file.getAbsolutePath();
    }

    /** 给 UI 预览或通知布局加载 LOGO；没有自定义图时返回 null。 */
    public static Bitmap loadLogo(Context ctx, Rule rule, int desiredPx) {
        if (rule == null || rule.logoPath == null || rule.logoPath.isEmpty()) return null;
        Bitmap b = decodeFile(rule.logoPath, Math.max(desiredPx, 64));
        if (b == null) return null;
        if (b.getWidth() > desiredPx || b.getHeight() > desiredPx) {
            // 这些图会跨进程传给 SystemUI，保持小尺寸，避免 TransactionTooLargeException。
            Bitmap scaled = Bitmap.createScaledBitmap(b, desiredPx, desiredPx, true);
            b.recycle();
            b = scaled;
        }
        return b;
    }

    /**
     * 生成状态栏用的白色轮廓。
     * - 透明背景的图：按 alpha 取轮廓；
     * - 不透明底图：按亮度取暗部作为轮廓。
     * 如果最终几乎全白/全透明，返回 null，让调用方退回默认铃铛图标。
     */
    public static Bitmap makeSilhouette(Bitmap src, int size) {
        if (src == null) return null;
        Bitmap scaled = Bitmap.createScaledBitmap(src, size, size, true);
        int w = scaled.getWidth();
        int h = scaled.getHeight();
        int[] px = new int[w * h];
        scaled.getPixels(px, 0, w, 0, 0, w, h);
        boolean hasTransparency = false;
        int opaque = 0;
        long lumSum = 0;
        for (int p : px) {
            int a = Color.alpha(p);
            if (a < 250) hasTransparency = true;
            if (a > 128) {
                opaque++;
                lumSum += (Color.red(p) * 299 + Color.green(p) * 587
                        + Color.blue(p) * 114) / 1000;
            }
        }
        if (opaque == 0) return null;
        // 透明背景的图如果整体很白，纯按亮度会全部消失，此时按 alpha 轮廓画。
        // 其余情况按亮度取“暗部”为白色，可保留 LOGO 内部对比（例如彩色底 + 白色星形）。
        boolean useLuminance = !hasTransparency || (lumSum / opaque) < 225;

        int filled = 0;
        for (int i = 0; i < px.length; i++) {
            int p = px[i];
            int a = Color.alpha(p);
            int r = Color.red(p), g = Color.green(p), b = Color.blue(p);
            int lum = (r * 299 + g * 587 + b * 114) / 1000;
            int outA;
            if (!useLuminance) {
                outA = a;
            } else {
                outA = Math.max(0, Math.min(255, (255 - lum - 24) * 2));
                outA = outA * a / 255;
            }
            if (outA > 128) filled++;
            px[i] = Color.argb(outA, 255, 255, 255);
        }
        if (filled < px.length * 0.012f || filled > px.length * 0.96f) {
            scaled.recycle();
            return null;
        }
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(px, 0, w, 0, 0, w, h);
        scaled.recycle();
        return out;
    }

    public static Icon smallIcon(Context ctx, Rule rule) {
        if (rule != null && rule.logoPath != null && !rule.logoPath.isEmpty()) {
            Bitmap logo = loadLogo(ctx, rule, 96);
            if (logo != null) {
                Bitmap sil = makeSilhouette(logo, 96);
                logo.recycle();
                if (sil != null) return Icon.createWithBitmap(sil);
            }
        }
        return Icon.createWithResource(ctx, R.drawable.ic_bell_white);
    }
}
