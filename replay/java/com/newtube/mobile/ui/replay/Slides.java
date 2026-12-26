package com.newtube.mobile.ui.replay;

import android.view.MotionEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** The pages, in the order they are told. A page with nothing to say is left out. */
final class Slides {
    private static final float W = Pen.W;

    private Slides() {
    }

    static List<Slide> of(Replay r) {
        List<Slide> s = new ArrayList<>();
        s.add(new Start(r));
        s.add(new Minutes(r));
        if (r.videos >= 20) s.add(new Guess(r));
        if (r.shorts > 0 && r.films > 0) s.add(new Split(r));
        if (r.shorts >= 20) s.add(new Flick(r));
        if (r.dated) {
            s.add(new Heat(r));
            s.add(new Best(r));
            if (r.streak >= 3) s.add(new Streak(r));
            s.add(new Week(r));
            s.add(new Months(r));
        }
        if (!r.channels.isEmpty()) s.add(new Bell(r));
        if (r.channels.size() >= 3) s.add(new Race(r));
        if (!r.duels.isEmpty()) s.add(new Duel(r));
        if (r.channels.size() >= 6) s.add(new Bubbles(r));
        if (r.repeat != null) s.add(new Again(r));
        if (r.longest != null) s.add(new Longest(r));
        if (r.first != null) s.add(new Scratch(r));
        if (r.covers.size() >= 3) s.add(new Pairs(r));
        if (r.words.size() >= 5) s.add(new Words(r));
        if (r.finishedPercent >= 0) s.add(new Finished(r));
        s.add(new Advert(r));
        s.add(new Card(r));
        s.add(new Oracle());
        s.add(new Summary(r));
        return s;
    }

    /** A figure running up to where it belongs. */
    private static long run(long to, float t, float start, float duration) {
        return Math.round(to * (double) Pen.out(Pen.window(t, start, duration)));
    }

    // ── 1. The start: held down to open ─────────────────────────────────────────

    private static final class Start extends Slide {
        private final Replay r;
        private boolean held;
        private float charge;
        private float last;

        Start(Replay r) {
            this.r = r;
        }

        @Override boolean task() {
            return true;
        }

        @Override String nudge() {
            return say("Przytrzymaj przycisk", "Naciśnij OK");
        }

        @Override void reset() {
            super.reset();
            held = false;
            charge = last = 0f;
        }

        @Override void draw(Pen p) {
            float dt = t - last;
            last = t;
            if (!done()) {
                charge = Math.max(0f, Math.min(1f, charge + (held ? dt / 1_100f : -dt / 500f)));
                if (charge >= 1f) finish();
            }
            float cx = W / 2, cy = p.h * 0.52f, open = done() ? Pen.window(since(), 0, 700) : 0f;
            String year = r.dated ? String.valueOf(r.year) : "PLAY";
            // The year is behind the button all along, and comes forward.
            float grown = 0.82f + 0.18f * Pen.back(open);
            p.c.save();
            p.c.scale(grown, grown, cx, cy);
            float size = p.fit(year.substring(0, 2), W - 40, 270f, true), a = 0.1f + 0.9f * Pen.out(open);
            p.figure(year.substring(0, 2), cx, cy - 18f, size, a, 0);
            p.figure(year.substring(2), cx, cy + size * 0.74f + 2f, size, a, 0);
            p.c.restore();
            for (int i = 0; i < 4 && done(); i++) {
                float s = Pen.window(since(), i * 130f, 1_100);
                if (s > 0f && s < 1f) p.ring(cx, cy, 60f + s * 420f, 14f * (1f - s) + 1f, Pen.alpha(i % 2 == 0 ? 0xFFFFFFFF : Pen.RED, 0.8f * (1f - s)));
            }
            if (open < 1f) {
                float r0 = (66f + 4f * Pen.sin(t / 380f) - 10f * charge) * (1f - Pen.out(open));
                if (r0 > 1f) {
                    p.light(cx, cy, r0 * 2.6f, Pen.RED, 0.35f + 0.5f * charge);
                    p.glass(cx - r0, cy - r0, cx + r0, cy + r0, r0, charge > 0f ? 0xFFFF8A80 : 0xFFFFFFFF, 1.2f + charge, t);
                    p.play(cx + r0 * 0.05f, cy, r0 * 0.33f, 0xFFFFFFFF);
                    if (charge > 0f) p.arc(cx, cy, r0 + 13f, 6f, -90f, 360f * charge, Pen.RED);
                }
            }
            p.burst(cx, cy, 300f, since(), done() ? 0f : 1e9f, 3);
            float y = title(p, "Cześć" + (r.name.isEmpty() ? "" : ", " + r.name) + (r.dated ? "! To był Twój rok na YouTube" : "! Oto Twoja historia na YouTube"));
            if (!done()) p.lines(say("Przytrzymaj, żeby zacząć", "Naciśnij OK, żeby zacząć"), cx, foot(p) - 30f, W - 48, 18f, Pen.INK, true, 0, 2, t, 700);
            else p.lines(say("Przewijaj w dół", "Dalej: strzałka w dół"), cx, foot(p) - 12f, W - 48, 18f, Pen.INK, true, 0, 1, since(), 700);
        }

        @Override boolean touch(MotionEvent e, float x, float y) {
            if (done()) return false;
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                held = Math.hypot(x - W / 2, y - lastCy()) < 96;
                if (held) host.feel(1);
                return held;
            }
            if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) held = false;
            return true;
        }

        private float lastCy() {
            return ((StoryView) host).pen.h * 0.52f;
        }

        @Override boolean key(int key) {
            if (done()) return false;
            if (key == OK && !held) {
                held = true;
                host.feel(1);
            }
            return true;
        }
    }

    // ── 2. Time ─────────────────────────────────────────────────────────────────

    private static final class Minutes extends Slide {
        private final Replay r;

        Minutes(Replay r) {
            this.r = r;
        }

        @Override void draw(Pen p) {
            float y = title(p, "Tyle minut poleciało na YouTube");
            float done = Pen.out(Pen.window(t, 500, 2_200));
            String now = Replay.n(Math.round(r.minutes() * (double) done));
            float size = p.fit(Replay.n(r.minutes()), W - 48, 150f, true), mid = p.h * 0.45f;
            float land = Pen.window(t, 2_700, 320), punch = 1f + 0.07f * Pen.sin(land * 3.1416f);
            p.c.save();
            p.c.scale(punch, punch, W / 2, mid);
            p.figure(now, W / 2, mid + size * 0.3f, size, Pen.out(Pen.window(t, 350, 400)), 0);
            p.c.restore();
            p.burst(W / 2, mid, 260f, t, 2_700, 5);
            // The bar everyone knows, running along with the figure.
            float bar = mid + size * 0.3f + 58f, l = 24, w = W - 48;
            p.glass(l - 6, bar - 12, l + w + 6, bar + 12, 12, t);
            p.rect(l, bar - 3, l + w, bar + 3, 3, 0x40FFFFFF);
            p.rect(l, bar - 3, l + Math.max(6, w * done), bar + 3, 3, Pen.RED);
            p.light(l + w * done, bar, 34, Pen.RED, 0.8f);
            p.circle(l + w * done, bar, 9f + 2f * Pen.sin(t / 200f), Pen.RED);
            double days = r.minutes() / 1440.0;
            String said = days >= 1 ? "To około " + String.format(new java.util.Locale("pl"), "%.1f", days) + " doby bez przerwy"
                    : "To około " + Replay.plural(Math.max(1, r.minutes() / 60), "godzina", "godziny", "godzin");
            y = p.lines(said, 24, bar + 44, W - 48, 25f, Pen.INK, true, -1, 2, t, 2_900);
            p.lines("Liczone z historii: długość filmu i to, ile z niego zostało obejrzane.", 24, y + 8, W - 48, 14f, Pen.SOFT, false, -1, 3, t, 3_200);
        }
    }

    // ── 3. A guess on the seek bar ──────────────────────────────────────────────

    private static final class Guess extends Slide {
        private final Replay r;
        private final int most;
        private float at = 0.3f;
        private boolean pulling;
        private float bar;
        private float button;

        Guess(Replay r) {
            this.r = r;
            most = Math.max(40, Math.round(r.videos * (1.5f + new Random(r.videos).nextFloat())));
        }

        @Override boolean task() {
            return true;
        }

        @Override String nudge() {
            return "Najpierw zgadnij";
        }

        @Override void reset() {
            super.reset();
            at = 0.3f;
        }

        @Override void draw(Pen p) {
            title(p, r.dated ? "Ile filmów i Shortsów masz w tym roku na koncie?" : "Ile filmów i Shortsów jest w Twojej historii?");
            float mid = p.h * 0.45f, truth = r.videos / (float) most, open = done() ? Pen.inOut(Pen.window(since(), 100, 1_300)) : 0f;
            float shown = at + (truth - at) * open;
            long value = done() && open >= 1f ? r.videos : Math.round(shown * most);
            float size = p.fit(Replay.n(most), W - 48, 140f, true);
            p.figure(Replay.n(value), W / 2, mid, size, Pen.out(Pen.window(t, 300, 500)), 0);
            bar = mid + 78;
            float l = 30, w = W - 60;
            p.glass(l - 14, bar - 26, l + w + 14, bar + 26, 26, t);
            p.rect(l, bar - 4, l + w, bar + 4, 4, 0x40FFFFFF);
            p.rect(l, bar - 4, l + w * shown, bar + 4, 4, Pen.RED);
            if (done()) p.circle(l + w * at, bar, 6, Pen.SOFT);
            float knob = pulling ? 17f : 13f + 1.5f * Pen.sin(t / 260f);
            p.light(l + w * shown, bar, 50, Pen.RED, 0.7f);
            p.circle(l + w * shown, bar, knob, 0xFFFFFFFF);
            p.circle(l + w * shown, bar, knob - 4f, Pen.RED);
            button = bar + 92;
            if (!done()) {
                p.red(W / 2 - 110, button - 27, W / 2 + 110, button + 27, 27);
                p.text("To mój typ", W / 2, button + 6.5f, 18f, 0xFFFFFFFF, true, 0);
                p.lines(say("Przeciągnij czerwoną kropkę", "Strzałki w lewo i prawo, potem OK"), W / 2, button + 44, W - 48, 15f, Pen.SOFT, false, 0, 1, t, 900);
            } else {
                float off = Math.abs(at - truth) / truth;
                long typ = Math.round(at * most);
                String said = off < 0.12f ? "Prawie idealnie!" : at > truth ? "Mniej, niż się wydaje" : "Więcej, niż się wydaje";
                float y = p.lines(said, 24, button - 26, W - 48, 27f, Pen.INK, true, -1, 2, since(), 1_300);
                p.lines("Twój typ: " + Replay.n(typ), 24, y + 4, W - 48, 17f, Pen.SOFT, false, -1, 1, since(), 1_450);
                if (off < 0.12f) p.burst(W / 2, mid, 280, since(), 1_400, 8);
            }
        }

        @Override boolean touch(MotionEvent e, float x, float y) {
            if (done()) return false;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    pulling = Math.abs(y - bar) < 44;
                    if (!pulling && !inside(x, y, W / 2 - 115, button - 32, W / 2 + 115, button + 32)) return false;
                    if (pulling) host.feel(0);
                    break;
                case MotionEvent.ACTION_UP:
                    if (!pulling && inside(x, y, W / 2 - 115, button - 32, W / 2 + 115, button + 32)) finish();
                    pulling = false;
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    pulling = false;
                    return true;
                default:
            }
            if (pulling) {
                float next = Math.max(0.01f, Math.min(1f, (x - 30) / (W - 60)));
                if ((int) (next * 30) != (int) (at * 30)) host.feel(0);
                at = next;
            }
            return true;
        }

        @Override boolean key(int key) {
            if (done()) return false;
            if (key == LEFT || key == RIGHT) at = Math.max(0.01f, Math.min(1f, at + (key == LEFT ? -0.025f : 0.025f)));
            else if (key == OK) finish();
            return key != UP;
        }
    }

    // ── 4. Films and Shorts ─────────────────────────────────────────────────────

    private static final class Split extends Slide {
        private final Replay r;

        Split(Replay r) {
            this.r = r;
        }

        @Override void draw(Pen p) {
            float part = r.films / (float) r.videos;
            float top = title(p, part >= 0.5f ? "Wygrywają filmy" : "Wygrywają Shortsy") + 14, foot = foot(p) - 78, mid = W / 2;
            column(p, 24, top, mid - 8, foot, part, "Filmy", r.films, true, 300);
            column(p, mid + 8, top, W - 24, foot, 1f - part, "Shortsy", r.shorts, false, 480);
        }

        private void column(Pen p, float l, float top, float right, float foot, float part, String name, int count, boolean wide, float start) {
            float in = Pen.back(Pen.window(t, start, 700));
            p.c.save();
            p.c.translate(0, (1f - in) * 260f);
            p.glass(l, top, right, foot, 34, t);
            // Liquid as high as the share of it.
            float level = foot - (foot - top) * (0.1f + 0.86f * part) * Pen.out(Pen.window(t, start + 300, 1_800));
            android.graphics.Path glass = new android.graphics.Path(), wave = new android.graphics.Path();
            glass.addRoundRect(new android.graphics.RectF(l, top, right, foot), 34, 34, android.graphics.Path.Direction.CW);
            p.c.clipPath(glass);
            for (int k = 0; k < 2; k++) {
                wave.reset();
                wave.moveTo(l, foot);
                for (int i = 0; i <= 24; i++) {
                    float u = i / 24f;
                    wave.lineTo(l + (right - l) * u, level - (1 - k) * 9 + Pen.sin(u * 6f + t / (k == 0 ? 420f : 330f) + k * 2f) * 6f);
                }
                wave.lineTo(right, foot);
                wave.close();
                p.fill.setColor(0xFF000000);
                p.fill.setShader(new android.graphics.LinearGradient(0, level, 0, foot, k == 0 ? 0x80FF7A4D : (wide ? 0xF2FF2B40 : 0xF2FF6A3D), wide ? 0xE68E0B1E : 0xE6A3260B, android.graphics.Shader.TileMode.CLAMP));
                p.c.drawPath(wave, p.fill);
                p.fill.setShader(null);
            }
            float cx = (l + right) / 2, icon = top + 58;
            if (wide) p.glass(cx - 34, icon - 21, cx + 34, icon + 21, 11, 0xFFFFFFFF, 1.5f, -1);
            else p.glass(cx - 18, icon - 30, cx + 18, icon + 30, 11, 0xFFFFFFFF, 1.5f, -1);
            p.play(cx + 1, icon, 8, 0xFFFFFFFF);
            p.c.restore();
            float a = Pen.out(Pen.window(t, start + 500, 500));
            String figure = Replay.n(run(count, t, start + 400, 1_700));
            p.text(figure, cx, foot + 38, p.fit(Replay.n(count), right - l, 34, true), Pen.alpha(Pen.INK, a), true, 0);
            p.text(name + ", " + Math.round(part * 100) + "%", cx, foot + 62, 16, Pen.alpha(Pen.SOFT, a), false, 0);
        }
    }

    // ── 5. Shorts, flicked ──────────────────────────────────────────────────────

    private static final class Flick extends Slide implements Slide.Own {
        private static final int NEED = 5;
        private final Replay r;
        private int flicks;
        private float from;
        private float pull;
        private float flownAt = -10_000f;
        private boolean on;

        Flick(Replay r) {
            this.r = r;
        }

        @Override boolean task() {
            return true;
        }

        @Override String nudge() {
            return say("Przerzuć Shortsy palcem", "Naciskaj OK");
        }

        @Override void reset() {
            super.reset();
            flicks = 0;
            pull = 0f;
            flownAt = -10_000f;
        }

        @Override void draw(Pen p) {
            float top = title(p, done() ? "Tyle przejechał Twój kciuk" : say("Rozgrzej kciuk. Przerzuć 5 Shortsów", "Rozgrzej kciuk. Naciśnij OK 5 razy"));
            float foot = foot(p) - 10, high = Math.min(foot - top - 20, 470), wide = high * 0.56f, cx = W / 2, cy = (top + foot) / 2;
            float gone = done() ? Pen.inOut(Pen.window(since(), 250, 700)) : 0f, fly = Pen.window(t, flownAt, 260);
            if (gone < 1f) {
                p.c.save();
                p.c.translate(0, -gone * p.h);
                for (int i = 2; i >= 0; i--) {
                    float depth = i - (fly < 1f ? Pen.out(fly) - 1f : 0f), k = 1f - depth * 0.07f;
                    float y = cy + depth * 20f - (i == 0 ? pull : 0f), arrive = Pen.back(Pen.window(t, 250 + i * 90, 600));
                    p.c.save();
                    p.c.scale(k, k, cx, cy);
                    p.c.translate(0, (1f - arrive) * 500f);
                    card(p, cx, y, wide, high, flicks + i);
                    p.c.restore();
                }
                if (fly < 1f) {
                    p.c.save();
                    p.c.rotate(-6f * fly, cx, cy);
                    card(p, cx, cy - Pen.out(fly) * p.h, wide, high, flicks - 1);
                    p.c.restore();
                }
                for (int i = 0; i < NEED; i++) p.circle(W - 26, cy - 40 + i * 20, 5, i < flicks ? Pen.RED : 0x4DFFFFFF);
                if (flicks == 0) {
                    float s = (t % 1_500f) / 1_500f;
                    p.circle(cx, cy + 90 - 120 * Pen.inOut(s), 20, Pen.alpha(0xFFFFFFFF, 0.5f * Pen.sin(s * 3.1416f)));
                }
                p.c.restore();
            }
            if (done()) {
                int metres = r.thumbMetres();
                boolean far = metres >= 1000;
                String full = far ? String.format(new java.util.Locale("pl"), "%.1f km", metres / 1000f) : metres + " m";
                float now = Pen.out(Pen.window(since(), 700, 1_600)) * metres, size = p.fit(full, W - 48, 130, true);
                p.figure(far ? String.format(new java.util.Locale("pl"), "%.1f km", now / 1000f) : Math.round(now) + " m", W / 2, p.h * 0.46f, size, Pen.window(since(), 600, 300), 0);
                String said = metres >= 210 ? "To " + Replay.plural(Math.round(metres / 105f), "boisko do piłki", "boiska do piłki", "boisk do piłki") + " na długość"
                        : "Ekran za ekranem, bez przerwy";
                float y = p.lines(said, 24, p.h * 0.46f + 50, W - 48, 25, Pen.INK, true, -1, 2, since(), 1_700);
                p.lines(Replay.plural(r.shorts, "Short", "Shortsy", "Shortsów") + ", po około 14 cm na każdy", 24, y + 6, W - 48, 16, Pen.SOFT, false, -1, 2, since(), 1_900);
                p.burst(W / 2, p.h * 0.42f, 260, since(), 2_300, 12);
            }
        }

        private void card(Pen p, float cx, float cy, float wide, float high, int index) {
            float l = cx - wide / 2, r0 = cx + wide / 2, top = cy - high / 2, foot = cy + high / 2;
            p.cover(r.shortCovers.get(Math.floorMod(index, r.shortCovers.size())), "", l, top, r0, foot, 30);
            p.glass(l, top, r0, foot, 30, 0xFFFFFFFF, 0.35f, t);
            for (int i = 0; i < 3; i++) p.circle(r0 - 24, foot - 50 - i * 40, 12, 0x80000000);
            p.play(cx, cy, 15, 0xE6FFFFFF);
            p.rect(l + 18, foot - 36, l + wide * 0.62f, foot - 28, 4, 0xB3FFFFFF);
            p.rect(l + 18, foot - 22, l + wide * 0.44f, foot - 15, 4, 0x80FFFFFF);
        }

        @Override boolean touch(MotionEvent e, float x, float y) {
            if (done()) return false;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    from = y;
                    on = true;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (on) pull = Math.max(-20, from - y);
                    if (on && pull > 90) {
                        on = false;
                        pull = 0;
                        flicks++;
                        flownAt = t;
                        host.feel(1);
                        if (flicks >= NEED) finish();
                    }
                    return true;
                default:
                    on = false;
                    pull = 0;
                    return true;
            }
        }

        @Override boolean key(int key) {
            if (done() || key != OK && key != DOWN) return false;
            flicks++;
            flownAt = t;
            if (flicks >= NEED) finish();
            return true;
        }
    }

    // ── 6. The year, a dot a day ────────────────────────────────────────────────

    private static final class Heat extends Slide {
        private final Replay r;
        private int picked = -1;
        private float gridTop, cellW, cellH;

        Heat(Replay r) {
            this.r = r;
        }

        @Override void draw(Pen p) {
            gridTop = title(p, "Każde światełko to jeden dzień roku") + 26;
            float foot = foot(p) - 64;
            cellW = (W - 48) / 12f;
            cellH = (foot - gridTop) / 31f;
            int start = Days.of(r.year, 1, 1);
            for (int m = 0; m < 12; m++) {
                p.text(Days.MONTHS_SHORT[m], 24 + cellW * (m + 0.5f), gridTop - 10, 11, Pen.alpha(Pen.SOFT, Pen.window(t, 200 + m * 50, 300)), false, 0);
                int first = Days.of(r.year, m + 1, 1) - start;
                for (int d = 0; d < Days.length(r.year, m + 1); d++) {
                    int count = r.perDay[first + d];
                    float in = Pen.back(Pen.window(t, 250 + (m + d) * 26, 380));
                    if (in <= 0f) continue;
                    float strength = count == 0 ? 0f : 0.25f + 0.75f * (float) Math.sqrt(count / (float) r.bestDayVideos);
                    float x = 24 + cellW * (m + 0.5f), y = gridTop + cellH * (d + 0.5f), size = Math.min(cellW, cellH) * 0.42f * in;
                    boolean on = first + d == picked;
                    if (strength > 0.75f && !on) p.light(x, y, size * 3.2f, Pen.RED, 0.3f + 0.12f * Pen.sin(t / 300f + d + m));
                    p.circle(x, y, on ? size * 1.7f : size, on ? 0xFFFFFFFF : count == 0 ? 0x24FFFFFF : Pen.mix(0xFF4A0A16, strength > 0.8f ? 0xFFFF8A66 : Pen.RED, strength));
                }
            }
            int days = 0;
            for (int count : r.perDay) if (count > 0) days++;
            String said = picked >= 0 ? Days.say(start + picked) + ": " + Replay.plural(r.perDay[picked], "film", "filmy", "filmów")
                    : "YouTube grał przez " + Replay.plural(days, "dzień", "dni", "dni") + " w roku";
            p.lines(said, 24, foot + 14, W - 48, 20, Pen.INK, true, -1, 2, t, 1_600);
            if (picked < 0) p.lines(say("Dotknij dnia", ""), 24, foot + 42, W - 48, 15, Pen.SOFT, false, -1, 1, t, 1_900);
        }

        @Override boolean tapped(float x, float y) {
            int m = (int) Math.floor((x - 24) / cellW), d = (int) Math.floor((y - gridTop) / cellH);
            if (m < 0 || m > 11 || d < 0 || d >= Days.length(r.year, m + 1)) return false;
            picked = Days.of(r.year, m + 1, d + 1) - Days.of(r.year, 1, 1);
            host.feel(0);
            return true;
        }
    }

    // ── 7. The fullest day ──────────────────────────────────────────────────────

    private static final class Best extends Slide {
        private final Replay r;

        Best(Replay r) {
            this.r = r;
        }

        @Override void draw(Pen p) {
            title(p, "Jeden dzień pobił wszystkie");
            int[] day = Days.parts(r.bestDay);
            float cx = W / 2, cy = p.h * 0.47f;
            int n = Math.min(9, r.bestDayWatches.size());
            for (int i = 0; i < n; i++) {
                float in = Pen.out(Pen.window(t, 900 + i * 90, 900)), turn = i * 6.283f / n + t / 9_000f;
                float x = cx + Pen.cos(turn) * 150f * in, y = cy + Pen.sin(turn) * 205f * in, w = 116f * (0.4f + 0.6f * in);
                p.c.save();
                p.c.rotate(Pen.sin(t / 1_300f + i) * 7f, x, y);
                p.cover(Replay.cover(r.bestDayWatches.get(i).id), r.bestDayWatches.get(i).title, x - w / 2, y - w * 0.28f, x + w / 2, y + w * 0.28f, 12);
                p.c.restore();
            }
            float in = Pen.back(Pen.window(t, 400, 620)), r0 = 104f * in;
            if (in > 0f) {
                p.light(cx, cy, 230, Pen.RED, 0.7f);
                p.circle(cx, cy, r0, 0xE6140507);
                p.glass(cx - r0, cy - r0, cx + r0, cy + r0, r0, 0xFFFF8A80, 1.4f, t);
                p.figure(String.valueOf(day[2]), cx, cy + 26f, 118f * in, 1f, 0);
                p.text(Days.MONTHS_OF[day[1] - 1], cx, cy + 58f, p.fit(Days.MONTHS_OF[day[1] - 1], 160, 24, true), Pen.INK, true, 0);
            }
            p.lines(Replay.plural(run(r.bestDayVideos, t, 1_200, 1_200), "film", "filmy", "filmów") + " w jeden dzień", 24, foot(p) - 62, W - 48, 26, Pen.INK, true, -1, 2, t, 1_100);
        }
    }

    // ── 8. Days in a row ────────────────────────────────────────────────────────

    private static final class Streak extends Slide {
        private final Replay r;

        Streak(Replay r) {
            this.r = r;
        }

        @Override void draw(Pen p) {
            title(p, "Najdłużej bez dnia przerwy");
            float top = p.h * 0.32f, size = p.fit(String.valueOf(r.streak), W - 48, 190, true);
            p.figure(String.valueOf(run(r.streak, t, 400, 2_000)), 24, top + size * 0.36f, size, Pen.window(t, 300, 300), -1);
            // A chain of play marks, one a day, burning along its length.
            int beads = Math.min(r.streak, 56);
            float from = top + size * 0.36f + 46, to = foot(p) - 96;
            float px = 0, py = 0;
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < beads; i++) {
                    float u = i / (float) Math.max(1, beads - 1), in = Pen.back(Pen.window(t, 700 + i * 1_800f / beads, 360));
                    if (in <= 0f) continue;
                    float x = W * (0.5f + 0.38f * Pen.sin(u * 10f + t / 1_700f)), y = from + (to - from) * u;
                    if (pass == 0) {
                        if (i > 0) p.stroke(px, py, x, y, 3, 0x80FF2B40);
                        px = x;
                        py = y;
                    } else {
                        float s = Math.max(9f, Math.min(20f, 330f / beads)) * in, hot = Pen.sin(t / 220f - i * 0.5f) * 0.5f + 0.5f;
                        p.light(x, y, s * 2.4f, Pen.RED, 0.25f + 0.4f * hot);
                        p.circle(x, y, s, Pen.mix(Pen.DEEP, Pen.HOT, hot));
                        p.play(x + s * 0.04f, y, s * 0.34f, 0xFFFFFFFF);
                    }
                }
            }
            float y = p.lines(r.streak == 1 ? "dzień z rzędu" : "dni z rzędu", 24, foot(p) - 74, W - 48, 27, Pen.INK, true, -1, 1, t, 2_300);
            p.lines(Days.say(r.streakFrom) + " – " + Days.say(r.streakFrom + r.streak - 1), 24, y + 2, W - 48, 16, Pen.SOFT, false, -1, 1, t, 2_500);
        }
    }

    // ── 9. The week ─────────────────────────────────────────────────────────────

    private static final class Week extends Slide {
        private final Replay r;

        Week(Replay r) {
            this.r = r;
        }

        @Override void draw(Pen p) {
            int most = 1, best = 0, sum = 0;
            for (int i = 0; i < 7; i++) {
                sum += r.perWeekday[i];
                if (r.perWeekday[i] > most) {
                    most = r.perWeekday[i];
                    best = i;
                }
            }
            float top = title(p, "Najwięcej oglądasz " + Days.WEEKDAYS_ON[best]) + 20, foot = foot(p) - 66, row = (foot - top) / 7f;
            for (int i = 0; i < 7; i++) {
                float in = Pen.back(Pen.window(t, 300 + i * 110, 800)), y = top + row * i + 5, high = row - 10;
                float wide = (W - 48) * (0.34f + 0.66f * r.perWeekday[i] / most) * in;
                if (in <= 0f) continue;
                if (i == best) {
                    p.light(24 + wide, y + high / 2, 80, Pen.RED, 0.6f);
                    p.red(24, y, 24 + wide, y + high, high / 2);
                }
                p.glass(24, y, 24 + wide, y + high, high / 2, t + i * 300);
                p.text(Days.WEEKDAYS[i], 24 + high * 0.42f, y + high / 2 + 6, 17, Pen.INK, true, -1);
                p.text(Math.round(r.perWeekday[i] * 100f / Math.max(1, sum)) + "%", 24 + wide - high * 0.42f, y + high / 2 + 6, 17, Pen.alpha(Pen.INK, Pen.window(t, 900 + i * 110, 300)), true, 1);
            }
            boolean weekend = r.perWeekday[5] + r.perWeekday[6] > sum * 0.36f;
            p.lines(weekend ? "Weekend zdecydowanie należy do YouTube" : "Zwykłe dni też mają swoje filmy", 24, foot + 14, W - 48, 20, Pen.INK, true, -1, 2, t, 1_600);
        }
    }

    // ── 10. The months, to be touched ───────────────────────────────────────────

    private static final class Months extends Slide {
        private final Replay r;
        private int picked;
        private float top, foot;

        Months(Replay r) {
            this.r = r;
            for (int i = 1; i < 12; i++) if (r.perMonth[i] > r.perMonth[picked]) picked = i;
        }

        @Override void draw(Pen p) {
            float y = title(p, say("Przesuń palcem przez rok", "Przejdź strzałkami przez rok"));
            float size = 92;
            p.figure(Replay.n(r.perMonth[picked]), 24, y + size * 0.86f, p.fit(Replay.n(r.perMonth[picked]), W - 48, size, true), Pen.window(t, 300, 400), -1);
            p.text(Days.MONTHS[picked], 24, y + size + 24, 24, Pen.alpha(Pen.INK, Pen.window(t, 500, 400)), true, -1);
            top = y + size + 56;
            foot = foot(p) - 34;
            int most = 1;
            for (int count : r.perMonth) most = Math.max(most, count);
            p.glass(16, top - 12, W - 16, foot + 34, 30, t);
            float step = (W - 56) / 12f;
            for (int i = 0; i < 12; i++) {
                float in = Pen.back(Pen.window(t, 400 + i * 70, 700)), x = 28 + step * i, high = Math.max(8, (foot - top - 12) * r.perMonth[i] / most * in);
                if (i == picked) p.light(x + step / 2, foot - high, 60, Pen.RED, 0.6f);
                if (i == picked) p.red(x + 3, foot - high, x + step - 3, foot, 9);
                else p.rect(x + 3, foot - high, x + step - 3, foot, 9, 0x59FF6A70);
                p.text(Days.MONTHS_SHORT[i].substring(0, 1).toUpperCase(), x + step / 2, foot + 21, 13, i == picked ? Pen.INK : Pen.SOFT, i == picked, 0);
            }
        }

        @Override boolean touch(MotionEvent e, float x, float y) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN && (y < top || y > foot + 34)) return false;
            int month = Math.max(0, Math.min(11, (int) ((x - 28) / ((W - 56) / 12f))));
            if (month != picked) {
                picked = month;
                host.feel(0);
            }
            return true;
        }

        @Override boolean key(int key) {
            if (key != LEFT && key != RIGHT) return false;
            picked = Math.floorMod(picked + (key == LEFT ? -1 : 1), 12);
            return true;
        }
    }

    // ── 11. The channel of the year, rung for ───────────────────────────────────

    private static final class Bell extends Slide {
        private static final int NEED = 3;
        private final Replay r;
        private int rings;
        private float rungAt = -10_000f;
        private float cy;

        Bell(Replay r) {
            this.r = r;
        }

        @Override boolean task() {
            return true;
        }

        @Override String nudge() {
            return say("Zadzwoń dzwonkiem", "Naciśnij OK 3 razy");
        }

        @Override void reset() {
            super.reset();
            rings = 0;
            rungAt = -10_000f;
        }

        @Override void draw(Pen p) {
            Replay.Channel top = r.channels.get(0);
            float cx = W / 2, open = done() ? Pen.window(since(), 250, 700) : 0f;
            cy = p.h * 0.46f;
            title(p, done() ? r.dated ? "Kanał roku to…" : "Twój kanał numer jeden to…" : (r.dated ? "Kanał roku" : "Twój ulubiony kanał") + " jest za tymi drzwiami. Zadzwoń 3 razy");
            if (open < 1f) {
                float since = t - rungAt, swing = since < 900 ? Pen.sin(since / 42f) * 24f * (1f - since / 900f) : Pen.sin(t / 700f) * 3f;
                float out = 1f - Pen.out(open), r0 = 92f * out;
                p.light(cx, cy, 200, Pen.RED, 0.3f + 0.2f * rings);
                for (int i = 0; i < 2 && since < 900; i++) {
                    float s = Pen.window(since, i * 150, 700);
                    p.ring(cx, cy, 92 + s * 110, 5 * (1 - s) + 0.5f, Pen.alpha(0xFFFFFFFF, 0.6f * (1 - s)));
                }
                p.glass(cx - r0, cy - r0, cx + r0, cy + r0, r0, 0xFFFF8A80, 1.2f + rings * 0.4f, t);
                p.c.save();
                p.c.rotate(swing, cx, cy - 48);
                p.c.scale(out, out, cx, cy);
                bell(p, cx, cy);
                p.c.restore();
                for (int i = 0; i < NEED; i++) p.circle(cx - 24 + i * 24, cy + 130, 6, Pen.alpha(i < rings ? Pen.RED : 0x59FFFFFF, out));
            }
            if (done()) {
                float in = Pen.back(Pen.window(since(), 500, 800));
                float r0 = 104f * in;
                p.light(cx, cy - 40, 260, Pen.RED, 0.8f * Math.min(1f, in));
                for (int i = 0; i < 3; i++) p.arc(cx, cy - 40, 118 + i * 13, 4 - i, since() / (14f + i * 9f) * (i % 2 == 0 ? 1 : -1), 200 - i * 40, Pen.alpha(i == 1 ? 0xFFFFFFFF : Pen.RED, 0.8f * Math.min(1f, in)));
                if (r0 > 1f) p.cover(top.photo.isEmpty() ? top.cover : top.photo, top.name, cx - r0, cy - 40 - r0, cx + r0, cy - 40 + r0, r0);
                p.burst(cx, cy - 40, 320, since(), 800, 20);
                float size = p.fit(top.name, W - 48, 50, true);
                List<String> name = size >= 30 ? java.util.Collections.singletonList(top.name) : p.wrap(top.name, W - 48, 34, true, 2);
                if (size < 30) size = 34;
                float y = cy + 118;
                for (int i = 0; i < name.size(); i++) {
                    float a = Pen.out(Pen.window(since(), 900 + i * 120, 500));
                    p.figure(name.get(i), cx, y + (1 - a) * 26, size, a, 0);
                    y += size * 1.05f;
                }
                y = p.lines(Replay.plural(top.videos, "film", "filmy", "filmów") + ", około " + Replay.n(Math.max(1, top.seconds / 60)) + " min", cx, y - size * 0.6f, W - 48, 19, Pen.INK, true, 0, 1, since(), 1_300);
            }
        }

        private void bell(Pen p, float x, float y) {
            android.graphics.Path b = new android.graphics.Path();
            b.moveTo(x - 38, y + 24);
            b.cubicTo(x - 24, y + 8, x - 30, y - 38, x, y - 38);
            b.cubicTo(x + 30, y - 38, x + 24, y + 8, x + 38, y + 24);
            b.close();
            p.fill.setColor(0xFF000000);
                p.fill.setShader(new android.graphics.LinearGradient(0, y - 40, 0, y + 26, 0xFFFFFFFF, 0xFFFF5B5B, android.graphics.Shader.TileMode.CLAMP));
            p.c.drawPath(b, p.fill);
            p.fill.setShader(null);
            p.circle(x, y - 42, 6, 0xFFFFFFFF);
            p.arc(x, y + 26, 11, 7, 20, 140, 0xFFFF5B5B);
        }

        @Override boolean touch(MotionEvent e, float x, float y) {
            if (done() || e.getActionMasked() != MotionEvent.ACTION_DOWN) return !done();
            if (Math.hypot(x - W / 2, y - cy) > 120) return false;
            rings++;
            rungAt = t;
            host.feel(1);
            if (rings >= NEED) finish();
            return true;
        }

        @Override boolean key(int key) {
            if (done() || key != OK) return false;
            rings++;
            rungAt = t;
            if (rings >= NEED) finish();
            return true;
        }
    }

    // ── 12. The race ────────────────────────────────────────────────────────────

    private static final class Race extends Slide {
        private final Replay r;

        Race(Replay r) {
            this.r = r;
        }

        @Override void draw(Pen p) {
            float top = title(p, "Wyścig o Twoją uwagę") + 8, foot = foot(p);
            int n = Math.min(5, r.channels.size());
            long most = 1;
            for (int i = 0; i < n; i++) most = Math.max(most, r.channels.get(i).seconds);
            float row = (foot - top) / n, art = Math.min(58, row * 0.52f), run = W - 48 - art;
            for (int i = 0; i < n; i++) {
                Replay.Channel c = r.channels.get(i);
                float in = Pen.out(Pen.window(t, 200 + i * 80, 500)), y = top + row * i, bar = y + row - art - 8;
                float q = Pen.window(t, 700, 2_700), far = run * (0.1f + 0.9f * c.seconds / most);
                // Ahead, behind, ahead again: settled only at the line.
                float at = q >= 1f ? far : Math.max(0, Math.min(run, far * (Pen.inOut(q) + 0.55f * Pen.sin(q * 12f + i * 2.2f) * (1 - q) * q)));
                p.text(p.cut(c.name, W - 130, 19, true), 24, bar - 9, 19, Pen.alpha(Pen.INK, in), true, -1);
                p.text(Replay.n(Math.max(1, c.seconds / 60)) + " min", W - 24, bar - 9, 15, Pen.alpha(Pen.SOFT, in), false, 1);
                p.glass(24, bar, W - 24, bar + art, art / 2, 0xFFFFFFFF, 0.6f * in, -1);
                if (i == 0) p.light(24 + at + art / 2, bar + art / 2, 70, Pen.RED, 0.7f);
                if (i == 0) p.red(24, bar, 24 + at + art, bar + art, art / 2);
                else p.rect(24, bar, 24 + at + art, bar + art, art / 2, Pen.alpha(0xFF8E1B2B, 0.85f * in));
                p.c.save();
                p.c.rotate((at - far) / art * 114f, 24 + at + art / 2, bar + art / 2);
                p.cover(c.photo.isEmpty() ? c.cover : c.photo, c.name, 24 + at + 3, bar + 3, 24 + at + art - 3, bar + art - 3, art / 2 - 3);
                p.c.restore();
            }
        }
    }

    // ── 13. Which of two ────────────────────────────────────────────────────────

    private static final class Duel extends Slide implements Slide.Own {
        private final Replay r;
        private int round;
        private int score;
        private int chosen = -1;
        private float chosenAt;
        private float roundAt;
        private float top, foot;

        Duel(Replay r) {
            this.r = r;
        }

        @Override boolean task() {
            return true;
        }

        @Override String nudge() {
            return say("Wybierz jeden z kanałów", "Góra lub dół, potem OK");
        }

        @Override void reset() {
            super.reset();
            round = score = 0;
            chosen = -1;
            roundAt = 0f;
        }

        @Override void draw(Pen p) {
            if (chosen >= 0 && t - chosenAt > 1_500) {
                chosen = -1;
                round++;
                roundAt = t;
                if (round >= r.duels.size()) finish();
            }
            top = title(p, done() ? "Znasz siebie?" : "Który kanał leciał u Ciebie częściej?") + 10;
            foot = foot(p) - 40;
            if (done() || round >= r.duels.size()) {
                int all = r.duels.size();
                p.figure(score + "/" + all, W / 2, p.h * 0.5f, p.fit("3/3", W - 60, 200, true) * Pen.back(Pen.window(since(), 0, 500)) + 1, 1f, 0);
                p.lines(score == all ? "Komplet! Nic się przed Tobą nie ukryje" : score > 0 ? "Nieźle, ale coś Cię zaskoczyło" : "Zero trafień. Rewanż za rok", 24, p.h * 0.5f + 50, W - 48, 25, Pen.INK, true, -1, 2, since(), 300);
                if (score == all) p.burst(W / 2, p.h * 0.45f, 300, since(), 200, 33);
                return;
            }
            Replay.Channel[] pair = r.duels.get(round);
            float half = (foot - top - 16) / 2, own = t - roundAt;
            for (int i = 0; i < 2; i++) {
                Replay.Channel c = pair[i];
                boolean better = c.videos >= pair[1 - i].videos, told = chosen >= 0;
                float in = Pen.back(Pen.window(own, (round == 0 ? 300 : 0) + i * 130, 600)), grow = told ? Pen.out(Pen.window(t, chosenAt, 300)) : 0f;
                float l = 24 + (1 - in) * (i == 0 ? -400 : 400), y = top + i * (half + 16), k = 1f + (better ? 0.02f : -0.05f) * grow;
                p.c.save();
                p.c.scale(k, k, W / 2, y + half / 2);
                if (told && better) p.light(W / 2, y + half / 2, 220, Pen.RED, 0.6f * grow);
                if (told && better) p.rect(l, y, l + W - 48, y + half, 30, Pen.alpha(0xFF9A1024, 0.85f * grow));
                p.glass(l, y, l + W - 48, y + half, 30, 0xFFFFFFFF, told && !better ? 0.4f : 1f, t + i * 900);
                if (remote && !told && cursor == i) p.focus(l, y, l + W - 48, y + half, 30);
                float art = Math.min(half - 36, 118);
                p.cover(c.photo.isEmpty() ? c.cover : c.photo, c.name, l + 18, y + (half - art) / 2, l + 18 + art, y + (half + art) / 2, art / 2);
                List<String> name = p.wrap(c.name, W - 48 - art - 52, 22, true, 3);
                float ty = y + half / 2 - (name.size() - 1) * 13 + (told ? -6 : 7);
                for (String line : name) {
                    p.text(line, l + 34 + art, ty, 22, Pen.alpha(Pen.INK, told && !better ? 0.6f : 1f), true, -1);
                    ty += 27;
                }
                if (told) p.text(Replay.plural(c.videos, "film", "filmy", "filmów"), l + 34 + art, ty + 2, 18, Pen.alpha(Pen.INK, grow), true, -1);
                p.c.restore();
            }
            float mid = top + half + 8;
            p.circle(W / 2, mid, 25, Pen.RED);
            p.text("VS", W / 2, mid + 6, 17, 0xFFFFFFFF, true, 0);
            p.text("Runda " + (round + 1) + " z " + r.duels.size(), 24, foot + 28, 17, Pen.SOFT, false, -1);
        }

        @Override boolean touch(MotionEvent e, float x, float y) {
            if (done()) return false;
            if (e.getActionMasked() != MotionEvent.ACTION_DOWN) return true;
            if (chosen >= 0 || y < top || y > foot || round >= r.duels.size()) return chosen >= 0;
            chosen = y < (top + foot) / 2 ? 0 : 1;
            chosenAt = t;
            Replay.Channel[] pair = r.duels.get(round);
            boolean won = pair[chosen].videos >= pair[1 - chosen].videos;
            if (won) score++;
            host.feel(won ? 2 : 1);
            return true;
        }

        /** The remote's choice, before OK. */
        private int cursor;

        @Override boolean key(int key) {
            if (done()) return false;
            if (key == UP || key == DOWN) cursor = key == UP ? 0 : 1;
            else if (key == OK && chosen < 0 && round < r.duels.size()) {
                chosen = cursor;
                chosenAt = t;
                Replay.Channel[] pair = r.duels.get(round);
                if (pair[chosen].videos >= pair[1 - chosen].videos) score++;
            }
            return true;
        }
    }

    // ── 14. Channels in bubbles ─────────────────────────────────────────────────

    private static final class Bubbles extends Slide {
        private final Replay r;
        private final int n;
        private final float[] x, y, size;
        private int picked;
        private float packedFor;
        private float top;

        Bubbles(Replay r) {
            this.r = r;
            n = Math.min(10, r.channels.size());
            x = new float[n];
            y = new float[n];
            size = new float[n];
        }

        private void pack(float high) {
            packedFor = high;
            Random random = new Random(4);
            float most = r.channels.get(0).videos;
            for (int i = 0; i < n; i++) most = Math.max(most, r.channels.get(i).videos);
            for (int i = 0; i < n; i++) {
                size[i] = Math.min(1f, high / 440f) * (30 + 44 * (float) Math.sqrt(r.channels.get(i).videos / most));
                x[i] = W * (0.2f + 0.6f * random.nextFloat());
                y[i] = high * (0.2f + 0.6f * random.nextFloat());
            }
            for (int k = 0; k < 400; k++) {
                for (int a = 0; a < n; a++) {
                    for (int b = 0; b < a; b++) {
                        float dx = x[a] - x[b], dy = y[a] - y[b], gap = Math.max(0.1f, (float) Math.hypot(dx, dy)), over = (size[a] + size[b] + 8 - gap) / 2;
                        if (over <= 0) continue;
                        x[a] += dx / gap * over;
                        y[a] += dy / gap * over;
                        x[b] -= dx / gap * over;
                        y[b] -= dy / gap * over;
                    }
                    x[a] = Math.max(size[a] + 14, Math.min(W - size[a] - 14, x[a] + (W / 2 - x[a]) * 0.01f));
                    y[a] = Math.max(size[a], Math.min(high - size[a], y[a] + (high / 2 - y[a]) * 0.01f));
                }
            }
        }

        @Override void draw(Pen p) {
            top = title(p, Replay.plural(r.channels.size(), "kanał", "kanały", "kanałów") + (r.dated ? " w jednym roku. " : ". ") + say("Dotknij bańki", "Przechodź strzałkami")) + 6;
            float high = foot(p) - 84 - top;
            if (packedFor != high) pack(high);
            for (int i = 0; i < n; i++) {
                Replay.Channel c = r.channels.get(i);
                float in = Pen.back(Pen.window(t, 250 + i * 80, 800)), s = size[i] * (picked == i ? 1.08f : 0.96f) * Math.max(0, in);
                if (s < 1f) continue;
                float cx = x[i] + Pen.sin(t / 900f + i * 1.7f) * 4, cy = top + y[i] + Pen.cos(t / 1_100f + i * 2.3f) * 5 + (1 - in) * 300;
                if (picked == i) p.light(cx, cy, s * 1.8f, Pen.RED, 0.8f);
                p.cover(c.photo.isEmpty() ? c.cover : c.photo, c.name, cx - s, cy - s, cx + s, cy + s, s);
                p.glass(cx - s, cy - s, cx + s, cy + s, s, picked == i ? 0xFFFF8A80 : 0xFFFFFFFF, 1f, t + i * 500);
                // The highlight that makes a disc a bubble.
                p.c.save();
                p.c.rotate(-32, cx, cy);
                p.rect(cx - s * 0.36f, cy - s * 0.84f, cx + s * 0.36f, cy - s * 0.58f, s * 0.13f, 0x73FFFFFF);
                p.c.restore();
            }
            Replay.Channel c = r.channels.get(picked);
            float a = Pen.window(t, 900, 400), y0 = foot(p) - 48;
            p.text(p.cut(c.name, W - 48, 25, true), 24, y0, 25, Pen.alpha(Pen.INK, a), true, -1);
            p.text(Replay.plural(c.videos, "film", "filmy", "filmów") + ", około " + Replay.n(Math.max(1, c.seconds / 60)) + " min", 24, y0 + 26, 17, Pen.alpha(Pen.SOFT, a), false, -1);
        }

        @Override boolean tapped(float px, float py) {
            for (int i = 0; i < n; i++) {
                if (Math.hypot(px - x[i], py - top - y[i]) < size[i] + 6) {
                    picked = i;
                    host.feel(1);
                    return true;
                }
            }
            return false;
        }

        @Override boolean key(int key) {
            if (key != LEFT && key != RIGHT) return false;
            picked = Math.floorMod(picked + (key == LEFT ? -1 : 1), n);
            return true;
        }
    }

    // ── 15. The one gone back to ────────────────────────────────────────────────

    private static final class Again extends Slide {
        private final Replay r;

        Again(Replay r) {
            this.r = r;
        }

        @Override void draw(Pen p) {
            title(p, "Do tego filmu się wraca");
            Watch w = r.repeat.watch;
            float cx = W / 2, cy = p.h * 0.42f, in = Pen.back(Pen.window(t, 300, 700)), wide = (W - 72) * Math.max(0.01f, in), high = wide * 9 / 16;
            p.light(cx, cy, 280, Pen.RED, 0.5f);
            // Copies of itself falling into place, one for each time.
            int copies = Math.min(5, r.repeat.times);
            for (int i = copies - 1; i >= 0; i--) {
                float q = Pen.out(Pen.window(t, 500 + i * 160, 600)), k = 1f - i * 0.07f;
                p.c.save();
                p.c.translate(0, -i * 20f * q);
                p.c.scale(k, k, cx, cy);
                p.cover(Replay.cover(w.id), w.title, cx - wide / 2, cy - high / 2, cx + wide / 2, cy + high / 2, 20);
                if (i > 0) p.rect(cx - wide / 2, cy - high / 2, cx + wide / 2, cy + high / 2, 20, Pen.alpha(0xFF090304, 0.25f + 0.12f * i));
                p.c.restore();
            }
            p.glass(cx - wide / 2, cy - high / 2, cx + wide / 2, cy + high / 2, 20, 0xFFFFFFFF, 0.3f, t);
            float turn = t / 1_400f * 360f, by = cy + high / 2;
            p.circle(cx + wide / 2 - 34, by, 32, Pen.RED);
            p.c.save();
            p.c.rotate(turn % 360f, cx + wide / 2 - 34, by);
            p.arc(cx + wide / 2 - 34, by, 13, 4, 30, 280, 0xFFFFFFFF);
            p.play(cx + wide / 2 - 34 + 12, by + 7, 5, 0xFFFFFFFF);
            p.c.restore();
            p.figure(r.repeat.times + "×", 24, by + 110, 96, Pen.window(t, 900, 400), -1);
            float y = p.lines(w.title, 24, by + 128, W - 48, 21, Pen.INK, true, -1, 2, t, 1_100);
            p.lines(w.channel, 24, y + 2, W - 48, 16, Pen.SOFT, false, -1, 1, t, 1_300);
        }
    }

    // ── 16. The longest ─────────────────────────────────────────────────────────

    private static final class Longest extends Slide {
        private final Replay r;

        Longest(Replay r) {
            this.r = r;
        }

        private static String clock(long s) {
            return s >= 3600 ? String.format(java.util.Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60);
        }

        @Override void draw(Pen p) {
            Watch w = r.longest;
            float top = title(p, r.dated ? "Najdłuższy seans roku" : "Najdłuższy seans") + 16, wide = W - 48, high = wide * 9 / 16, in = Pen.out(Pen.window(t, 250, 700));
            p.c.save();
            p.c.translate(0, (1 - in) * 200);
            p.light(W / 2, top + high / 2, 260, Pen.RED, 0.5f * in);
            p.cover(Replay.cover(w.id), w.title, 24, top, 24 + wide, top + high, 24);
            p.glass(24, top, 24 + wide, top + high, 24, 0xFFFFFFFF, 0.25f, t);
            float q = Pen.inOut(Pen.window(t, 700, 2_400)) * Math.max(0, w.percent) / 100f, bar = top + high - 20;
            p.rect(40, bar - 3, 24 + wide - 16, bar + 3, 3, 0x66FFFFFF);
            p.rect(40, bar - 3, 40 + (wide - 32) * q, bar + 3, 3, Pen.RED);
            p.circle(40 + (wide - 32) * q, bar, 8, Pen.RED);
            p.c.restore();
            String full = clock(w.watched());
            float size = p.fit(full, W - 48, 120, true), y = top + high + 26 + size * 0.8f;
            p.figure(clock(Math.round(w.watched() * Pen.inOut(Pen.window(t, 700, 2_400)))), 24, y, size, Pen.window(t, 600, 300), -1);
            y = p.lines(w.title, 24, y + 22, W - 48, 21, Pen.INK, true, -1, 2, t, 1_500);
            p.lines(w.channel, 24, y + 2, W - 48, 16, Pen.SOFT, false, -1, 1, t, 1_700);
        }
    }

    // ── 17. The first of the year, under frost ──────────────────────────────────

    private static final class Scratch extends Slide {
        private final Replay r;
        private final List<float[]> marks = new ArrayList<>();
        private float rubbed;
        private float lastX, lastY;
        private float l, top, wide, high;

        Scratch(Replay r) {
            this.r = r;
        }

        @Override boolean task() {
            return true;
        }

        @Override String nudge() {
            return say("Zetrzyj palcem", "Naciskaj OK");
        }

        @Override void reset() {
            super.reset();
            marks.clear();
            rubbed = 0f;
        }

        @Override void draw(Pen p) {
            float y = title(p, done() ? "Od tego zaczął się Twój " + r.year : "Pamiętasz pierwszy film tego roku? Zetrzyj szron") + 16;
            l = 24;
            wide = W - 48;
            high = Math.min(wide * 0.86f, p.h * 0.4f);
            top = y;
            float in = Pen.back(Pen.window(t, 250, 700)), melt = done() ? 1f - Pen.out(Pen.window(since(), 0, 600)) : 1f;
            p.c.save();
            p.c.translate(0, (1 - in) * 240);
            p.light(W / 2, top + high / 2, 250, Pen.RED, 0.5f);
            p.cover(Replay.cover(r.first.id), r.first.title, l, top, l + wide, top + high, 30);
            if (melt > 0f) {
                int layer = p.c.saveLayerAlpha(l, top, l + wide, top + high, Math.round(255 * melt));
                p.fill.setColor(0xFF000000);
                p.fill.setShader(new android.graphics.LinearGradient(l, top, l + wide, top + high, new int[] {0xFFFF9A7A, 0xFFFF2B40, 0xFF8E0B1E}, null, android.graphics.Shader.TileMode.CLAMP));
                p.c.drawRoundRect(new android.graphics.RectF(l, top, l + wide, top + high), 30, 30, p.fill);
                p.fill.setShader(null);
                for (int i = 0; i < 9; i++) for (int k = 0; k < 7; k++) p.play(l + 28 + i * 40 + (k % 2) * 20, top + 30 + k * 48, 7, 0x26FFFFFF);
                p.line.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR));
                for (float[] m : marks) p.stroke(m[0], m[1], m[2], m[3], 50, 0xFF000000);
                p.line.setXfermode(null);
                p.c.restoreToCount(layer);
            }
            p.glass(l, top, l + wide, top + high, 30, 0xFFFFFFFF, 0.5f, t);
            if (marks.isEmpty() && !done()) p.figure("?", W / 2, top + high / 2 + 46, 130 + 6 * Pen.sin(t / 300f), 1f, 0);
            p.c.restore();
            p.burst(W / 2, top + high / 2, 300, since(), done() ? 60 : 1e9f, 40);
            if (done()) {
                y = p.lines(r.first.title, 24, top + high + 24, W - 48, 23, Pen.INK, true, -1, 3, since(), 300);
                y = p.lines(r.first.channel, 24, y + 2, W - 48, 17, Pen.SOFT, false, -1, 1, since(), 450);
                p.lines(Days.say(r.first.day), 24, y + 2, W - 48, 17, Pen.SOFT, false, -1, 1, since(), 550);
            }
        }

        @Override boolean touch(MotionEvent e, float x, float y) {
            if (done()) return false;
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                if (!inside(x, y, l, top, l + wide, top + high)) return false;
                lastX = x;
                lastY = y;
                return true;
            }
            if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                float far = (float) Math.hypot(x - lastX, y - lastY);
                if (far > 3f) {
                    marks.add(new float[] {lastX, lastY, x, y});
                    if (inside(x, y, l, top, l + wide, top + high)) rubbed += far;
                    lastX = x;
                    lastY = y;
                    if (marks.size() % 6 == 0) host.feel(0);
                    if (rubbed > wide * 3.6f) finish();
                }
            }
            return true;
        }

        @Override boolean key(int key) {
            if (done() || key != OK) return false;
            float y = top + high * (0.12f + 0.19f * (marks.size() / 2 % 5));
            marks.add(new float[] {l + 12, y, l + wide - 12, y + high * 0.1f});
            marks.add(new float[] {l + wide - 12, y + high * 0.1f, l + 12, y + high * 0.16f});
            if (marks.size() >= 10) finish();
            return true;
        }
    }

    // ── 18. Pairs ───────────────────────────────────────────────────────────────

    private static final class Pairs extends Slide implements Slide.Own {
        private final List<String> tiles = new ArrayList<>();
        private final float[] turned = new float[6];
        private final boolean[] found = new boolean[6];
        private int first = -1, second = -1;
        private float checkAt;
        private int moves;
        private float left, top, wide, high, last;

        Pairs(Replay r) {
            for (int i = 0; i < 3; i++) {
                String cover = r.covers.get(i * (r.covers.size() / 3));
                tiles.add(cover);
                tiles.add(cover);
            }
            java.util.Collections.shuffle(tiles, new Random(r.videos));
        }

        @Override boolean task() {
            return true;
        }

        @Override String nudge() {
            return say("Znajdź trzy pary", "Strzałki i OK");
        }

        @Override void reset() {
            super.reset();
            java.util.Arrays.fill(turned, 0f);
            java.util.Arrays.fill(found, false);
            first = second = -1;
            moves = 0;
            last = 0f;
        }

        @Override void draw(Pen p) {
            float dt = t - last;
            last = t;
            if (second >= 0 && t > checkAt) {
                if (tiles.get(first).equals(tiles.get(second))) {
                    found[first] = found[second] = true;
                    host.feel(1);
                }
                first = second = -1;
                boolean all = true;
                for (boolean f : found) all &= f;
                if (all) finish();
            }
            top = title(p, done() ? "Trzy pary w " + Replay.plural(moves, "ruchu", "ruchach", "ruchach") : "Znajdź pary wśród swoich filmów") + 14;
            float foot = foot(p) - 24, gap = 12;
            wide = (W - 48 - gap) / 2;
            high = Math.min((foot - top - gap * 2) / 3, wide * 1.02f);
            left = 24;
            for (int i = 0; i < 6; i++) {
                boolean up = found[i] || i == first || i == second || done();
                turned[i] = Math.max(0f, Math.min(1f, turned[i] + (up ? dt : -dt) / 320f));
                float x = left + (i % 2) * (wide + gap), y = top + (i / 2) * (high + gap), in = Pen.back(Pen.window(t, 200 + i * 80, 600));
                float turn = Pen.inOut(turned[i]), squeeze = Math.max(0.02f, Math.abs(1f - 2f * turn));
                p.c.save();
                p.c.translate(0, (1 - in) * 300);
                p.c.scale(squeeze, 1f + 0.05f * (1 - squeeze), x + wide / 2, y + high / 2);
                if (found[i]) p.light(x + wide / 2, y + high / 2, wide * 0.8f, Pen.RED, 0.45f);
                if (turn > 0.5f) p.cover(tiles.get(i), "", x, y, x + wide, y + high, 22);
                else p.play(x + wide / 2, y + high / 2, 15, Pen.RED);
                p.glass(x, y, x + wide, y + high, 22, found[i] ? 0xFFFF8A80 : 0xFFFFFFFF, turn > 0.5f ? 0.35f : 1f, t + i * 600);
                if (remote && !done() && cursor == i) p.focus(x, y, x + wide, y + high, 22);
                p.c.restore();
            }
            p.burst(W / 2, p.h * 0.5f, 320, since(), done() ? 60 : 1e9f, 50);
        }

        @Override boolean touch(MotionEvent e, float x, float y) {
            if (done()) return false;
            if (e.getActionMasked() != MotionEvent.ACTION_DOWN) return true;
            int col = (int) Math.floor((x - left) / (wide + 12)), row = (int) Math.floor((y - top) / (high + 12)), i = row * 2 + col;
            if (col < 0 || col > 1 || row < 0 || row > 2) return false;
            if (second >= 0 || found[i] || i == first) return true;
            host.feel(0);
            if (first < 0) first = i;
            else {
                second = i;
                moves++;
                checkAt = t + (tiles.get(first).equals(tiles.get(i)) ? 420 : 950);
            }
            return true;
        }

        private int cursor;

        @Override boolean key(int key) {
            if (done()) return false;
            if (key == LEFT || key == RIGHT) cursor ^= 1;
            else if (key == UP) cursor = Math.floorMod(cursor - 2, 6);
            else if (key == DOWN) cursor = (cursor + 2) % 6;
            else if (second < 0 && !found[cursor] && cursor != first) {
                if (first < 0) first = cursor;
                else {
                    second = cursor;
                    moves++;
                    checkAt = t + (tiles.get(first).equals(tiles.get(second)) ? 420 : 950);
                }
            }
            return true;
        }
    }

    // ── 19. Words of the titles ─────────────────────────────────────────────────

    private static final class Words extends Slide {
        private final Replay r;
        private int picked = -1;
        private final List<float[]> boxes = new ArrayList<>();

        Words(Replay r) {
            this.r = r;
        }

        @Override void draw(Pen p) {
            float top = title(p, "Słowa z tytułów, które klikasz") + 12, foot = foot(p) - 56;
            int most = r.words.get(0).getValue(), n = r.words.size();
            // Set in rows, the way tags are, each as large as it is common.
            List<List<Integer>> rows = new ArrayList<>();
            float[] sizes = new float[n];
            float x = 0, sum = 0;
            for (int i = 0; i < n; i++) {
                sizes[i] = 19 + 27 * (float) Math.sqrt(r.words.get(i).getValue() / (float) most);
                float wide = p.measure(r.words.get(i).getKey(), sizes[i], true) + 34;
                if (rows.isEmpty() || x + wide > W - 40) {
                    if (sum + sizes[i] * 1.85f > foot - top) {
                        n = i;
                        break;
                    }
                    rows.add(new ArrayList<>());
                    sum += sizes[i] * 1.85f;
                    x = 0;
                }
                rows.get(rows.size() - 1).add(i);
                x += wide + 8;
            }
            boxes.clear();
            float y = top + Math.max(0, (foot - top - sum) / 2);
            for (List<Integer> row : rows) {
                float all = -8, high = sizes[row.get(0)] * 1.85f - 9;
                for (int i : row) all += p.measure(r.words.get(i).getKey(), sizes[i], true) + 42;
                x = (W - all) / 2;
                for (int i : row) {
                    float wide = p.measure(r.words.get(i).getKey(), sizes[i], true) + 34, in = Pen.back(Pen.window(t, 250 + i * 90, 600));
                    float fx = Pen.sin(t / 1_000f + i * 1.9f) * 3, fy = Pen.cos(t / 1_250f + i * 1.3f) * 3;
                    if (in > 0.01f) {
                        p.c.save();
                        p.c.translate(fx, fy);
                        p.c.scale(in, in, x + wide / 2, y + high / 2);
                        if (i == picked) p.light(x + wide / 2, y + high / 2, wide * 0.8f, Pen.RED, 0.7f);
                        if (i == picked) p.red(x, y, x + wide, y + high, high / 2);
                        p.glass(x, y, x + wide, y + high, high / 2, i % 3 == 0 ? 0xFFFF8A80 : 0xFFFFFFFF, 1f, t + i * 400);
                        p.text(r.words.get(i).getKey(), x + wide / 2, y + high / 2 + sizes[i] * 0.34f, sizes[i], Pen.INK, true, 0);
                        p.c.restore();
                    }
                    boxes.add(new float[] {x, y, x + wide, y + high, i});
                    x += wide + 8;
                }
                y += high + 9;
            }
            Map.Entry<String, Integer> word = r.words.get(Math.max(0, picked));
            p.lines(picked < 0 ? say("Dotknij słowa", "Przechodź strzałkami") : "„" + word.getKey() + "” jest w tytule " + Replay.plural(word.getValue(), "filmu", "filmów", "filmów"), 24, foot + 14, W - 48, 18, picked < 0 ? Pen.SOFT : Pen.INK, picked >= 0, -1, 2, t, 1_400);
        }

        @Override boolean tapped(float x, float y) {
            for (float[] b : boxes) {
                if (inside(x, y, b[0], b[1], b[2], b[3])) {
                    picked = (int) b[4];
                    host.feel(1);
                    return true;
                }
            }
            return false;
        }

        @Override boolean key(int key) {
            if (key != LEFT && key != RIGHT || boxes.isEmpty()) return false;
            picked = Math.floorMod(picked + (key == LEFT ? -1 : 1), boxes.size());
            return true;
        }
    }

    // ── 20. To the end ──────────────────────────────────────────────────────────

    private static final class Finished extends Slide {
        private final Replay r;

        Finished(Replay r) {
            this.r = r;
        }

        @Override void draw(Pen p) {
            title(p, "Tyle filmów oglądasz do końca");
            float cx = W / 2, cy = p.h * 0.46f, r0 = 128, q = Pen.inOut(Pen.window(t, 500, 2_000)), part = r.finishedPercent / 100f * q;
            p.light(cx, cy, 250, Pen.RED, 0.45f);
            p.glass(cx - r0 - 22, cy - r0 - 22, cx + r0 + 22, cy + r0 + 22, r0 + 22, t);
            p.arc(cx, cy, r0, 24, 0, 360, 0x2EFFFFFF);
            p.arc(cx, cy, r0, 24, -90, Math.max(1, 360 * part), Pen.RED);
            float end = (float) Math.toRadians(-90 + 360 * part);
            p.light(cx + Pen.cos(end) * r0, cy + Pen.sin(end) * r0, 46, Pen.HOT, 0.9f);
            p.circle(cx + Pen.cos(end) * r0, cy + Pen.sin(end) * r0, 9, 0xFFFFFFFF);
            p.figure(Math.round(r.finishedPercent * q) + "%", cx, cy + 32, 92, Pen.window(t, 400, 300), 0);
            p.lines(r.finishedPercent >= 60 ? "Zaczynasz i kończysz. Twórcy Cię uwielbiają" : r.finishedPercent >= 30 ? "Połowa zabawy to wybieranie następnego" : "Życie jest za krótkie na słabe filmy", 24, cy + r0 + 54, W - 48, 25, Pen.INK, true, -1, 3, t, 2_300);
        }
    }

    // ── 21. An advert, of a kind ────────────────────────────────────────────────

    private static final class Advert extends Slide {
        private static final float WAIT = 3_000f;
        private final Replay r;
        private float button;

        Advert(Replay r) {
            this.r = r;
        }

        @Override boolean task() {
            return true;
        }

        @Override String nudge() {
            return say("Pomiń reklamę", "Naciśnij OK");
        }

        @Override void draw(Pen p) {
            float gone = done() ? Pen.inOut(Pen.window(since(), 0, 500)) : 0f, l = 24, top = p.h * 0.3f, foot = p.h * 0.62f;
            if (gone < 1f) {
                title(p, "Chwila przerwy na reklamę");
                p.c.save();
                p.c.translate(-gone * W * 1.2f, 0);
                p.glass(l, top, W - l, foot, 26, t);
                p.figure("REKLAMA", W / 2, (top + foot) / 2 + 20, p.fit("REKLAMA", W - 110, 70, true), 0.35f + 0.15f * Pen.sin(t / 300f), 0);
                p.rect(l + 16, foot - 22, W - l - 16, foot - 17, 2.5f, 0x40FFFFFF);
                p.rect(l + 16, foot - 22, l + 16 + (W - 2 * l - 32) * Pen.window(t, 0, 15_000), foot - 17, 2.5f, 0xFFFFC83D);
                button = foot + 56;
                boolean ready = t > WAIT;
                float half = 100, push = ready ? 1f + 0.03f * Pen.sin(t / 160f) : 1f;
                p.c.scale(push, push, W - 24 - half, button);
                if (ready) p.light(W - 24 - half, button, 130, Pen.RED, 0.6f);
                p.glass(W - 24 - half * 2, button - 28, W - 24, button + 28, 28, 0xFFFFFFFF, ready ? 1.8f : 0.8f, t);
                p.text(ready ? "Pomiń reklamę  ›" : "Pomiń za " + (int) Math.ceil((WAIT - t) / 1000f), W - 24 - half, button + 6, 18, Pen.INK, true, 0);
                p.c.restore();
            }
            if (done()) {
                float a = Pen.window(since(), 350, 300);
                long hours = Math.max(1, Math.round(r.films * 15 / 3600.0));
                p.figure(hours + " godz.", W / 2, p.h * 0.46f, p.fit(hours + " godz.", W - 48, 120, true), a, 0);
                float y = p.lines("Tyle trwałyby reklamy, gdyby przed każdym filmem była jedna, po 15 sekund", 24, p.h * 0.46f + 40, W - 48, 24, Pen.INK, true, -1, 4, since(), 500);
                p.lines("W FHTube jest cisza.", 24, y + 8, W - 48, 18, Pen.SOFT, false, -1, 1, since(), 900);
                p.burst(W / 2, p.h * 0.42f, 280, since(), 350, 60);
            }
        }

        @Override boolean touch(MotionEvent e, float x, float y) {
            if (done()) return false;
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                if (!inside(x, y, W - 230, button - 34, W - 18, button + 34)) return false;
                if (t > WAIT) finish();
                else host.feel(0);
            }
            return true;
        }

        @Override boolean key(int key) {
            if (done() || key != OK) return false;
            if (t > WAIT) finish();
            return true;
        }
    }

    // ── 22. What kind of viewer ─────────────────────────────────────────────────

    private static final class Card extends Slide {
        private final Replay r;
        private boolean backSide;
        private float turnedAt = -10_000f;
        private float cy, half, tall;

        Card(Replay r) {
            this.r = r;
        }

        @Override void draw(Pen p) {
            title(p, "Twoja karta widza");
            cy = p.h * 0.5f;
            tall = Math.min(p.h * 0.52f, 440);
            half = Math.min(tall * 0.36f, W / 2 - 34);
            String[] say = say();
            // Dealt face down, turned over once, and by a tap after that.
            float deal = Pen.inOut(Pen.window(t, 900, 700)), tap = Pen.inOut(Pen.window(t, turnedAt, 520));
            float angle = 180f * (1f - deal) + (turnedAt > 0f ? 180f * (1f - tap) : 0f);
            float squeeze = Pen.cos((float) Math.toRadians(angle)), in = Pen.out(Pen.window(t, 150, 700));
            boolean covered = deal < 0.5f, figures = !covered && (tap >= 0.5f || turnedAt < 0f ? backSide : !backSide);
            p.light(W / 2, cy, 270, Pen.RED, 0.6f);
            p.c.save();
            p.c.translate(0, (1 - in) * 500);
            p.c.rotate((1 - in) * -20 + Pen.sin(t / 1_100f) * 1.6f, W / 2, cy);
            p.c.scale(Math.max(0.03f, Math.abs(squeeze)), 1f, W / 2, cy);
            float l = W / 2 - half, top = cy - tall / 2, foot = cy + tall / 2;
            p.rect(l, top, W / 2 + half, foot, 34, 0xF21A0609);
            if (covered) {
                for (int i = 0; i < 5; i++) for (int k = 0; k < 7; k++) p.play(l + 34 + i * (half * 2 - 68) / 4, top + 40 + k * (tall - 80) / 6, 9, (i + k) % 2 == 0 ? Pen.RED : 0x40FFFFFF);
            } else if (!figures) {
                float iy = top + tall * 0.31f;
                for (int i = 0; i < 4; i++) p.arc(W / 2, iy, 44 + i * 17, 9 - i * 1.6f, t / (12f + i * 7f) * (i % 2 == 0 ? 1 : -1), 230 - i * 40, i % 2 == 0 ? Pen.RED : Pen.HOT);
                p.play(W / 2 + 2, iy, 17, 0xFFFFFFFF);
                p.figure(say[0], W / 2, top + tall * 0.69f, p.fit(say[0], half * 2 - 44, 58, true), 1f, 0);
                p.lines(say[1], W / 2, top + tall * 0.73f, half * 2 - 44, 17, Pen.INK, false, 0, 3, 99_999, 0);
            } else {
                String[][] facts = {{Replay.n(r.films), "filmów"}, {Replay.n(r.shorts), "Shortsów"}, {Replay.n(r.channels.size()), "kanałów"},
                        {r.finishedPercent >= 0 ? r.finishedPercent + "%" : Replay.n(r.minutes()), r.finishedPercent >= 0 ? "do końca" : "minut"}};
                for (int i = 0; i < 4; i++) {
                    float y = top + tall * (0.2f + 0.215f * i);
                    p.figure(facts[i][0], l + 26, y + 10, 46, 1f, -1);
                    p.text(facts[i][1], W / 2 + half - 26, y + 6, 18, Pen.SOFT, false, 1);
                }
            }
            p.glass(l, top, W / 2 + half, foot, 34, 0xFFFF8A80, 0.8f, t);
            p.c.restore();
            p.lines(say("Dotknij karty, żeby ją odwrócić", "OK odwraca kartę"), W / 2, cy + tall / 2 + 26, W - 48, 15, Pen.SOFT, false, 0, 1, t, 2_200);
        }

        private String[] say() {
            switch (r.type) {
                case SHORTS: return new String[] {"Sprinter", "Krótko, szybko i jeszcze jeden. Kciuk w formie olimpijskiej."};
                case FAN: return new String[] {"Wierny fan", "Masz swój kanał i nowy film oglądasz pierwszego dnia."};
                case FINISHER: return new String[] {"Finiszer", "Jak już coś włączasz, to do ostatniej sekundy."};
                case MARATHON: return new String[] {"Maratończyk", "Im dłuższy film, tym lepiej. Godzina to rozgrzewka."};
                case EXPLORER: return new String[] {"Odkrywca", "Ciągle nowe kanały. Algorytm ledwo nadąża."};
                default: return new String[] {"Mikser", "Trochę wszystkiego o każdej porze i zawsze coś ciekawego."};
            }
        }

        @Override boolean tapped(float x, float y) {
            if (t < 1_700 || Math.abs(x - W / 2) > half || Math.abs(y - cy) > tall / 2) return false;
            backSide = !backSide;
            turnedAt = t;
            host.feel(1);
            return true;
        }

        @Override boolean key(int key) {
            return key == OK && (tapped(W / 2, cy) || t < 1_700);
        }
    }

    // ── 23. What comes next ─────────────────────────────────────────────────────

    private static final class Oracle extends Slide {
        private static final String[] SAY = {"Film o 3 w nocy, którego nie planujesz", "Nowy ulubiony kanał do wiosny", "Poradnik, z którego naprawdę skorzystasz",
                "Serial na 40 odcinków w jeden weekend", "Stary hit wróci do polecanych", "Jeden Short za dużo. Codziennie", "Dokument, o którym opowiesz wszystkim",
                "Transmisja z drugiego końca świata", "Kanał z 200 widzami, który będzie wielki", "Film, przy którym wystygnie obiad"};
        private String said;
        private float askedAt = -10_000f;
        private float cy;

        @Override void draw(Pen p) {
            title(p, "Co polecimy Ci za rok? Zapytaj algorytm");
            float cx = W / 2, since = t - askedAt, wild = since < 1_100 ? 1f - since / 1_100f : 0f, in = Pen.back(Pen.window(t, 250, 900)), r0 = 138 * Math.max(0.01f, in);
            cy = p.h * 0.48f;
            p.c.save();
            p.c.translate(Pen.sin(since / 22f) * 9f * wild, 0);
            p.light(cx, cy, 300, Pen.RED, 0.55f + 0.3f * wild);
            p.circle(cx, cy, r0, 0xFF12040A);
            android.graphics.Path ball = new android.graphics.Path();
            ball.addCircle(cx, cy, r0, android.graphics.Path.Direction.CW);
            p.c.save();
            p.c.clipPath(ball);
            for (int i = 0; i < 6; i++) {
                float turn = t / (1_500f - i * 120f) + i * 1.05f + (since < 1_100 ? since / 90f : 0f);
                p.light(cx + Pen.cos(turn) * r0 * 0.5f, cy + Pen.sin(turn * 1.2f) * r0 * 0.5f, r0 * 0.8f, i % 3 == 0 ? Pen.HOT : i % 3 == 1 ? Pen.RED : 0xFF8A1056, 0.55f);
            }
            p.c.restore();
            p.glass(cx - r0, cy - r0, cx + r0, cy + r0, r0, 0xFFFFFFFF, 1f, t);
            p.c.save();
            p.c.rotate(-28, cx, cy);
            p.rect(cx - r0 * 0.34f, cy - r0 * 0.88f, cx + r0 * 0.34f, cy - r0 * 0.68f, r0 * 0.1f, 0x66FFFFFF);
            p.c.restore();
            if (said == null && p.still) said = SAY[0];
            if (said == null) p.figure("?", cx, cy + 42, 120, 0.95f, 0);
            else if (since > 1_100 || p.still) {
                List<String> lines = p.wrap(said, r0 * 1.5f, 24, true, 5);
                float y = cy - (lines.size() - 1) * 15 + 8;
                for (int i = 0; i < lines.size(); i++) {
                    float a = p.still ? 1f : Pen.out(Pen.window(since, 1_100 + i * 110, 400));
                    p.text(lines.get(i), cx, y + (1 - a) * 14, 24, Pen.alpha(0xFFFFFFFF, a), true, 0);
                    y += 30;
                }
            }
            p.c.restore();
            p.lines(say("Dotknij kuli, ile chcesz", "Naciskaj OK, ile chcesz"), cx, cy + 168, W - 48, 16, Pen.SOFT, false, 0, 1, t, 1_200);
        }

        @Override boolean tapped(float x, float y) {
            if (Math.hypot(x - W / 2, y - cy) > 145 || t - askedAt < 1_100) return false;
            String next;
            do next = SAY[(int) (Math.random() * SAY.length)]; while (next.equals(said));
            said = next;
            askedAt = t;
            host.feel(2);
            return true;
        }

        @Override boolean key(int key) {
            if (key != OK) return false;
            tapped(W / 2, cy);
            return true;
        }
    }

    // ── 24. All of it on one page ───────────────────────────────────────────────

    private static final class Summary extends Slide {
        private final Replay r;
        private float buttons;

        Summary(Replay r) {
            this.r = r;
        }

        @Override void draw(Pen p) {
            boolean picture = p.still;
            float y = p.top + 62, foot = picture ? p.h - 24 : p.h - p.bottom - 90;
            String year = r.dated ? String.valueOf(r.year) : "Replay";
            float size = p.fit(year, W - 48, Math.min(170, (foot - y) * 0.28f), true);
            p.figure(year, 24, y + size * 0.76f, size, Pen.out(Pen.window(t, 100, 500)), -1);
            y += size * 0.76f + 20;
            float cell = (W - 48 - 4 * 6) / 5f;
            for (int i = 0; i < 5 && i < r.channels.size(); i++) {
                Replay.Channel c = r.channels.get(i);
                float in = Pen.back(Pen.window(t, 350 + i * 70, 500)), x = 24 + i * (cell + 6);
                p.c.save();
                p.c.scale(Math.max(0.01f, in), Math.max(0.01f, in), x + cell / 2, y + cell / 2);
                p.cover(c.photo.isEmpty() ? c.cover : c.photo, c.name, x, y, x + cell, y + cell, 16);
                p.c.restore();
            }
            if (!r.channels.isEmpty()) y += cell + 16;
            float a = Pen.out(Pen.window(t, 600, 500)), half = (W - 48 - 12) / 2, box = Math.min(86, (foot - y) * 0.24f);
            String[][] facts = {{Replay.n(r.minutes()), "minut"}, {Replay.n(r.films), "filmów"}, {Replay.n(r.shorts), "Shortsów"}, {Replay.n(r.channels.size()), "kanałów"}};
            for (int i = 0; i < 4; i++) {
                float x = 24 + (i % 2) * (half + 12), top = y + (i / 2) * (box + 10), in = Pen.out(Pen.window(t, 500 + i * 90, 500));
                p.c.save();
                p.c.translate(0, (1 - in) * 60);
                p.glass(x, top, x + half, top + box, 22, i == 0 ? 0xFFFF8A80 : 0xFFFFFFFF, in, t + i * 700);
                p.text(facts[i][0], x + 16, top + box * 0.5f, p.fit(facts[i][0], half - 32, 32, true), Pen.alpha(Pen.INK, in), true, -1);
                p.text(facts[i][1], x + 16, top + box * 0.8f, 15, Pen.alpha(Pen.SOFT, in), false, -1);
                p.c.restore();
            }
            y += box * 2 + 34;
            p.text("Top kanały", 24, y, 15, Pen.alpha(Pen.HOT, a), true, -1);
            float row = Math.min(29, (foot - y - 4) / 5f);
            for (int i = 0; i < 5 && i < r.channels.size() && row > 14; i++) {
                float in = Pen.out(Pen.window(t, 800 + i * 80, 400));
                p.text(String.valueOf(i + 1), 24, y + row * (i + 1), 19, Pen.alpha(Pen.RED, in), true, -1);
                p.text(p.cut(r.channels.get(i).name, W - 84, 19, true), 46, y + row * (i + 1), 19, Pen.alpha(Pen.INK, in), true, -1);
            }
            if (picture) return;
            buttons = p.h - p.bottom - 44;
            float in = Pen.out(Pen.window(t, 1_100, 500));
            p.c.save();
            p.c.translate(0, (1 - in) * 90);
            if (remote) {
                p.red(24, buttons - 28, W - 24, buttons + 28, 28);
                p.text("OK: jeszcze raz    Wstecz: zamknij", W / 2, buttons + 6, 17, 0xFFFFFFFF, true, 0);
                p.c.restore();
                return;
            }
            p.red(24, buttons - 28, 24 + half, buttons + 28, 28);
            p.glass(24, buttons - 28, 24 + half, buttons + 28, 28, t);
            p.text("Udostępnij", 24 + half / 2, buttons + 6, 18, 0xFFFFFFFF, true, 0);
            p.glass(W - 24 - half, buttons - 28, W - 24, buttons + 28, 28, t + 900);
            p.text("Jeszcze raz", W - 24 - half / 2, buttons + 6, 18, 0xFFFFFFFF, true, 0);
            p.c.restore();
        }

        @Override boolean tapped(float x, float y) {
            if (Math.abs(y - buttons) > 32) return false;
            host.feel(1);
            if (x < W / 2) host.share();
            else host.again();
            return true;
        }

        @Override boolean key(int key) {
            if (key == OK) host.again();
            return key == OK;
        }
    }
}
