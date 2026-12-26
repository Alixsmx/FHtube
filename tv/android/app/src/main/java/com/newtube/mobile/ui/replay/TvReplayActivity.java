package com.newtube.mobile.ui.replay;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;

import org.json.JSONArray;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * FHTUBE(replay): the story of the phone (../../replay) on a TV, told with the remote. The page (src/youtube/api/
 * replay.ts) reads the account's history and hands it over as rows [id, title, channel, seconds, percent, short].
 * YouTube tells a TV no dates, so it is the story of the history as a whole, without the pages about days.
 */
public final class TvReplayActivity extends Activity implements StoryView.Listener, Pen.Pictures {
    /** The history, as handed over in this process (too large for an Intent), and the viewer's name */
    private static volatile String handed;
    private static volatile String name = "";

    private final Map<String, Bitmap> pictures = new HashMap<>();
    private final ExecutorService loader = Executors.newFixedThreadPool(3);
    private StoryView story;

    /** Whether there is enough of a history to tell of. */
    public static boolean hand(String rows, String viewer) {
        List<Watch> watches = read(rows);
        handed = watches.size() >= 5 ? rows : null;
        name = viewer == null ? "" : viewer;
        return handed != null;
    }

    static List<Watch> read(String rows) {
        List<Watch> watches = new ArrayList<>();
        try {
            JSONArray all = new JSONArray(rows);
            for (int i = 0; i < all.length(); i++) {
                JSONArray r = all.getJSONArray(i);
                watches.add(new Watch(r.getString(0), r.optString(1), r.optString(2), "", r.optInt(3), r.optInt(4, -1), r.optInt(5) == 1, -1));
            }
        } catch (org.json.JSONException e) {
            watches.clear();
        }
        return watches;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String rows = handed;
        if (rows == null) { // Android ended the app behind it: the history went with it
            finish();
            return;
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Slide.remote = true;
        Replay replay = new Replay(Days.parts(Days.today())[0], name, read(rows));
        story = new StoryView(this, Slides.of(replay), Typeface.createFromAsset(getAssets(), "replay/bold.ttf"),
                Typeface.createFromAsset(getAssets(), "replay/medium.ttf"), this, this);
        setContentView(story);
        story.sides(replay.channels);
        for (Replay.Channel c : replay.channels.subList(0, Math.min(12, replay.channels.size()))) get(c.cover);
        fullScreen();
    }

    @SuppressWarnings("deprecation")
    private void fullScreen() {
        story.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int key = slideKey(e.getKeyCode());
        if (key < 0 || story == null) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_DOWN && (e.getRepeatCount() == 0 || key == Slide.LEFT || key == Slide.RIGHT)) story.key(key);
        return true;
    }

    static int slideKey(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT: return Slide.LEFT;
            case KeyEvent.KEYCODE_DPAD_UP: return Slide.UP;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return Slide.RIGHT;
            case KeyEvent.KEYCODE_DPAD_DOWN: return Slide.DOWN;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
            case KeyEvent.KEYCODE_SPACE:
                return Slide.OK;
            default: return -1;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (story != null) story.pause(false);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (story != null) story.pause(true);
    }

    @Override
    protected void onDestroy() {
        loader.shutdownNow();
        super.onDestroy();
    }

    @Override
    public Bitmap get(String url) {
        if (url == null || url.isEmpty()) return null;
        if (pictures.containsKey(url)) return pictures.get(url);
        pictures.put(url, null);
        if (loader.isShutdown()) return null;
        loader.execute(() -> {
            Bitmap bitmap = load(url);
            if (bitmap != null) runOnUiThread(() -> pictures.put(url, bitmap));
        });
        return null;
    }

    private static Bitmap load(String url) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(15_000);
            try (InputStream in = connection.getInputStream()) {
                return BitmapFactory.decodeStream(in);
            }
        } catch (java.io.IOException | RuntimeException e) {
            Log.i("Replay", "no picture: " + e);
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    @Override public void onShare(int page) { }

    @Override public void onClose() { finish(); }

    @Override public void onPage(int page) { }

    @Override public void onFeel(View view, int strength) { }
}
