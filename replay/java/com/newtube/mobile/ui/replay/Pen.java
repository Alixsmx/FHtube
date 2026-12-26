package com.newtube.mobile.ui.replay;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.List;

/**
 * What the story's pages are drawn with: black, red light and liquid glass. Everything is in units
 * of a 393-wide page, whatever the phone, and made of plain gradients, so it looks the same from
 * Android 7 on.
 */
final class Pen {
    static final float W = 393f;
    static final int INK = 0xFFFFF6F4;
    static final int SOFT = 0xFFD9B9B6;
    static final int RED = 0xFFFF2B40;
    static final int HOT = 0xFFFF7A4D;
    static final int DEEP = 0xFF8E0B1E;
    static final int BLACK = 0xFF090304;

    interface Pictures {
        /** The picture at {@code url}, or null while it isn't here. */
        Bitmap get(String url);
    }

    final Typeface bold;
    final Typeface medium;
    final Pictures pictures;
    Canvas c;
    /** The page's height in units, and the parts of it under the system bars. */
    float h = 852f;
    float top = 24f;
    float bottom = 24f;
    boolean still;

    final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);
    private final Paint picture = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix matrix = new Matrix();
    private final RectF box = new RectF();
    private final Path path = new Path();

    Pen(Typeface bold, Typeface medium, Pictures pictures) {
        this.bold = bold;
        this.medium = medium;
        this.pictures = pictures;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
    }

    // ── Time ────────────────────────────────────────────────────────────────────

    static float window(float t, float start, float duration) {
        return Math.max(0f, Math.min(1f, (t - start) / duration));
    }

    static float out(float x) {
        float y = 1f - x;
        return 1f - y * y * y;
    }

    static float inOut(float x) {
        return x < 0.5f ? 4f * x * x * x : 1f - (float) Math.pow(-2f * x + 2f, 3) / 2f;
    }

    /** Past the end and back. */
    static float back(float x) {
        float y = x - 1f;
        return 1f + 2.70158f * y * y * y + 1.70158f * y * y;
    }

    static float sin(float x) {
        return (float) Math.sin(x);
    }

    static float cos(float x) {
        return (float) Math.cos(x);
    }

    static int alpha(int color, float alpha) {
        return (Math.round((color >>> 24) * Math.max(0f, Math.min(1f, alpha))) << 24) | (color & 0xFFFFFF);
    }

    static int mix(int a, int b, float p) {
        int out = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int x = (a >>> shift) & 0xFF, y = (b >>> shift) & 0xFF;
            out |= Math.round(x + (y - x) * p) << shift;
        }
        return out;
    }

    // ── Paper ───────────────────────────────────────────────────────────────────

    /** Black with red light moving through it; {@code seed} sets each page's lights apart. */
    void paper(float t, int seed, float lean) {
        fill.setShader(null);
        fill.setColor(BLACK);
        c.drawRect(0, 0, W, h, fill);
        float a = t / 2600f + seed * 1.7f, b = t / 3300f + seed * 2.9f;
        light(W * (0.15f + 0.22f * sin(a)), h * (0.14f + 0.08f * cos(b) + lean * 0.18f), W * 0.95f, seed % 3 == 1 ? 0xFFC21F0F : 0xFFD0102B, 0.62f);
        light(W * (0.95f + 0.16f * cos(b)), h * (0.5f + 0.12f * sin(a) + lean * 0.1f), W * 0.8f, seed % 2 == 0 ? 0xFF7A0820 : 0xFF5C0A3A, 0.75f);
        light(W * (0.35f + 0.3f * sin(b)), h * (1.02f + 0.05f * cos(a)), W * 0.85f, seed % 3 == 2 ? 0xFFB3370B : 0xFF9A0C1E, 0.5f);
        fill.setColor(0xFF000000);
        fill.setShader(new LinearGradient(0, 0, 0, h, new int[] {0x66000000, 0x26000000, 0x8C000000}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, h, fill);
        fill.setShader(null);
    }

    void light(float x, float y, float r, int color, float strength) {
        fill.setColor(0xFF000000);
        fill.setShader(new RadialGradient(x, y, r, new int[] {alpha(color, strength), alpha(color, strength * 0.4f), alpha(color, 0f)},
                new float[] {0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, fill);
        fill.setShader(null);
    }

    // ── Glass ───────────────────────────────────────────────────────────────────

    /** A pane of liquid glass: thicker where the light falls, a bright rim, and a glint going over it. */
    void glass(float l, float t, float r, float b, float radius, int tint, float strength, float time) {
        box.set(l, t, r, b);
        fill.setColor(0xFF000000);
        fill.setShader(new LinearGradient(l, t, r, b, new int[] {alpha(tint, 0.30f * strength), alpha(tint, 0.08f * strength), alpha(tint, 0.18f * strength)},
                new float[] {0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(box, radius, radius, fill);
        // The lens: light gathers along the upper edge.
        fill.setColor(0xFF000000);
        fill.setShader(new LinearGradient(0, t, 0, t + Math.min(b - t, radius * 1.1f + 6f), 0x33FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRoundRect(box, radius, radius, fill);
        if (!still && time >= 0f) {
            float w = r - l, x = l + ((time % 4800f) / 4800f * 2.8f - 0.9f) * w;
            fill.setColor(0xFF000000);
        fill.setShader(new LinearGradient(x, t, x + w * 0.4f, t + (b - t) * 0.4f, new int[] {0x00FFFFFF, 0x2EFFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(box, radius, radius, fill);
        }
        fill.setShader(null);
        line.setStrokeWidth(1.3f);
        line.setColor(0xFF000000);
        line.setShader(new LinearGradient(l, t, r, b, new int[] {0xD9FFFFFF, 0x2BFFFFFF, 0x1AFFFFFF, 0x8CFFB0A8}, new float[] {0f, 0.35f, 0.7f, 1f}, Shader.TileMode.CLAMP));
        box.inset(0.65f, 0.65f);
        c.drawRoundRect(box, radius, radius, line);
        line.setShader(null);
    }

    void glass(float l, float t, float r, float b, float radius, float time) {
        glass(l, t, r, b, radius, 0xFFFFFFFF, 1f, time);
    }

    /** The pane's sides, lit like the rim of the glass, where the story stands in the middle of a wide screen. */
    void edges() {
        fill.setColor(0xFF000000);
        fill.setShader(new LinearGradient(0, 0, 0, h, new int[] {0x00FFFFFF, 0x59FFFFFF, 0x1FFFFFFF, 0x59FF8A80, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 1.4f, h, fill);
        c.drawRect(W - 1.4f, 0, W, h, fill);
        fill.setShader(null);
    }

    /** The remote's focus: a white ring a little outside. */
    void focus(float l, float t, float r, float b, float radius) {
        box.set(l - 4, t - 4, r + 4, b + 4);
        line.setShader(null);
        line.setColor(0xFFFFFFFF);
        line.setStrokeWidth(3.5f);
        c.drawRoundRect(box, radius + 4, radius + 4, line);
    }

    void red(float l, float t, float r, float b, float radius) {
        box.set(l, t, r, b);
        fill.setColor(0xFF000000);
        fill.setShader(new LinearGradient(l, t, l, b, HOT, RED, Shader.TileMode.CLAMP));
        c.drawRoundRect(box, radius, radius, fill);
        fill.setShader(null);
    }

    void circle(float x, float y, float r, int color) {
        fill.setShader(null);
        fill.setColor(color);
        c.drawCircle(x, y, r, fill);
    }

    void ring(float x, float y, float r, float width, int color) {
        line.setColor(color);
        line.setStrokeWidth(width);
        c.drawCircle(x, y, r, line);
    }

    void arc(float x, float y, float r, float width, float from, float sweep, int color) {
        line.setColor(color);
        line.setStrokeWidth(width);
        box.set(x - r, y - r, x + r, y + r);
        c.drawArc(box, from, sweep, false, line);
    }

    void stroke(float x1, float y1, float x2, float y2, float width, int color) {
        line.setColor(color);
        line.setStrokeWidth(width);
        c.drawLine(x1, y1, x2, y2, line);
    }

    void rect(float l, float t, float r, float b, float radius, int color) {
        fill.setShader(null);
        fill.setColor(color);
        box.set(l, t, r, b);
        c.drawRoundRect(box, radius, radius, fill);
    }

    /** The play mark, its middle at the point. */
    void play(float x, float y, float r, int color) {
        path.reset();
        path.moveTo(x - r * 0.62f, y - r);
        path.lineTo(x + r * 1.05f, y);
        path.lineTo(x - r * 0.62f, y + r);
        path.close();
        fill.setShader(null);
        fill.setColor(color);
        c.drawPath(path, fill);
        line.setColor(color);
        line.setStrokeWidth(r * 0.42f);
        c.drawPath(path, line);
    }

    /** A picture filling the box, or red glass with the first letter while there is none. */
    void cover(String url, String name, float l, float t, float r, float b, float radius) {
        Bitmap bitmap = url == null || url.isEmpty() ? null : pictures.get(url);
        box.set(l, t, r, b);
        if (bitmap == null || bitmap.isRecycled()) {
            red(l, t, r, b, radius);
            if (name != null && !name.isEmpty()) {
                float size = Math.min(r - l, b - t) * 0.5f;
                text(name.substring(0, 1).toUpperCase(), (l + r) / 2f, (t + b) / 2f + size * 0.35f, size, 0xE6FFFFFF, true, 0);
            }
            return;
        }
        BitmapPaint(bitmap, box);
        c.drawRoundRect(box, radius, radius, picture);
        line.setStrokeWidth(1f);
        line.setColor(0x40FFFFFF);
        c.drawRoundRect(box, radius, radius, line);
    }

    private void BitmapPaint(Bitmap bitmap, RectF into) {
        android.graphics.BitmapShader shader = new android.graphics.BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        float scale = Math.max(into.width() / bitmap.getWidth(), into.height() / bitmap.getHeight());
        matrix.setScale(scale, scale);
        matrix.postTranslate(into.centerX() - bitmap.getWidth() * scale / 2f, into.centerY() - bitmap.getHeight() * scale / 2f);
        shader.setLocalMatrix(matrix);
        picture.setShader(shader);
    }

    // ── Type ────────────────────────────────────────────────────────────────────

    /** {@code align} -1 from the point, 0 around it, 1 up to it. */
    void text(String s, float x, float base, float size, int color, boolean heavy, int align) {
        text.setTypeface(heavy ? bold : medium);
        text.setTextSize(size);
        text.setLetterSpacing(size > 40f ? -0.04f : size > 24f ? -0.02f : 0f);
        text.setTextAlign(align < 0 ? Paint.Align.LEFT : align == 0 ? Paint.Align.CENTER : Paint.Align.RIGHT);
        text.setShader(null);
        text.setColor(color);
        c.drawText(s, x, base, text);
    }

    /** Large figures: white hot at the top, red at the foot, with a glow under them. */
    void figure(String s, float x, float base, float size, float alpha, int align) {
        text.setTypeface(bold);
        text.setTextSize(size);
        text.setLetterSpacing(-0.05f);
        text.setTextAlign(align < 0 ? Paint.Align.LEFT : align == 0 ? Paint.Align.CENTER : Paint.Align.RIGHT);
        text.setColor(alpha(0xFFFFFFFF, alpha));
        text.setShader(new LinearGradient(0, base - size * 0.74f, 0, base + size * 0.04f, new int[] {0xFFFFFFFF, 0xFFFFD9CF, 0xFFFF3B45}, new float[] {0f, 0.42f, 1f}, Shader.TileMode.CLAMP));
        c.drawText(s, x, base, text);
        text.setShader(null);
    }

    float measure(String s, float size, boolean heavy) {
        text.setTypeface(heavy ? bold : medium);
        text.setTextSize(size);
        text.setLetterSpacing(size > 40f ? -0.05f : size > 24f ? -0.02f : 0f);
        return text.measureText(s);
    }

    /** The largest size up to {@code size} at which {@code s} fits. */
    float fit(String s, float width, float size, boolean heavy) {
        float wide = measure(s, size, heavy);
        return wide <= width ? size : size * width / wide * 0.985f;
    }

    /** {@code s} cut to {@code width} with an ellipsis. */
    String cut(String s, float width, float size, boolean heavy) {
        if (measure(s, size, heavy) <= width) return s;
        int low = 0, high = s.length();
        while (low < high) {
            int mid = (low + high + 1) / 2;
            if (measure(s.substring(0, mid).trim() + "…", size, heavy) <= width) low = mid;
            else high = mid - 1;
        }
        return s.substring(0, low).trim() + "…";
    }

    List<String> wrap(String s, float width, float size, boolean heavy, int max) {
        List<String> lines = new ArrayList<>();
        String current = "";
        for (String word : s.trim().split("\\s+")) {
            String joined = current.isEmpty() ? word : current + " " + word;
            if (current.isEmpty() || measure(joined, size, heavy) <= width) current = joined;
            else {
                lines.add(current);
                current = word;
            }
        }
        if (!current.isEmpty()) lines.add(current);
        if (lines.size() > max) {
            StringBuilder rest = new StringBuilder();
            for (int i = max - 1; i < lines.size(); i++) rest.append(i > max - 1 ? " " : "").append(lines.get(i));
            lines = new ArrayList<>(lines.subList(0, max - 1));
            lines.add(cut(rest.toString(), width, size, heavy));
        }
        for (int i = 0; i < lines.size(); i++) lines.set(i, cut(lines.get(i), width, size, heavy));
        return lines;
    }

    /** A paragraph rising in line by line. Returns where it ends. */
    float lines(String s, float x, float y, float width, float size, int color, boolean heavy, int align, int max, float t, float start) {
        List<String> lines = wrap(s, width, size, heavy, max);
        for (int i = 0; i < lines.size(); i++) {
            float p = window(t, start + i * 90f, 520f);
            if (p > 0f) text(lines.get(i), x, y + size + (1f - out(p)) * 22f, size, alpha(color, out(p)), heavy, align);
            y += size * 1.24f;
        }
        return y;
    }

    /** A burst of sparks and play marks from a point, over a second and a half after {@code at}. */
    void burst(float x, float y, float reach, float t, float at, int seed) {
        float s = (t - at) / 1000f;
        if (still || s < 0f || s > 1.5f) return;
        java.util.Random random = new java.util.Random(seed);
        float fade = 1f - (s / 1.5f) * (s / 1.5f), drag = 1f - (float) Math.exp(-s * 3.4f);
        for (int i = 0; i < 46; i++) {
            float turn = random.nextFloat() * 6.283f, speed = (0.35f + random.nextFloat()) * reach, size = 2f + random.nextFloat() * 5f;
            float px = x + cos(turn) * speed * drag, py = y + sin(turn) * speed * drag + reach * 0.5f * s * s;
            int color = alpha(i % 4 == 0 ? 0xFFFFFFFF : i % 4 == 1 ? HOT : RED, fade);
            if (i % 3 == 0) {
                c.save();
                c.rotate(s * 360f + i * 40f, px, py);
                play(px, py, size, color);
                c.restore();
            } else circle(px, py, size * 0.7f, color);
        }
    }
}
