package com.newtube.mobile.ui.replay;

import android.view.MotionEvent;

/** One page of the story. */
abstract class Slide {
    interface Host {
        /** 0 a tick, 1 a click, 2 a thud. */
        void feel(int strength);

        void share();

        void again();
    }

    /** A page whose task uses the arrow down itself: there is no way past it but doing it. */
    interface Own {
    }

    /** On a TV: no touch, the remote's arrows and OK (key). Set before the pages are made. */
    static boolean remote;
    static final int LEFT = 0, UP = 1, RIGHT = 2, DOWN = 3, OK = 4;

    Host host;
    /** Milliseconds since the page came up; stands still while it isn't the one shown. */
    float t;
    /** When its task was done, on the same clock; negative before. */
    float doneAt = -1f;
    int seed;

    /** Whether it has something to do before the story goes on. */
    boolean task() {
        return false;
    }

    /** What is said to someone who scrolls before doing it. */
    String nudge() {
        return "Najpierw zadanie";
    }

    final boolean done() {
        return doneAt >= 0f;
    }

    void finish() {
        if (!done()) {
            doneAt = t;
            host.feel(2);
        }
    }

    /** Time since the task was done, 0 until then. */
    float since() {
        return done() ? t - doneAt : 0f;
    }

    /** Back to how it was, for another telling. */
    void reset() {
        t = 0f;
        doneAt = -1f;
    }

    abstract void draw(Pen p);

    /** Takes the gesture by answering true to its ACTION_DOWN; a page that doesn't is scrolled. */
    boolean touch(MotionEvent e, float x, float y) {
        return false;
    }

    /** A tap that wasn't a scroll; false lets it turn the page. */
    boolean tapped(float x, float y) {
        return false;
    }

    /** A key of the remote; false lets it turn the page. While its task waits every key comes here. */
    boolean key(int key) {
        return false;
    }

    /** What to do, said for fingers or for the remote. */
    static String say(String touch, String keys) {
        return remote ? keys : touch;
    }

    // Shared bits of layout.
    static float head(Pen p) {
        return p.top + 66f;
    }

    static float foot(Pen p) {
        return p.h - p.bottom - 70f;
    }

    /** The line that opens a page. Returns where the page's own part may start. */
    float title(Pen p, String line) {
        return p.lines(line, 24f, head(p), Pen.W - 48f, 27f, Pen.INK, true, -1, 3, t, 60f) + 12f;
    }

    static boolean inside(float x, float y, float l, float t, float r, float b) {
        return x >= l && x <= r && y >= t && y <= b;
    }
}
