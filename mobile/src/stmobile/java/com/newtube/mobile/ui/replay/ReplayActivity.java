package com.newtube.mobile.ui.replay;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.newtube.mobile.ui.common.MobileActivity;
import com.newtube.mobile.ui.signin.MobileWebSignInActivity;
import com.newtube.mobile.ui.signin.WebSignInState;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** FHTUBE(replay): the year on YouTube, told full screen: it reads the history, then shows {@link StoryView}. */
public class ReplayActivity extends MobileActivity implements StoryView.Listener, Pen.Pictures {
    private static final String TAG = "Replay";
    /** Fewer than this is no year to tell of. */
    private static final int ENOUGH = 5;

    private final Map<String, Bitmap> mPictures = new HashMap<>();
    private final List<CustomTarget<Bitmap>> mTargets = new ArrayList<>();
    private Typeface mBold;
    private Typeface mMedium;
    private FrameLayout mRoot;
    private Wait mWait;
    private StoryView mStory;
    private Thread mReader;
    private volatile boolean mEnough;
    private boolean mSharing;
    private int mTop;
    private int mBottom;
    private int mYear;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mYear = ReplayButton.year();
        mBold = font(R.font.google_sans_bold);
        mMedium = font(R.font.google_sans_medium);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        mRoot = new FrameLayout(this);
        mRoot.setBackgroundColor(Color.BLACK);
        mWait = new Wait();
        mRoot.addView(mWait, -1, -1);
        setContentView(mRoot);
        ViewCompat.setOnApplyWindowInsetsListener(mRoot, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            mTop = bars.top;
            mBottom = bars.bottom;
            if (mStory != null) mStory.insets(mTop, mBottom);
            return insets;
        });
    }

    private Typeface font(int id) {
        try {
            return ResourcesCompat.getFont(this, id);
        } catch (RuntimeException e) {
            return Typeface.DEFAULT_BOLD;
        }
    }

    @Override protected boolean isBackStackScreen() { return false; }

    @Override protected boolean isStatusBarOverDarkContent() { return true; }

    @Override
    protected void onResume() {
        super.onResume();
        androidx.core.view.WindowInsetsControllerCompat bars =
                new androidx.core.view.WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView());
        bars.setSystemBarsBehavior(androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        bars.hide(WindowInsetsCompat.Type.statusBars());
        if (mStory != null) mStory.pause(false);
        else if (mReader == null) {
            // Back from the sign-in, or here for the first time.
            if (WebSignInState.isSignedIn(this)) read();
            else mWait.say(Wait.SIGN_IN);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mStory != null) mStory.pause(true);
    }

    private static Account account() {
        return MediaServiceManager.instance().getSelectedAccount();
    }

    private String firstName() {
        String name = WebSignInState.isSignedIn(this) ? WebSignInState.accountName(this) : null;
        if (name == null || name.isEmpty()) name = account() == null ? null : account().getName();
        name = name == null ? "" : name.trim().split("\\s+")[0];
        return name.contains("@") || name.length() > 16 ? "" : name;
    }

    private void read() {
        mEnough = false;
        mWait.say(Wait.READING);
        Thread reader = new Thread(() -> {
            Replay replay = null;
            int found = 0;
            try {
                List<Watch> watches = ReplayHistory.read(getApplicationContext(), mYear, (videos, reached) -> {
                    runOnUiThread(() -> mWait.at(videos, reached));
                    return !mEnough;
                });
                found = watches.size();
                if (found >= ENOUGH) replay = new Replay(mYear, firstName(), watches);
            } catch (InterruptedException e) {
                return;
            } catch (Exception e) {
                Log.w(TAG, "no history: " + e);
                found = -1;
            }
            Replay ready = replay;
            boolean failed = found < 0;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                mReader = null;
                if (ready != null) tell(ready);
                else mWait.say(failed ? Wait.FAILED : Wait.EMPTY);
            });
        }, "replay");
        mReader = reader;
        reader.start();
    }

    private void tell(Replay replay) {
        for (Replay.Channel c : replay.channels.subList(0, Math.min(12, replay.channels.size()))) get(c.photo.isEmpty() ? c.cover : c.photo);
        mStory = new StoryView(this, Slides.of(replay), mBold, mMedium, this, this);
        mStory.insets(mTop, mBottom);
        mStory.setAlpha(0f);
        mRoot.addView(mStory, -1, -1);
        mStory.animate().alpha(1f).setDuration(420).withEndAction(() -> mRoot.removeView(mWait));
    }

    // ── Pictures ────────────────────────────────────────────────────────────────

    @Override
    public Bitmap get(String url) {
        if (url == null || url.isEmpty()) return null;
        if (mPictures.containsKey(url)) return mPictures.get(url);
        mPictures.put(url, null);
        if (isDestroyed()) return null;
        CustomTarget<Bitmap> target = new CustomTarget<Bitmap>(480, 480) {
            @Override public void onResourceReady(@NonNull Bitmap bitmap, @Nullable Transition<? super Bitmap> transition) {
                mPictures.put(url, bitmap);
            }

            @Override public void onLoadCleared(@Nullable Drawable placeholder) {
                mPictures.put(url, null);
            }
        };
        mTargets.add(target);
        // Not a hardware one: the shared picture is drawn in memory.
        Glide.with(this).asBitmap().load(url).centerInside().disallowHardwareConfig().into(target);
        return null;
    }

    // ── The story's own ─────────────────────────────────────────────────────────

    @Override public void onPage(int page) { }

    @Override
    public void onFeel(View view, int strength) {
        if (!com.newtube.mobile.ui.common.Haptics.isOn(this)) return;
        view.performHapticFeedback(strength == 0 ? android.view.HapticFeedbackConstants.CLOCK_TICK
                : strength == 1 ? android.view.HapticFeedbackConstants.KEYBOARD_TAP : android.view.HapticFeedbackConstants.LONG_PRESS);
    }

    @Override
    public void onClose() {
        finish();
    }

    @Override
    public void onShare(int page) {
        if (mSharing) return;
        mSharing = true;
        Bitmap bitmap;
        try {
            bitmap = mStory.picture(page);
        } catch (OutOfMemoryError e) {
            mSharing = false;
            return;
        }
        new Thread(() -> {
            try {
                File file = new File(getCacheDir(), "replay.png");
                try (FileOutputStream out = new FileOutputStream(file)) {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
                }
                Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".update_provider", file);
                Intent send = new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                send.setClipData(android.content.ClipData.newRawUri(null, uri)); // the sheet's preview
                runOnUiThread(() -> {
                    if (!isFinishing()) startActivity(Intent.createChooser(send, "Replay " + mYear));
                });
            } catch (Exception e) {
                Log.w(TAG, "share failed: " + e);
            }
            runOnUiThread(() -> mSharing = false);
        }, "replay-share").start();
    }

    @Override
    protected void onDestroy() {
        mEnough = true;
        if (mReader != null) mReader.interrupt();
        for (CustomTarget<Bitmap> target : mTargets) Glide.with(getApplicationContext()).clear(target);
        super.onDestroy();
    }

    // ── Before the story ────────────────────────────────────────────────────────

    /** What is on the screen until there is a story: the reading, the sign-in, or why there is none. */
    private final class Wait extends View {
        static final int READING = 0, SIGN_IN = 1, EMPTY = 2, FAILED = 3;
        private final Pen pen = new Pen(mBold, mMedium, url -> null);
        private int state = READING;
        private int videos;
        private float shown;
        private int reached = -1;
        private long since = SystemClock.uptimeMillis();
        private float unit = 1f;

        Wait() {
            super(ReplayActivity.this);
            setContentDescription("Replay");
        }

        void say(int next) {
            state = next;
            videos = 0;
            shown = 0f;
            reached = -1;
            since = SystemClock.uptimeMillis();
            invalidate();
        }

        void at(int count, int day) {
            videos = count;
            reached = day;
        }

        private float first() {
            return pen.h - pen.bottom - 128f;
        }

        private float second() {
            return pen.h - pen.bottom - 60f;
        }

        private boolean hasSecond() {
            return state == SIGN_IN ? account() != null : state == READING ? videos >= 200 : state == FAILED && !WebSignInState.isSignedIn(ReplayActivity.this);
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            unit = Math.min(getWidth() / Pen.W, getHeight() / 700f);
            canvas.translate((getWidth() - Pen.W * unit) / 2f, 0);
            canvas.scale(unit, unit);
            pen.h = getHeight() / unit;
            pen.top = mTop / unit;
            pen.bottom = mBottom / unit;
            pen.c = canvas;
            float t = SystemClock.uptimeMillis() - since, cx = Pen.W / 2, cy = pen.h * 0.44f;
            pen.paper(t, 0, 0);
            float y = pen.top + 32f;
            pen.glass(Pen.W - 52, y - 18, Pen.W - 16, y + 18, 18, -1f);
            pen.stroke(Pen.W - 40, y - 6, Pen.W - 28, y + 6, 2.2f, Pen.INK);
            pen.stroke(Pen.W - 28, y - 6, Pen.W - 40, y + 6, 2.2f, Pen.INK);
            float part = 0f;
            if (state == READING && reached >= 0) {
                int[] now = Days.parts(Days.today());
                int last = now[0] == mYear ? Days.today() : Days.of(mYear, 12, 31);
                part = Math.max(0f, Math.min(1f, (last - reached) / (float) Math.max(1, last - Days.of(mYear, 1, 1))));
            }
            pen.light(cx, cy, 240, Pen.RED, 0.5f);
            pen.glass(cx - 104, cy - 104, cx + 104, cy + 104, 104, 0xFFFF8A80, 1.1f, t);
            if (state == READING) {
                shown += (videos - shown) * 0.08f;
                pen.arc(cx, cy, 118, 7, 0, 360, 0x26FFFFFF);
                if (part > 0f) pen.arc(cx, cy, 118, 7, -90, Math.max(2f, 360 * part), Pen.RED);
                pen.arc(cx, cy, 118, 7, t / 5f % 360f, 34, 0xFFFFFFFF);
                String count = Replay.n(Math.round(shown));
                if (videos == 0) pen.play(cx + 3, cy, 24 + 2 * Pen.sin(t / 240f), 0xFFFFFFFF);
                else pen.figure(count, cx, cy + 20, pen.fit(count, 170, 62, true), 1f, 0);
            } else {
                pen.play(cx + 4, cy, 30 + 2 * Pen.sin(t / 380f), 0xFFFFFFFF);
            }
            String title, body, one = null, two = null;
            switch (state) {
                case SIGN_IN:
                    title = "Replay " + mYear + " czeka";
                    body = "Zaloguj się do YouTube, a przejrzymy historię całego roku. Wszystko zostaje na tym telefonie.";
                    one = "Zaloguj się";
                    two = "Bez dat, z konta w aplikacji";
                    break;
                case EMPTY:
                    title = "Za mało historii";
                    body = "Na tym koncie prawie nie ma historii z tego roku. Może historia oglądania jest wyłączona?";
                    one = "Zamknij";
                    break;
                case FAILED:
                    title = "Nie udało się wczytać historii";
                    body = "Sprawdź internet i spróbuj jeszcze raz.";
                    one = "Spróbuj ponownie";
                    two = "Zaloguj się do YouTube";
                    break;
                default:
                    title = "Przewijamy Twój rok";
                    body = reached >= 0 ? "Jesteśmy już przy: " + Days.say(reached) : "To może chwilę potrwać. Następnym razem będzie szybciej.";
                    two = "Wystarczy, pokaż";
            }
            y = pen.lines(title, cx, cy + 142, Pen.W - 48, 28, Pen.INK, true, 0, 2, t, 100);
            pen.lines(body, cx, y + 6, Pen.W - 64, 17, Pen.SOFT, false, 0, 4, state == READING ? 9_999 : t, 250);
            if (one != null) {
                pen.red(40, first() - 28, Pen.W - 40, first() + 28, 28);
                pen.glass(40, first() - 28, Pen.W - 40, first() + 28, 28, t);
                pen.text(one, cx, first() + 6, 18, 0xFFFFFFFF, true, 0);
            }
            if (two != null && hasSecond()) {
                pen.glass(40, second() - 26, Pen.W - 40, second() + 26, 26, t + 1_200);
                pen.text(two, cx, second() + 6, 16, Pen.INK, true, 0);
            }
            if (isAttachedToWindow()) postInvalidateOnAnimation();
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() != MotionEvent.ACTION_UP) return true;
            float x = (e.getX() - (getWidth() - Pen.W * unit) / 2f) / unit, y = e.getY() / unit;
            performClick();
            if (x > Pen.W - 64 && y < pen.top + 60) finish();
            else if (x < 40 || x > Pen.W - 40) return true;
            else if (state != READING && Math.abs(y - first()) < 30) {
                if (state == SIGN_IN) startActivity(new Intent(ReplayActivity.this, MobileWebSignInActivity.class));
                else if (state == EMPTY) finish();
                else read();
            } else if (hasSecond() && Math.abs(y - second()) < 28) {
                if (state == SIGN_IN) read();
                else if (state == READING) mEnough = true;
                else startActivity(new Intent(ReplayActivity.this, MobileWebSignInActivity.class));
            }
            return true;
        }

        @Override
        public boolean performClick() {
            return super.performClick();
        }
    }
}
