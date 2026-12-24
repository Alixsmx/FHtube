package com.newtube.mobile.ui.replay;

import android.content.Context;
import android.util.Log;

import com.liskovsoft.mediaserviceinterfaces.ContentService;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;
import com.liskovsoft.youtubeapi.web.WebSession;
import com.newtube.mobile.ui.signin.WebSignInState;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The year's history of the signed-in account, read page by page and kept on this phone, so the
 * next opening only asks for the days since. Nothing of it is sent anywhere.
 *
 * <p>The web history lists videos under their days. When the web sign-in isn't there, the TV
 * account's history is read instead: the same videos, but without dates, so the pages about days
 * have nothing to say and are left out.</p>
 *
 * <p>Blocking: for a worker thread.</p>
 */
final class ReplayHistory {
    private static final String TAG = "Replay";
    /** A page is about a hundred videos: enough for the heaviest years, and an end to a broken loop. */
    private static final int MAX_PAGES = 250;
    private static final int MAX_TV_PAGES = 60;
    private static final int MAX_FAILURES = 3;
    private static final long PAUSE_MS = 120;
    private static final long FRESH_MS = 3 * 60 * 60 * 1_000L;

    interface Progress {
        /** {@code reached}: the epoch day the reading has got back to, or -1. False stops the reading. */
        boolean at(int videos, int reached);
    }

    private ReplayHistory() {
    }

    static List<Watch> read(Context context, int year, Progress progress) throws Exception {
        if (WebSignInState.isSignedIn(context)) {
            try {
                List<Watch> watches = web(context, year, progress);
                if (!watches.isEmpty()) return watches;
            } catch (InterruptedException e) {
                throw e;
            } catch (Exception e) {
                Log.w(TAG, "web history: " + e.getMessage());
            }
        }
        return tv(progress);
    }

    private static List<Watch> web(Context context, int year, Progress progress) throws Exception {
        int slot = WebSignInState.selectedSlot(context);
        int today = Days.today();
        int start = Days.of(year, 1, 1);
        int end = Days.of(year, 12, 31);
        // The account's name is part of it: the slot of a signed-out account goes to the next one.
        File file = new File(context.getFilesDir(), "replay_" + year + "_" + slot + "_"
                + Integer.toHexString(WebSignInState.accountName(context).hashCode()) + ".json");
        List<Watch> kept = load(file);
        if (!kept.isEmpty() && System.currentTimeMillis() - file.lastModified() < FRESH_MS) return kept;
        // Everything since the last day kept is read again, that day included: it went on after the last reading.
        int upTo = start;
        for (Watch watch : kept) upTo = Math.max(upTo, watch.day);

        List<Watch> read = new ArrayList<>();
        JSONObject body = new JSONObject().put("browseId", "FEhistory");
        int day = today;
        int failures = 0;
        boolean whole = false;
        Set<String> tokens = new HashSet<>();
        for (int i = 0; i < MAX_PAGES; i++) {
            HistoryPage page;
            try {
                page = HistoryPage.parse(WebSession.postIn("en", "browse", body, slot), today, day);
                failures = 0;
            } catch (Exception e) {
                if (++failures >= MAX_FAILURES) {
                    if (read.isEmpty()) throw e;
                    break;
                }
                Thread.sleep(700L * failures);
                continue;
            }
            day = page.lastDay;
            read.addAll(page.watches);
            if (day < upTo || page.next == null || !tokens.add(page.next)) {
                whole = true;
                break;
            }
            if (!progress.at(read.size() + kept.size(), day)) break;
            body = new JSONObject().put("continuation", page.next);
            Thread.sleep(PAUSE_MS);
        }
        List<Watch> all = new ArrayList<>();
        for (Watch watch : read) if (watch.day >= upTo && watch.day <= end) all.add(watch);
        for (Watch watch : kept) if (watch.day < upTo) all.add(watch);
        // A reading that was cut short is shown, but not kept: the next one starts over.
        if (whole) save(file, all);
        return all;
    }

    private static List<Watch> tv(Progress progress) throws Exception {
        ContentService service = YouTubeServiceManager.instance().getContentService();
        List<Watch> all = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        MediaGroup group = service.getHistory();
        for (int i = 0; group != null && i < MAX_TV_PAGES; i++) {
            int before = seen.size();
            if (group.getMediaItems() != null) {
                for (MediaItem item : group.getMediaItems()) {
                    if (item.getVideoId() == null || !seen.add(item.getVideoId())) continue;
                    all.add(new Watch(item.getVideoId(), item.getTitle() == null ? "" : item.getTitle(),
                            item.getAuthor() == null ? "" : item.getAuthor(), "", (int) Math.max(0, item.getDurationMs() / 1000),
                            item.getPercentWatched() > 0 ? item.getPercentWatched() : -1, item.isShorts(), -1));
                }
            }
            if (seen.size() == before || group.getNextPageKey() == null || !progress.at(all.size(), -1)) break;
            Thread.sleep(PAUSE_MS);
            group = service.continueGroup(group);
        }
        return all;
    }

    // ── Kept on the phone ───────────────────────────────────────────────────────

    static void save(File file, List<Watch> watches) {
        JSONArray rows = new JSONArray();
        for (Watch w : watches) {
            rows.put(new JSONArray().put(w.id).put(w.title).put(w.channel).put(w.photo).put(w.seconds).put(w.percent)
                    .put(w.isShort ? 1 : 0).put(w.day));
        }
        File part = new File(file.getPath() + ".part");
        try (FileOutputStream out = new FileOutputStream(part)) {
            out.write(rows.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            Log.w(TAG, "not kept: " + e);
            return;
        }
        if (!part.renameTo(file)) Log.w(TAG, "not kept");
    }

    static List<Watch> load(File file) {
        List<Watch> watches = new ArrayList<>();
        if (!file.isFile()) return watches;
        try (InputStream in = new FileInputStream(file)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[16_384];
            for (int n; (n = in.read(buffer)) > 0; ) bytes.write(buffer, 0, n);
            JSONArray rows = new JSONArray(bytes.toString("UTF-8"));
            for (int i = 0; i < rows.length(); i++) {
                JSONArray r = rows.getJSONArray(i);
                watches.add(new Watch(r.getString(0), r.getString(1), r.getString(2), r.getString(3), r.getInt(4), r.getInt(5),
                        r.getInt(6) == 1, r.getInt(7)));
            }
        } catch (Exception e) {
            watches.clear(); // damaged: read again
        }
        return watches;
    }
}
