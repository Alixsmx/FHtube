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
 * lean, F down and H up, each pulling its half of the screen away from the page under it.
 */
final class FhSplit extends View {
    private static final long MS = 1650;
    private static final long LONGEST_FRAME = 50;
    /** Where in it the halves let go. */
    private static final float PARTS = .44f;
    private static final float LEAN = .44f;
    /** The letters in the logo's own numbers; its middle is at 365, 255, and it is 363 wide. */
    private static final float[] F = {295, 153.2f, 291.1f, 153.8f, 287.6f, 154.8f, 284.3f, 156.3f, 281.4f, 158.3f, 278.7f, 160.9f,
            274.1f, 167.3f, 183.5f, 373.3f, 241.9f, 349.4f, 271.1f, 283.4f, 321.2f, 281.1f, 347.6f, 240.8f, 289.1f, 240.8f, 309.6f, 197,
            417, 195.2f, 444.9f, 153.2f};
    private static final float[] H = {494.5f, 154.4f, 457.2f, 238.5f, 413.4f, 239.1f, 426.3f, 208.7f, 372, 234.9f, 320, 342.9f,
            365.6f, 340.6f, 394.2f, 279.2f, 440.9f, 278.7f, 414.6f, 338.3f, 460.1f, 335.3f, 546.5f, 136.9f};
    private static final PathInterpolator COME = new PathInterpolator(.16f, 1f, .3f, 1f);
    private static final PathInterpolator GO = new PathInterpolator(.72f, 0f, .12f, 1f);

    private final Paint black = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint white = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path[] halves = {new Path(), new Path()};
    private final Path[] edges = {new Path(), new Path()};
    private final Path[] letters = {new Path(), new Path()};
    private float unit;
    private float at;

    FhSplit(Context context) {
        super(context);
        black.setColor(Color.BLACK);
        white.setColor(Color.WHITE);
        edge.setColor(0xFFFF2B40);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(2 * getResources().getDisplayMetrics().density);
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
                at = Math.min(1, at + (last < 0 ? 0 : Math.min(now - last, LONGEST_FRAME)) / (float) MS);
                last = now;
                float scale = 1.08f - .08f * gone();
                page.setScaleX(scale);
                page.setScaleY(scale);
                if (at < 1) {
                    invalidate();
                    postOnAnimation(this);
                } else {
                    done.run();
                }
            }
        });
    }

    private float gone() {
        return GO.getInterpolation(Math.max(0, Math.min(1, (at - PARTS) / (1 - PARTS))));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        float reach = h * 1.3f;
        float lift = w * .05f;
        half(0, middle(w, h, -lift) + 1, -lift, middle(w, h, reach) + 1, reach, -reach, reach, -reach, lift);
        half(1, middle(w, h, h + lift), h + lift, middle(w, h, h - reach), h - reach, w + reach, h - reach, w + reach, h - lift);
        unit = Math.min(w * .56f, h * .5f) / 363;
        letter(letters[0], F, w, h);
        letter(letters[1], H, w, h);
    }

    private static float middle(float w, float h, float y) {
        return w / 2 + (h / 2 - y) * LEAN;
    }

    private void half(int i, float... p) {
        halves[i].rewind();
        halves[i].moveTo(p[0], p[1]);
        halves[i].lineTo(p[2], p[3]);
        halves[i].lineTo(p[4], p[5]);
        halves[i].lineTo(p[6], p[7]);
        halves[i].close();
        edges[i].rewind();
        edges[i].moveTo(p[2], p[3]);
        edges[i].lineTo(p[0], p[1]);
        edges[i].lineTo(p[6], p[7]);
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

    @Override
    protected void onDraw(Canvas canvas) {
        float gone = gone();
        // Far enough for either half to leave a tall screen and a wide one.
        float far = Math.max(getHeight(), getWidth() * .7f) * 1.12f * gone;
        float come = COME.getInterpolation(Math.min(1, at / .3f));
        float breath = Math.max(0, Math.min(1, (at - .3f) / (PARTS - .3f)));
        float off = 70 * unit * (1 - come) - 7 * unit * breath * breath * (3 - 2 * breath);
        edge.setAlpha(at > PARTS ? (int) (255 * (1 - gone)) : 0);
        white.setAlpha((int) (255 * come));
        for (int i = 0; i < 2; i++) {
            float way = i == 0 ? 1 : -1;
            canvas.save();
            canvas.translate(-far * way * LEAN, far * way);
            canvas.drawPath(halves[i], black);
            canvas.drawPath(edges[i], edge);
            canvas.restore();
        }
        for (int i = 0; i < 2; i++) {
            float by = (far + off) * (i == 0 ? 1 : -1);
            canvas.save();
            canvas.translate(-by * LEAN, by);
            canvas.drawPath(letters[i], white);
            canvas.restore();
        }
    }
}
