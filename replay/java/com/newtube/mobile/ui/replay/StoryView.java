package com.newtube.mobile.ui.replay;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;

import java.util.List;

/**
 * The story, scrolled down a page at a time. Each page slides over the last as a sheet of glass
 * while that one sinks away behind it.
 *
 * <p>A page with a task holds the scroll: it gives a little and springs back until the task is done,
 * and a moment longer, so the answer is seen. Nobody is kept: after a while there is a way past.</p>
 */
@SuppressLint("ViewConstructor")
final class StoryView extends View implements Slide.Host {
    interface Listener {
        void onShare(int page);

        void onClose();

        void onPage(int page);

        /** A vibration, where there is one: 0 a tick, 1 a click, 2 a thud. */
        void onFeel(View view, int strength);
    }

    /** How long any page stays before it can be scrolled past, and how long one just solved does. */
    private static final float SETTLE_MS = 700f;
    private static final float ANSWER_MS = 1_500f;
    private static final float SKIP_AFTER_MS = 8_000f;

    final Pen pen;
    private final List<Slide> slides;
    private final Listener listener;
    private float unit = 1f;
    private float pos;
    /** Where it is springing to; the finger has it while negative. */
    private float target;
    private float speed;
    private long lastFrame;
    private float downY;
    private float downPos;
    private float downX;
    private long downAt;
    private boolean dragging;
    private boolean slideHas;
    private float nudgeAt = -10_000f;
    private float clock;
    private boolean paused;
    private VelocityTracker velocity;
    private final int slop;
    private final Path sheet = new Path();

    StoryView(Context context, List<Slide> slides, Typeface bold, Typeface medium, Pen.Pictures pictures, Listener listener) {
        super(context);
        this.slides = slides;
        this.listener = listener;
        pen = new Pen(bold, medium, pictures);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        for (int i = 0; i < slides.size(); i++) {
            slides.get(i).host = this;
            slides.get(i).seed = i;
        }
        setContentDescription("Replay. Przewijaj w dół.");
    }

    void insets(int top, int bottom) {
        pen.top = top / unit;
        pen.bottom = bottom / unit;
        insetTop = top;
        insetBottom = bottom;
        invalidate();
    }

    /** The channels whose covers drift beside the story where the screen is wide (a TV, a tablet on its side). */
    void sides(List<Replay.Channel> channels) {
        sides = channels;
    }

    private List<Replay.Channel> sides = java.util.Collections.emptyList();

    private int insetTop;
    private int insetBottom;

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        // As wide as the page, unless that would leave it too short: then a narrower page in the middle.
        unit = Math.min(w / Pen.W, h / 700f);
        pen.h = h / unit;
        insets(insetTop, insetBottom);
    }

    void pause(boolean on) {
        paused = on;
        lastFrame = 0;
        invalidate();
    }

    int page() {
        return Math.max(0, Math.min(slides.size() - 1, Math.round(pos)));
    }

    Slide slide() {
        return slides.get(page());
    }

    /** Whether the page lets the story go on. */
    private boolean free(Slide slide) {
        return slide.task() ? slide.done() && slide.since() > ANSWER_MS : slide.t > SETTLE_MS;
    }

    private boolean canSkip(Slide slide) {
        return slide.task() && !slide.done() && slide.t > SKIP_AFTER_MS;
    }

    // ── Drawing ─────────────────────────────────────────────────────────────────

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        float dt = lastFrame == 0 ? 0f : Math.min(48f, now - lastFrame);
        lastFrame = now;
        if (!paused) step(dt);
        canvas.drawColor(0xFF000000);
        pen.c = canvas;
        boolean wide = getWidth() > Pen.W * unit * 1.3f;
        if (wide) { // a TV or a tablet on its side: the page's light over the whole screen, the story a pane in the middle
            canvas.save();
            canvas.scale(getWidth() / Pen.W, getHeight() / pen.h);
            pen.paper(clock * 0.7f, page(), 0f);
            pen.rect(0, 0, Pen.W, pen.h, 0, 0x73000000);
            canvas.restore();
            drift(canvas);
        }
        canvas.save();
        canvas.translate((getWidth() - Pen.W * unit) / 2f, 0);
        canvas.scale(unit, unit);
        canvas.clipRect(0, 0, Pen.W, pen.h);
        int first = (int) Math.floor(pos);
        float gone = pos - first;
        if (first >= 0) {
            canvas.save();
            if (gone > 0f) {
                // Sinking behind the sheet coming over it.
                float scale = 1f - 0.14f * gone;
                canvas.scale(scale, scale, Pen.W / 2f, pen.h * 0.6f);
            }
            page(canvas, first, gone);
            canvas.restore();
            if (gone > 0f) pen.rect(0, 0, Pen.W, pen.h, 0, Pen.alpha(0xFF000000, gone * 0.72f));
        }
        if (first < 0 || gone > 0f) {
            float y = first < 0 ? -pos * pen.h : (1f - gone) * pen.h;
            float round = 44f * Math.min(1f, y / 60f);
            canvas.save();
            canvas.translate(0, y);
            sheet.reset();
            sheet.addRoundRect(new RectF(0, 0, Pen.W, pen.h + 60f), round, round, Path.Direction.CW);
            canvas.clipPath(sheet);
            page(canvas, first < 0 ? 0 : first + 1, first < 0 ? 0f : gone - 1f);
            canvas.restore();
            // The edge of the glass, lit.
            canvas.save();
            canvas.translate(0, y);
            pen.line.setColor(0xFF000000);
            pen.line.setShader(new android.graphics.LinearGradient(0, 0, Pen.W, 0, new int[] {0x66FF2B40, 0xFFFFFFFF, 0x66FF7A4D}, null, android.graphics.Shader.TileMode.CLAMP));
            pen.line.setStrokeWidth(2.4f);
            canvas.drawRoundRect(new RectF(1, 1, Pen.W - 1, pen.h + 60f), round, round, pen.line);
            pen.line.setShader(null);
            canvas.restore();
        }
        chrome();
        if (wide) pen.edges();
        canvas.restore();
        if (!paused && isAttachedToWindow()) postInvalidateOnAnimation();
    }

    /** Covers going up at both sides, the near ones larger and quicker; they follow the pages a little as those turn. */
    private void drift(Canvas canvas) {
        int n = Math.min(12, sides.size());
        float wide = getWidth() / unit, side = (wide - Pen.W) / 2f;
        if (n == 0 || side < 90f) return;
        canvas.save();
        canvas.scale(unit, unit);
        for (int i = 0; i < n; i++) {
            Replay.Channel channel = sides.get(i);
            float deep = 0.55f + 0.45f * ((i * 37 % 100) / 100f);
            float size = Math.min(side * 0.62f, 150f) * deep, gap = pen.h + size * 2f;
            float gone = (clock / 1000f * 16f * deep + i * gap / (n / 2f + 0.5f) + pos * 70f * deep) % gap;
            float y = pen.h + size - gone;
            float mid = i % 2 == 0 ? side / 2f : wide - side / 2f;
            float x = mid + (side - size) * 0.32f * Pen.sin(i * 2.4f) + 7f * Pen.sin(clock / 2_300f + i);
            canvas.save();
            canvas.rotate(6f * Pen.sin(clock / 3_100f + i * 1.9f), x, y);
            pen.cover(channel.photo.isEmpty() ? channel.cover : channel.photo, channel.name, x - size / 2f, y - size / 2f, x + size / 2f, y + size / 2f, size * 0.2f);
            // Behind the story, not beside it.
            pen.rect(x - size / 2f - 1f, y - size / 2f - 1f, x + size / 2f + 1f, y + size / 2f + 1f, size * 0.2f, Pen.alpha(0xFF0A0203, 0.72f - 0.4f * deep));
            canvas.restore();
        }
        canvas.restore();
    }

    private void page(Canvas canvas, int index, float lean) {
        if (index < 0 || index >= slides.size()) return;
        Slide slide = slides.get(index);
        pen.paper(clock, index, lean);
        canvas.save();
        // What is on the coming page arrives a little after its paper.
        if (lean < 0f) canvas.translate(0, 70f * lean * lean);
        slide.draw(pen);
        canvas.restore();
    }

    private void chrome() {
        float y = pen.top + 32f;
        pen.glass(16, y - 17, 128, y + 17, 17, -1f);
        pen.play(33, y, 5.5f, Pen.RED);
        pen.text("Replay", 45, y + 5f, 14f, Pen.INK, true, -1);
        if (!Slide.remote) closeButton(y);
        Slide slide = slide();
        chromeFoot(slide);
    }

    private void closeButton(float y) {
        pen.glass(Pen.W - 52, y - 18, Pen.W - 16, y + 18, 18, -1f);
        pen.stroke(Pen.W - 40, y - 6, Pen.W - 28, y + 6, 2.2f, Pen.INK);
        pen.stroke(Pen.W - 28, y - 6, Pen.W - 40, y + 6, 2.2f, Pen.INK);
    }

    private void chromeFoot(Slide slide) {
        int page = page();
        if (page == slides.size() - 1) return;
        float foot = pen.h - pen.bottom - 32f;
        boolean still = Math.abs(pos - page) < 0.02f;
        // The one place that says whether the page is waiting for something.
        float pushed = clock - nudgeAt;
        if (slide.task() && !slide.done()) {
            float shake = pushed < 500f ? Pen.sin(pushed / 18f) * 7f * (1f - pushed / 500f) : 0f;
            boolean skip = canSkip(slide);
            String say = skip ? Slide.say("Pomiń", "Pomiń: strzałka w dół") : pushed < 1_800f ? slide.nudge() : null;
            if (say != null && still) {
                float half = pen.measure(say, 14f, true) / 2f + 20f;
                pen.glass(Pen.W / 2 - half + shake, foot - 18, Pen.W / 2 + half + shake, foot + 18, 18, skip ? 0xFFFFFFFF : Pen.RED, skip ? 1f : 2.2f, clock);
                pen.text(say, Pen.W / 2 + shake, foot + 5f, 14f, Pen.INK, true, 0);
            }
        } else if (free(slide) && still) {
            float in = slide.task() ? slide.since() - ANSWER_MS : slide.t - 3_200f;
            if (in > 0f) {
                float a = Math.min(1f, in / 400f);
                for (int i = 0; i < 2; i++) {
                    float p = ((clock / 1_400f) + i * 0.5f) % 1f, cy = foot - 12f + 20f * p;
                    int color = Pen.alpha(Pen.INK, a * Pen.sin(p * 3.1416f));
                    pen.stroke(Pen.W / 2 - 9, cy, Pen.W / 2, cy + 6, 3f, color);
                    pen.stroke(Pen.W / 2 + 9, cy, Pen.W / 2, cy + 6, 3f, color);
                }
            }
        }
        if (still && page > 0 && !Slide.remote) {
            pen.glass(Pen.W - 56, foot - 20, Pen.W - 16, foot + 20, 20, -1f);
            float x = Pen.W - 36;
            pen.stroke(x, foot - 8, x, foot + 4, 2f, Pen.INK);
            pen.stroke(x - 5, foot - 4, x, foot - 9, 2f, Pen.INK);
            pen.stroke(x + 5, foot - 4, x, foot - 9, 2f, Pen.INK);
            pen.stroke(x - 8, foot + 1, x - 8, foot + 8, 2f, Pen.INK);
            pen.stroke(x + 8, foot + 1, x + 8, foot + 8, 2f, Pen.INK);
            pen.stroke(x - 8, foot + 8, x + 8, foot + 8, 2f, Pen.INK);
        }
    }

    // ── Moving ──────────────────────────────────────────────────────────────────

    private void step(float dt) {
        clock += dt;
        // The page starts telling as soon as a good part of it is in.
        int lead = page();
        float ahead = pos - (float) Math.floor(pos);
        if (ahead > 0.14f && ahead < 0.5f) slideTime((int) Math.floor(pos) + 1, dt);
        slideTime(lead, dt);
        if (dragging) return;
        // A spring that lands without swinging.
        float left = target - pos, seconds = dt / 1000f;
        float force = left * 170f - speed * 25f;
        speed += force * seconds;
        pos += speed * seconds;
        if (Math.abs(left) < 0.0006f && Math.abs(speed) < 0.01f) {
            if (pos != target) {
                pos = target;
                for (int i = page() + 1; i < slides.size(); i++) slides.get(i).reset();
            }
            speed = 0f;
        }
    }

    private void slideTime(int index, float dt) {
        if (index >= 0 && index < slides.size()) {
            if (slides.get(index).t == 0f) listener.onPage(index);
            slides.get(index).t += dt;
        }
    }

    void go(int page) {
        target = Math.max(0, Math.min(slides.size() - 1, page));
        invalidate();
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = (e.getX() - (getWidth() - Pen.W * unit) / 2f) / unit, y = e.getY() / unit;
        Slide slide = slide();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = x;
                downY = e.getY();
                downPos = pos;
                downAt = e.getEventTime();
                if (velocity != null) velocity.recycle();
                velocity = VelocityTracker.obtain();
                velocity.addMovement(e);
                slideHas = Math.abs(pos - page()) < 0.02f && y > pen.top + 56 && !onFurniture(x, y) && slide.touch(e, x, y);
                return true;
            case MotionEvent.ACTION_MOVE:
                velocity.addMovement(e);
                if (slideHas) {
                    slide.touch(e, x, y);
                    return true;
                }
                float moved = downY - e.getY();
                if (!dragging && Math.abs(moved) > slop) {
                    dragging = true;
                    speed = 0f;
                    downY = e.getY();
                    downPos = pos;
                    moved = 0f;
                }
                if (dragging) drag(moved / getHeight());
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (slideHas) {
                    slide.touch(e, x, y);
                    slideHas = false;
                    return true;
                }
                if (dragging) {
                    velocity.addMovement(e);
                    velocity.computeCurrentVelocity(1000);
                    settle(-velocity.getYVelocity() / getHeight());
                } else if (e.getActionMasked() == MotionEvent.ACTION_UP && e.getEventTime() - downAt < 500) {
                    tap(x, y);
                }
                dragging = false;
                return true;
            default:
                return true;
        }
    }

    /** A key of the remote (Slide.LEFT…OK). False: nothing here for it. */
    boolean key(int key) {
        if (Math.abs(pos - target) > 0.3f) return true; // still turning
        Slide slide = slide();
        int page = page();
        if (slide.task() && !slide.done()) {
            if (key == Slide.DOWN && canSkip(slide) && !(slide instanceof Slide.Own)) {
                slide.finish();
                go(page + 1);
            } else if (!slide.key(key)) {
                if (key == Slide.UP) go(page - 1);
                else nudgeAt = clock;
            }
            return true;
        }
        if (slide.key(key)) return true;
        if (key == Slide.UP) go(page - 1);
        else if ((key == Slide.DOWN || key == Slide.OK) && free(slide)) go(page + 1);
        return true;
    }

    private boolean onFurniture(float x, float y) {
        float foot = pen.h - pen.bottom - 32f;
        return y > foot - 26f && page() < slides.size() - 1;
    }

    private void drag(float by) {
        int from = Math.round(downPos);
        float to = downPos + by;
        if (to > from && !free(slides.get(from))) {
            // Held: it gives a little, less the further it is pulled.
            float pulled = to - from;
            pos = from + 0.07f * (1f - (float) Math.exp(-pulled * 6f));
            if (pulled > 0.05f && clock - nudgeAt > 1_800f && slides.get(from).task() && !slides.get(from).done()) {
                nudgeAt = clock;
                feel(1);
            }
            return;
        }
        pos = Math.max(-0.05f, Math.min(slides.size() - 0.95f, Math.max(from - 1f, Math.min(from + 1f, to))));
    }

    private void settle(float pagesPerSecond) {
        int from = Math.round(downPos);
        boolean on = pos - from > 0.24f || pagesPerSecond > 0.7f && pos > from + 0.01f;
        boolean back = from - pos > 0.24f || pagesPerSecond < -0.7f && pos < from - 0.01f;
        int next = on && free(slides.get(from)) ? from + 1 : back ? from - 1 : from;
        speed = Math.max(-6f, Math.min(6f, pagesPerSecond));
        if (next == from) speed = 0f;
        else feel(0);
        go(next);
    }

    private void tap(float x, float y) {
        float top = pen.top + 32f, foot = pen.h - pen.bottom - 32f;
        if (Math.abs(y - top) < 26 && x > Pen.W - 64) {
            listener.onClose();
            return;
        }
        Slide slide = slide();
        int page = page();
        if (!(Math.abs(y - foot) < 28 && page < slides.size() - 1) && slide.tapped(x, y)) return;
        if (page == slides.size() - 1) return;
        if (Math.abs(y - foot) < 28 && x > Pen.W - 66 && page > 0) listener.onShare(page);
        else if (canSkip(slide) && Math.abs(y - foot) < 28 && Math.abs(x - Pen.W / 2) < 70) {
            feel(1);
            slide.finish();
            go(page + 1);
        } else if (free(slide)) {
            feel(0);
            go(page + 1);
        }
    }

    @Override
    public void feel(int strength) {
        listener.onFeel(this, strength);
    }

    @Override
    public void share() {
        listener.onShare(page());
    }

    @Override
    public void again() {
        for (Slide slide : slides) if (slide != slide()) slide.reset();
        go(0);
    }

    /** {@code page} as a picture, everything on it landed. */
    Bitmap picture(int page) {
        int w = 1080, h = 1920;
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        float scale = w / Pen.W, height = pen.h, top = pen.top, bottom = pen.bottom;
        canvas.scale(scale, scale);
        Slide slide = slides.get(page);
        float t = slide.t, done = slide.doneAt;
        pen.h = h / scale;
        pen.top = 14f;
        pen.bottom = -30f;
        pen.still = true;
        pen.c = canvas;
        slide.t = Math.max(t, 20_000f);
        if (slide.task() && done < 0f) slide.doneAt = 5_000f;
        pen.paper(4_000f, page, 0f);
        slide.draw(pen);
        pen.play(33, 46, 5.5f, Pen.RED);
        pen.text("FHTube  Replay", 45, 51, 14f, Pen.INK, true, -1);
        slide.t = t;
        slide.doneAt = done;
        pen.h = height;
        pen.top = top;
        pen.bottom = bottom;
        pen.still = false;
        return bitmap;
    }

    // For previews and tests: one frame at a set time.
    void show(int page, float at, float doneAt) {
        pos = target = page;
        slides.get(page).t = at;
        slides.get(page).doneAt = doneAt;
        clock = at;
        paused = true;
    }

    void at(float position) {
        pos = position;
    }
}
