package com.newtube.mobile.ui.replay;

/** One video from the account's history. */
final class Watch {
    final String id;
    final String title;
    final String channel;
    /** The channel's picture, or empty when the history row had none. */
    final String photo;
    final int seconds;
    /** How much of it was watched, or -1 when YouTube didn't say. */
    final int percent;
    final boolean isShort;
    /** Epoch day it was watched on, or -1 when the source gives no dates. */
    final int day;

    Watch(String id, String title, String channel, String photo, int seconds, int percent, boolean isShort, int day) {
        this.id = id;
        this.title = title;
        this.channel = channel;
        this.photo = photo;
        this.seconds = seconds;
        this.percent = percent;
        this.isShort = isShort;
        this.day = day;
    }

    /** Seconds spent on it, as far as the history tells: YouTube keeps how far, not how long. */
    int watched() {
        if (isShort) return SHORT_SECONDS;
        return Math.round(seconds * (percent < 0 ? 0.5f : percent / 100f));
    }

    boolean finished() {
        return !isShort && percent >= 90;
    }

    static final int SHORT_SECONDS = 30;
}
