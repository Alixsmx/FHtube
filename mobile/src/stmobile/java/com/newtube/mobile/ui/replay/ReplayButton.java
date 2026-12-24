package com.newtube.mobile.ui.replay;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.res.ResourcesCompat;

import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.Calendar;

/**
 * FHTUBE(replay): "Replay 2026" on the top bar, between the brand and the actions: black glass with
 * red light running round its rim and a glint across, the play mark breathing into sound bars. It
 * takes the room there is: on one line, on two, or the mark alone.
 */
public final class ReplayButton extends View {
    private static final int RED = 0xFFFF2B40;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF box = new RectF();
    private final Path path = new Path();
    private final Matrix turn = new Matrix();
    private final float d = getResources().getDisplayMetrics().density;
    private final String year = String.valueOf(year());
    /** 2: one line, 1: two lines, 0: the mark. */
    private int room = 2;
    private SweepGradient sweep;
    private boolean still;

    public ReplayButton(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        rim.setStyle(Paint.Style.STROKE);
        try {
            text.setTypeface(ResourcesCompat.getFont(context, R.font.google_sans_bold));
        } catch (RuntimeException ignored) {
            text.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        }
        setContentDescription("Replay " + year);
        setClickable(true);
        setFocusable(true);
        still = android.provider.Settings.Global.getFloat(context.getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
    }

    /** The year told: through January still the one that has just ended. */
    static int year() {
        Calendar now = Calendar.getInstance();
        return now.get(Calendar.YEAR) - (now.get(Calendar.MONTH) == Calendar.JANUARY ? 1 : 0);
    }

    /** Up from 20 November to the end of January, signed in or not: the story itself asks for the sign-in. */
    public static boolean inSeason() {
        Calendar now = Calendar.getInstance();
        int month = now.get(Calendar.MONTH);
        return month == Calendar.DECEMBER || month == Calendar.JANUARY || month == Calendar.NOVEMBER && now.get(Calendar.DAY_OF_MONTH) >= 20;
    }

    private float line(String s, float size) {
        text.setTextSize(size * d);
        return text.measureText(s);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int have = MeasureSpec.getMode(widthSpec) == MeasureSpec.UNSPECIFIED ? Integer.MAX_VALUE : MeasureSpec.getSize(widthSpec);
        float one = line("Replay " + year, 15) + 52 * d, two = Math.max(line("Replay", 13), line(year, 13)) + 48 * d;
        room = one <= have ? 2 : two <= have ? 1 : 0;
        float wide = room == 2 ? one : room == 1 ? two : 44 * d;
        setMeasuredDimension(Math.min(have, Math.round(wide)), resolveSize(Math.round(44 * d), heightSpec));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        sweep = new SweepGradient(w / 2f, h / 2f, new int[] {RED, 0xFFFFB199, 0x33FF2B40, 0xFFFF7A4D, RED, 0x33FF2B40, RED}, null);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        float t = still ? 900f : android.os.SystemClock.uptimeMillis() % 1_000_000L;
        float w = getWidth(), h = getHeight(), r = h / 2f;
        box.set(0, 0, w, h);
        fill.setColor(0xFF000000);
        fill.setShader(new LinearGradient(0, 0, w, h, new int[] {0xFF2A070D, 0xFF0D0405, 0xFF3A0810}, null, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(box, r, r, fill);
        // The glass: light along the top, a glint now and then.
        fill.setShader(new LinearGradient(0, 0, 0, h * 0.55f, 0x4DFFFFFF, 0x05FFFFFF, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(box, r, r, fill);
        float x = ((t % 3_600f) / 3_600f * 3f - 1f) * w;
        fill.setShader(new LinearGradient(x, 0, x + w * 0.35f, h, new int[] {0x00FFFFFF, 0x59FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(box, r, r, fill);
        fill.setShader(null);
        // Red light running round the rim.
        turn.setRotate(t / 9f % 360f, w / 2f, h / 2f);
        sweep.setLocalMatrix(turn);
        rim.setColor(0xFF000000);
        rim.setShader(sweep);
        rim.setStrokeWidth(2f * d);
        box.inset(d, d);
        canvas.drawRoundRect(box, r - d, r - d, rim);

        float cx = room == 0 ? w / 2f : 22 * d, cy = h / 2f;
        mark(canvas, cx, cy, t);
        text.setColor(0xFFFFFFFF);
        float left = 36 * d;
        if (room == 2) {
            line("", 15);
            canvas.drawText("Replay ", left, cy + 5.2f * d, text);
            float at = left + text.measureText("Replay ");
            text.setColor(0xFFFF6B6B);
            canvas.drawText(year, at, cy + 5.2f * d, text);
        } else if (room == 1) {
            line("", 13);
            canvas.drawText("Replay", left, cy - 1.5f * d, text);
            text.setColor(0xFFFF6B6B);
            canvas.drawText(year, left, cy + 12f * d, text);
        }
        if (isPressed()) {
            fill.setColor(0x33FFFFFF);
            canvas.drawRoundRect(box, r, r, fill);
        }
        if (!still && isShown()) postInvalidateDelayed(24); // a button, not a film
    }

    /** The play mark, which every few seconds opens into bars of sound and closes again. */
    private void mark(Canvas canvas, float cx, float cy, float t) {
        float cycle = t % 5_200f;
        float open = still ? 0f : smooth((cycle - 2_400f) / 380f) - smooth((cycle - 4_600f) / 380f);
        fill.setColor(RED);
        if (open < 1f) {
            float s = 7.2f * d * (1f - open) * (1f + 0.07f * (float) Math.sin(t / 240f));
            path.reset();
            path.moveTo(cx - s * 0.7f, cy - s);
            path.lineTo(cx + s, cy);
            path.lineTo(cx - s * 0.7f, cy + s);
            path.close();
            rim.setShader(null);
            rim.setColor(RED);
            rim.setStrokeWidth(2.4f * d * (1f - open));
            rim.setStrokeJoin(Paint.Join.ROUND);
            canvas.drawPath(path, fill);
            if (s > d) canvas.drawPath(path, rim);
        }
        if (open > 0f) {
            for (int i = 0; i < 4; i++) {
                float tall = (4f + 6f * Math.abs((float) Math.sin(t / 150f + i * 1.3f))) * d * open, at = cx + (i - 1.5f) * 4.4f * d;
                box.set(at - 1.4f * d, cy - tall, at + 1.4f * d, cy + tall);
                canvas.drawRoundRect(box, 1.4f * d, 1.4f * d, fill);
            }
        }
    }

    private static float smooth(float x) {
        x = Math.max(0f, Math.min(1f, x));
        return x * x * (3 - 2 * x);
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }

    @Override
    protected void onVisibilityChanged(@NonNull View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility);
        if (visibility == VISIBLE) invalidate();
    }

    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) invalidate();
    }
}
