package com.newtube.mobile.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import android.view.animation.AnimationUtils;
import android.view.animation.PathInterpolator;

/**
 * FHTube's opening, the same as on the TV and the computer: F and H meet, then part along their own
 * lean, F down and H up, each taking its half of a waving curtain off the page under it.
 */
final class FhSplit extends View {
    /** The letters' way in and their rest, in seconds, before they part. */
    private static final float MEET = .73f;
    private static final long LONGEST_FRAME = 50;
    /** How far the cloth's sides trail behind the letter that takes it. */
    private static final float TRAILS = .24f;
    private static final int FOLDS = 48;
    private static final float LEAN = .44f;
    /** The letters in the logo's own numbers; its middle is at 365, 255, and it is 363 wide. */
    private static final float[] F = {295, 153.2f, 291.1f, 153.8f, 287.6f, 154.8f, 284.3f, 156.3f, 281.4f, 158.3f, 278.7f, 160.9f,
            274.1f, 167.3f, 183.5f, 373.3f, 241.9f, 349.4f, 271.1f, 283.4f, 321.2f, 281.1f, 347.6f, 240.8f, 289.1f, 240.8f, 309.6f, 197,
            417, 195.2f, 444.9f, 153.2f};
    private static final float[] H = {494.5f, 154.4f, 457.2f, 238.5f, 413.4f, 239.1f, 426.3f, 208.7f, 372, 234.9f, 320, 342.9f,
            365.6f, 340.6f, 394.2f, 279.2f, 440.9f, 278.7f, 414.6f, 338.3f, 460.1f, 335.3f, 546.5f, 136.9f};
    private static final PathInterpolator COME = new PathInterpolator(.16f, 1f, .3f, 1f);

    private final Paint black = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint white = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path hem = new Path();
    private final Path cloth = new Path();
    /** How long they take to part, in seconds. */
    private final float seconds;
    private final Path[] letters = {new Path(), new Path()};
    private float unit;
    /** The lean of their way and the trailing, less of both on a tall screen: they stay in it, and the wave soft. */
    private float lean = LEAN;
    private float trails = TRAILS;
    /** Seconds in. */
    private float at;

    FhSplit(Context context, float seconds) {
        super(context);
        this.seconds = seconds;
        black.setColor(Color.BLACK);
        white.setColor(Color.WHITE);
        edge.setColor(Color.WHITE);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth( getResources().getDisplayMetrics().density);
        setClickable(true); // nothing under it takes a tap before it is gone
    }

    /** Plays it once; {@code page} lands in its place as the halves go. */
    void play(View page, Runnable done) {
        postOnAnimation(new Runnable() {
            private long last = -1;

            @Override
            public void run() {
                long now = AnimationUtils.currentAnimationTimeMillis();
                // Home is built under it meanwhile, in long frames on a slow phone: each counts for a few at
                // most, so all of it is seen.
                at += (last < 0 ? 0 : Math.min(now - last, LONGEST_FRAME)) / 1000f;
                last = now;
                float scale = 1.08f - .08f * gone();
                page.setScaleX(scale);
                page.setScaleY(scale);
                if (at < MEET + seconds) {
                    invalidate();
                    postOnAnimation(this);
                } else {
                    done.run();
                }
            }
        });
    }

    /** How much of their way the halves have had, 0 to 1. */
    private float parted() {
        return Math.max(0, Math.min(1, (at - MEET) / seconds));
    }

    private float gone() {
        return ease(parted() / (1 - trails));
    }

    /** 0 to 1, gently at both ends. */
    private static float ease(float t) {
        t = Math.max(0, Math.min(1, t));
        double a = Math.pow(t, 2.4);
        return (float) (a / (a + Math.pow(1 - t, 2.4)));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        unit = Math.min(w * .56f, h * .5f) / 363;
        lean = Math.min(LEAN, w * .22f / (h / 2f + 210 * unit));
        trails = TRAILS * Math.min(1, (float) w / h);
        letter(letters[0], F, w, h);
        letter(letters[1], H, w, h);
    }

    private void letter(Path path, float[] p, int w, int h) {
        path.rewind();
        for (int i = 0; i < p.length; i += 2) {
            float x = w / 2f + (p[i] - 365) * unit;
            float y = h / 2f + (p[i + 1] - 255) * unit;
            if (i == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
        path.close();
    }

    /**
     * The curtain's edge at {@code p} of its way, for the half that goes down ({@code way} 1) or up (-1): a wave
     * between the letters, which take the cloth along; its sides trail a little.
     */
    private void hem(Path path, float p, int way) {
        float w = getWidth();
        float h = getHeight();
        float high = 150 * unit;
        float far = h / 2 + high + 60 * unit;
        float aside = lean * far * ease(p / (1 - trails));
        float ripple = Math.min(w, h) * .035f * (float) Math.sin(Math.PI * p);
        path.rewind();
        for (int i = 0; i <= FOLDS; i++) {
            float x = w * i / FOLDS;
            float a = x - w / 2;
            float m = a + way * aside;
            float off = Math.min(1, Math.abs(m + way * 50 * unit) / (w * .75f));
            float y = h / 2 + high * (float) Math.tanh(m / (55 * unit)) + Math.min(w, h) * .018f * (float) Math.sin(m / w * 7.2f)
                    + ripple * (float) Math.sin(a / w * 8.2f - p * 7)
                    + way * (far * ease((p - trails * off * off * (3 - 2 * off)) / (1 - trails)) - 2); // 2: no gap before they part
            if (i == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float p = parted();
        float gone = gone();
        float far = getHeight() / 2f + 210 * unit;
        float come = COME.getInterpolation(Math.min(1, at / .5f));
        float off = 70 * unit * (1 - come) - 7 * unit * ease((at - .5f) / (MEET - .5f)) * (1 - gone);
        white.setAlpha((int) (255 * come));
        edge.setAlpha((int) (76 * Math.sin(Math.PI * p)));
        for (int way = -1; way <= 1; way += 2) {
            hem(hem, p, way);
            cloth.set(hem);
            float out = way > 0 ? getHeight() + 9 : -9;
            cloth.lineTo(getWidth(), out);
            cloth.lineTo(0, out);
            cloth.close();
            canvas.drawPath(cloth, black);
            canvas.drawPath(hem, edge);
        }
        for (int i = 0; i < 2; i++) {
            float by = (far * gone + off) * (i == 0 ? 1 : -1);
            canvas.save();
            canvas.translate(-by * lean, by);
            canvas.drawPath(letters[i], white);
            canvas.restore();
        }
    }
}
