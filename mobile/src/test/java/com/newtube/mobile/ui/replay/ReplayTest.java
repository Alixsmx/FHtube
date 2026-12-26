package com.newtube.mobile.ui.replay;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.view.MotionEvent;

import androidx.core.content.res.ResourcesCompat;

import com.liskovsoft.smartyoutubetv2.tv.R;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The year's story: the history read, the figures worked out, every page drawn and every task done. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = android.app.Application.class, qualifiers = "w393dp-h852dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class ReplayTest {
    private static final int YEAR = 2026;
    private static final int TODAY = Days.of(2026, 12, 24);

    // ── The history ─────────────────────────────────────────────────────────────

    @Test
    public void daysMatchTheCalendar() {
        assertEquals(0, Days.of(1970, 1, 1));
        for (int day = -1_000; day < 40_000; day += 7) {
            java.time.LocalDate date = java.time.LocalDate.ofEpochDay(day);
            int[] parts = Days.parts(day);
            assertEquals(date, java.time.LocalDate.of(parts[0], parts[1], parts[2]));
            assertEquals(day, Days.of(parts[0], parts[1], parts[2]));
            assertEquals(date.getDayOfWeek().getValue() - 1, Days.weekday(day));
        }
        assertEquals(29, Days.length(2028, 2));
    }

    @Test
    public void headingsNameTheirDay() {
        assertEquals(TODAY, HistoryPage.day("Today", TODAY));
        assertEquals(TODAY - 1, HistoryPage.day("Yesterday", TODAY));
        assertEquals(Days.of(2026, 12, 21), HistoryPage.day("Monday", TODAY)); // the 24th is a Thursday
        assertEquals(TODAY - 7, HistoryPage.day("Thursday", TODAY));
        assertEquals(Days.of(2026, 12, 3), HistoryPage.day("Dec 3", TODAY));
        assertEquals(Days.of(2025, 12, 30), HistoryPage.day("Dec 30", TODAY));
        assertEquals(Days.of(2025, 5, 7), HistoryPage.day("May 7, 2025", TODAY));
        assertEquals(Days.of(2026, 9, 14), HistoryPage.day("14 Sept", TODAY));
        assertEquals(-1, HistoryPage.day("Watch history", TODAY));
        assertEquals(-1, HistoryPage.day("Feb 31", TODAY));
        assertEquals(-1, HistoryPage.day(null, TODAY));
        assertEquals(3_723, HistoryPage.seconds("1:02:03"));
        assertEquals(0, HistoryPage.seconds("LIVE"));
    }

    private static final String VIDEO = "{\"videoRenderer\":{\"videoId\":\"%s\",\"title\":{\"runs\":[{\"text\":\"Jak zbudować dom\"}]},"
            + "\"longBylineText\":{\"runs\":[{\"text\":\"Budowlaniec\"}]},\"lengthText\":{\"simpleText\":\"10:00\"},"
            + "\"channelThumbnailSupportedRenderers\":{\"channelThumbnailWithLinkRenderer\":{\"thumbnail\":{\"thumbnails\":[{\"url\":\"//yt3.ggpht.com/a\"}]}}},"
            + "\"thumbnailOverlays\":[{\"thumbnailOverlayResumePlaybackRenderer\":{\"percentDurationWatched\":40}}]}}";
    private static final String LOCKUP = "{\"lockupViewModel\":{\"contentId\":\"lock1\",\"contentType\":\"LOCKUP_CONTENT_TYPE_VIDEO\","
            + "\"contentImage\":{\"thumbnailViewModel\":{\"overlays\":[{\"thumbnailBottomOverlayViewModel\":{\"progressBar\":{\"thumbnailOverlayProgressBarViewModel\":{\"startPercent\":95}},"
            + "\"badges\":[{\"thumbnailBadgeViewModel\":{\"text\":\"1:00:00\"}}]}}]}},"
            + "\"metadata\":{\"lockupMetadataViewModel\":{\"title\":{\"content\":\"Długi dokument\"},\"metadata\":{\"contentMetadataViewModel\":{\"metadataRows\":["
            + "{\"metadataParts\":[{\"text\":{\"content\":\"Kanał Dok\"}},{\"text\":{\"content\":\"2M views\"}}]}]}}}}}}";
    private static final String SHORT = "{\"reelShelfRenderer\":{\"title\":{\"runs\":[{\"text\":\"Shorts\"}]},\"items\":[{\"shortsLockupViewModel\":{\"entityId\":\"e\","
            + "\"onTap\":{\"innertubeCommand\":{\"reelWatchEndpoint\":{\"videoId\":\"short1\"}}},\"overlayMetadata\":{\"primaryText\":{\"content\":\"Kot\"}}}}]}}";

    private static String section(String heading, String contents) {
        return "{\"itemSectionRenderer\":{\"header\":{\"itemSectionHeaderRenderer\":{\"title\":{\"runs\":[{\"text\":\"" + heading + "\"}]}}},\"contents\":[" + contents + "]}}";
    }

    @Test
    public void aPageOfHistoryIsRead() throws Exception {
        String more = "{\"continuationItemRenderer\":{\"continuationEndpoint\":{\"continuationCommand\":{\"token\":\"NEXT\"}}}}";
        HistoryPage page = HistoryPage.parse(new JSONObject("{\"contents\":{\"sectionListRenderer\":{\"contents\":["
                + section("Today", String.format(VIDEO, "v1") + "," + LOCKUP) + "," + section("Dec 3", SHORT) + "," + more + "]}}}"), TODAY, TODAY);
        assertEquals(3, page.watches.size());
        assertEquals("NEXT", page.next);
        Watch video = page.watches.get(0), lockup = page.watches.get(1), brief = page.watches.get(2);
        assertEquals("Jak zbudować dom", video.title);
        assertEquals("Budowlaniec", video.channel);
        assertEquals("https://yt3.ggpht.com/a", video.photo);
        assertEquals(240, video.watched());
        assertEquals(TODAY, video.day);
        assertEquals("Długi dokument", lockup.title);
        assertEquals("Kanał Dok", lockup.channel);
        assertEquals(3_420, lockup.watched());
        assertTrue(lockup.finished());
        assertEquals("short1", brief.id);
        assertTrue(brief.isShort);
        assertEquals(Days.of(2026, 12, 3), brief.day);

        // The next page goes on with the day the last one stopped at, and is the last.
        HistoryPage next = HistoryPage.parse(new JSONObject("{\"onResponseReceivedActions\":[{\"appendContinuationItemsAction\":{\"continuationItems\":["
                + String.format(VIDEO, "v2") + "," + section("Jan 2", String.format(VIDEO, "v3")) + "]}}]}"), TODAY, page.lastDay);
        assertEquals(2, next.watches.size());
        assertEquals(Days.of(2026, 12, 3), next.watches.get(0).day);
        assertEquals(Days.of(2026, 1, 2), next.watches.get(1).day);
        assertNull(next.next);
        assertTrue(HistoryPage.parse(new JSONObject("{}"), TODAY, TODAY).watches.isEmpty());
    }

    @Test
    public void theReadHistoryIsKept() throws Exception {
        File file = File.createTempFile("replay", ".json");
        List<Watch> all = history(50);
        ReplayHistory.save(file, all);
        List<Watch> back = ReplayHistory.load(file);
        assertEquals(50, back.size());
        assertEquals(all.get(7).title, back.get(7).title);
        assertEquals(all.get(7).day, back.get(7).day);
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write('[');
        }
        assertTrue(ReplayHistory.load(file).isEmpty());
    }

    // ── The figures ─────────────────────────────────────────────────────────────

    private static final String[] CHANNELS = {"Kuchnia Bez Granic", "Dokumenty o Kosmosie", "Gramy Razem", "Szachy Codziennie", "Rower i Góry",
            "Historia w Pigułce", "Muzyka na Żywo", "Majsterkowicz", "Języki Świata", "Stare Kino", "Bieganie 365", "Ogród Babci", "Fizyka po Godzinach"};
    private static final String[] TITLES = {"Najlepszy przepis na chleb w domu", "Czarna dziura i kosmos bez tajemnic", "Gramy w szachy z mistrzem",
            "Wyprawa rowerem przez góry", "Historia miasta w dziesięć minut", "Koncert na żywo w kuchni", "Budujemy stół z drewna", "Góry zimą, przepis na przetrwanie"};

    private static List<Watch> history(int count) {
        Random random = new Random(7);
        List<Watch> all = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            // From the newest back to 1 January, as YouTube lists them.
            int day = TODAY - (int) ((TODAY - Days.of(YEAR, 1, 1)) * (long) i / Math.max(1, count - 1));
            int which = (int) Math.min(CHANNELS.length - 1, Math.abs(random.nextGaussian()) * 5);
            boolean brief = random.nextInt(10) < 4;
            all.add(new Watch("id" + random.nextInt(count), TITLES[random.nextInt(TITLES.length)], brief ? "" : CHANNELS[which], "",
                    brief ? 0 : 200 + random.nextInt(2_400), brief ? -1 : random.nextInt(3) == 0 ? 100 : random.nextInt(100), brief, day));
        }
        return all;
    }

    @Test
    public void figuresAddUp() {
        List<Watch> all = new ArrayList<>();
        all.add(new Watch("a", "Jeden", "A", "", 600, 100, false, Days.of(YEAR, 3, 3)));
        all.add(new Watch("a", "Jeden", "A", "", 600, 50, false, Days.of(YEAR, 3, 2)));
        all.add(new Watch("s", "Krótki", "", "", 0, -1, true, Days.of(YEAR, 3, 2)));
        all.add(new Watch("b", "Dwa", "B", "", 100, 100, false, Days.of(YEAR, 1, 1)));
        Replay r = new Replay(YEAR, "Ola", all);
        assertEquals(600 + 300 + Watch.SHORT_SECONDS + 100, r.seconds);
        assertEquals(1, r.shorts);
        assertEquals("A", r.channels.get(0).name);
        assertEquals(2, r.repeat.times);
        assertEquals("b", r.first.id);
        assertEquals(2, r.streak);
        assertEquals(Days.of(YEAR, 3, 2), r.bestDay);
        assertEquals("1 film", Replay.plural(1, "film", "filmy", "filmów"));
        assertEquals("22 filmy", Replay.plural(22, "film", "filmy", "filmów"));
        assertEquals("112 filmów", Replay.plural(112, "film", "filmy", "filmów"));
    }

    // ── The pages ───────────────────────────────────────────────────────────────

    private StoryView story(List<Slide> slides, int[] shared) {
        android.content.Context context = RuntimeEnvironment.getApplication();
        StoryView view = new StoryView(context, slides, ResourcesCompat.getFont(context, R.font.google_sans_bold),
                ResourcesCompat.getFont(context, R.font.google_sans_medium), ReplayTest::picture, new StoryView.Listener() {
            @Override public void onShare(int page) { shared[0]++; }

            @Override public void onClose() { shared[1]++; }

            @Override public void onPage(int page) { }

            @Override public void onFeel(android.view.View v, int strength) { }
        });
        view.measure(View(786), View(1704));
        view.layout(0, 0, 786, 1704);
        view.insets(60, 48);
        return view;
    }

    private static int View(int size) {
        return android.view.View.MeasureSpec.makeMeasureSpec(size, android.view.View.MeasureSpec.EXACTLY);
    }

    /** Made up pictures, from a folder when previews are asked for. */
    private static Bitmap picture(String url) {
        String dir = System.getenv("REPLAY_PICTURES");
        if (dir == null) return null;
        File[] files = new File(dir).listFiles((d, name) -> name.endsWith(".jpg") || name.endsWith(".png"));
        if (files == null || files.length == 0) return null;
        java.util.Arrays.sort(files);
        return CACHE.computeIfAbsent(files[Math.floorMod(url.hashCode(), files.length)].getPath(), BitmapFactory::decodeFile);
    }

    private static final java.util.Map<String, Bitmap> CACHE = new java.util.HashMap<>();

    @Test
    public void everyPageDrawsAtEveryMoment() throws Exception {
        List<Slide> slides = Slides.of(new Replay(YEAR, "Ola", history(2_600)));
        assertEquals("a full year has every page", 24, slides.size());
        StoryView view = story(slides, new int[2]);
        String out = System.getenv("REPLAY_OUT"), only = System.getenv("REPLAY_ONLY");
        for (int i = 0; i < slides.size(); i++) {
            boolean task = slides.get(i).task();
            for (int moment = 0; moment < (task ? 4 : 3); moment++) {
                float at = moment == 0 ? 0f : moment == 1 ? 900f : 6_000f;
                boolean done = moment == 3;
                Bitmap bitmap = Bitmap.createBitmap(786, 1704, Bitmap.Config.ARGB_8888);
                slides.get(i).reset();
                view.show(i, done ? 12_000f : at, done ? 8_000f : -1f);
                view.draw(new Canvas(bitmap));
                boolean wanted = only == null || ("," + only + ",").contains("," + (i + 1) + ",");
                if (out != null && moment >= 2 && wanted) save(bitmap, new File(out, String.format("%02d%s.png", i + 1, done ? "b" : "a")));
                bitmap.recycle();
            }
            slides.get(i).reset();
        }
        if (out != null) {
            Bitmap bitmap = Bitmap.createBitmap(786, 1704, Bitmap.Config.ARGB_8888);
            view.show(1, 6_000f, -1f);
            view.show(0, 6_000f, 2_000f);
            view.at(0.45f);
            view.draw(new Canvas(bitmap));
            save(bitmap, new File(out, "przejscie.png"));
            view.show(23, 6_000f, -1f);
            save(view.picture(23), new File(out, "udostepnij.png"));
        }
    }

    private static void save(Bitmap bitmap, File file) throws Exception {
        try (FileOutputStream stream = new FileOutputStream(file)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        }
    }

    @Test
    public void aThinHistoryStillMakesAStory() {
        for (int count : new int[] {5, 12, 60}) {
            List<Watch> undated = new ArrayList<>();
            for (Watch w : history(count)) undated.add(new Watch(w.id, w.title, w.channel, "", w.seconds, w.percent, w.isShort, -1));
            for (List<Watch> all : List.of(history(count), undated)) {
                List<Slide> slides = Slides.of(new Replay(YEAR, "", all));
                StoryView view = story(slides, new int[2]);
                for (int i = 0; i < slides.size(); i++) {
                    Bitmap bitmap = Bitmap.createBitmap(786, 1704, Bitmap.Config.ARGB_8888);
                    view.show(i, 6_000f, slides.get(i).task() ? 2_000f : -1f);
                    view.draw(new Canvas(bitmap));
                    bitmap.recycle();
                }
            }
        }
    }

    // ── Playing it ──────────────────────────────────────────────────────────────

    private StoryView playing;
    private Bitmap screen;

    private void run(int ms) {
        for (int done = 0; done < ms; done += 24) {
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(24));
            Canvas canvas = new Canvas(screen);
            canvas.scale(0.1f, 0.1f);
            playing.draw(canvas);
        }
    }

    private void finger(int action, float x, float y) {
        long now = android.os.SystemClock.uptimeMillis();
        MotionEvent e = MotionEvent.obtain(now, now, action, x * 2, y * 2, 0);
        playing.dispatchTouchEvent(e);
        e.recycle();
    }

    private void tap(float x, float y) {
        finger(MotionEvent.ACTION_DOWN, x, y);
        run(48);
        finger(MotionEvent.ACTION_UP, x, y);
        run(48);
    }

    private void drag(float x1, float y1, float x2, float y2) {
        finger(MotionEvent.ACTION_DOWN, x1, y1);
        for (int i = 1; i <= 12; i++) {
            run(16);
            finger(MotionEvent.ACTION_MOVE, x1 + (x2 - x1) * i / 12f, y1 + (y2 - y1) * i / 12f);
        }
        finger(MotionEvent.ACTION_UP, x2, y2);
        run(32);
    }

    /** The flick that turns a page, begun low on the page where no task takes it. */
    private void onward() {
        drag(40, 800, 40, 300);
        run(900);
    }

    @Test
    public void theStoryIsPlayedFromStartToEnd() {
        List<Slide> slides = Slides.of(new Replay(YEAR, "Ola", history(2_600)));
        int[] shared = new int[2];
        playing = story(slides, shared);
        screen = Bitmap.createBitmap(79, 171, Bitmap.Config.ARGB_8888);
        run(900);
        for (int i = 0; i < slides.size() - 1; i++) {
            Slide slide = slides.get(i);
            String name = slide.getClass().getSimpleName();
            assertEquals(name, i, playing.page());
            if (slide.task()) {
                onward();
                assertEquals(name + " holds until its task is done", i, playing.page());
                solve(name);
                assertTrue(name + " can be done", slide.done());
                if (slide.since() < 500) {
                    onward();
                    assertEquals(name + " shows its answer first", i, playing.page());
                }
                run(1_700);
            } else run(800);
            onward();
        }
        assertEquals(slides.size() - 1, playing.page());
        run(1_500);
        tap(100, 852 - 24 - 44);
        assertEquals("shared", 1, shared[0]);
        tap(300, 852 - 24 - 44);
        run(1_600);
        assertEquals("told again from the start", 0, playing.page());
        assertFalse(slides.get(0).done());
        tap(393 - 34, 30 + 32);
        assertEquals("closed", 1, shared[1]);
    }

    /** The TV app's telling: no dates, a wide screen, and nothing but the remote's arrows and OK. */
    @Test
    public void aRemoteTellsItToTheEnd() throws Exception {
        List<Watch> undated = new ArrayList<>();
        for (Watch w : history(1_500)) undated.add(new Watch(w.id, w.title, w.channel, "", w.seconds, w.percent, w.isShort, -1));
        Slide.remote = true;
        try {
            List<Slide> slides = Slides.of(new Replay(YEAR, "Ola", undated));
            playing = story(slides, new int[2]);
            playing.sides(new Replay(YEAR, "Ola", undated).channels);
            playing.layout(0, 0, 1920, 1080);
            playing.insets(0, 0);
            screen = Bitmap.createBitmap(192, 108, Bitmap.Config.ARGB_8888);
            String out = System.getenv("REPLAY_OUT");
            for (int i = 0; i < slides.size() - 1; i++) {
                String name = slides.get(i).getClass().getSimpleName();
                run(900);
                assertEquals(name, i, playing.page());
                if (slides.get(i).task()) {
                    for (int k = 0; k < 60 && !slides.get(i).done(); k++) {
                        // Every pair of tiles in turn, for Pairs; the others need no more than OK.
                        if (name.equals("Pairs") && k % 2 == 1) playing.key(k % 4 == 1 ? Slide.RIGHT : Slide.DOWN);
                        else if (name.equals("Pairs") && k % 6 == 4) playing.key(Slide.LEFT);
                        playing.key(Slide.OK);
                        run(name.equals("Duel") || name.equals("Pairs") ? 1_100 : name.equals("Advert") ? 3_200 : name.equals("Start") ? 1_300 : 300);
                    }
                    assertTrue(name + " can be done with the remote", slides.get(i).done());
                    run(1_700);
                }
                if (out != null) {
                    run(3_000);
                    Bitmap shot = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888);
                    playing.draw(new Canvas(shot));
                    save(shot, new File(out, String.format("tv%02d.png", i + 1)));
                }
                playing.key(Slide.DOWN);
                run(900);
            }
            assertEquals(slides.size() - 1, playing.page());
            playing.key(Slide.UP);
            run(900);
            assertEquals("and back", slides.size() - 2, playing.page());
        } finally {
            Slide.remote = false;
        }
    }

    private void solve(String name) {
        float middle = 852 * 0.52f;
        switch (name) {
            case "Start":
                finger(MotionEvent.ACTION_DOWN, 196, middle);
                run(1_300);
                finger(MotionEvent.ACTION_UP, 196, middle);
                break;
            case "Guess":
                run(500);
                float bar = 852 * 0.45f + 78;
                drag(130, bar, 300, bar);
                tap(196, bar + 92);
                break;
            case "Flick":
                for (int i = 0; i < 5; i++) {
                    drag(196, 520, 196, 380);
                    run(300);
                }
                break;
            case "Bell":
                for (int i = 0; i < 3; i++) tap(196, 852 * 0.46f);
                break;
            case "Duel":
                for (int i = 0; i < 3; i++) {
                    run(300);
                    tap(196, 300);
                    run(1_600);
                }
                break;
            case "Scratch":
                for (int i = 0; i < 8; i++) drag(40, 270 + i * 30, 350, 290 + i * 30);
                break;
            case "Pairs":
                for (int a = 0; a < 6; a++) {
                    for (int b = a + 1; b < 6 && !playing.slide().done(); b++) {
                        for (int tile : new int[] {a, b}) tap(tile % 2 == 0 ? 100 : 290, 260 + tile / 2 * 160);
                        run(1_100);
                    }
                }
                break;
            case "Advert":
                run(3_100);
                tap(300, 852 * 0.62f + 56);
                break;
            default:
                throw new AssertionError("no way to do " + name);
        }
    }

    @Test
    public void nobodyIsKept() {
        List<Slide> slides = Slides.of(new Replay(YEAR, "Ola", history(300)));
        playing = story(slides, new int[2]);
        screen = Bitmap.createBitmap(79, 171, Bitmap.Config.ARGB_8888);
        run(8_300);
        tap(196, 852 - 24 - 32);
        run(900);
        assertEquals("past the task after a while", 1, playing.page());
        assertNotNull(slides.get(1));
    }
}
