package com.newtube.mobile.ui.replay;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * One page of the web history (browse FEhistory, asked for in English): its videos under the days
 * they are listed by, and the token of the page after it. YouTube moves its renderers about, so
 * things are looked for by name wherever they are rather than by a fixed path.
 */
final class HistoryPage {
    final List<Watch> watches = new ArrayList<>();
    String next;
    /** The day of the last section, which the next page may go on with. */
    int lastDay;

    static HistoryPage parse(JSONObject json, int today, int carriedDay) {
        HistoryPage page = new HistoryPage();
        page.lastDay = carriedDay;
        JSONArray sections = null;
        JSONObject list = (JSONObject) find(json, "sectionListRenderer", JSONObject.class);
        if (list != null) sections = list.optJSONArray("contents");
        if (sections == null) sections = (JSONArray) find(json, "continuationItems", JSONArray.class);
        if (sections == null) return page;
        for (int i = 0; i < sections.length(); i++) {
            JSONObject element = sections.optJSONObject(i);
            if (element == null) continue;
            JSONObject section = element.optJSONObject("itemSectionRenderer");
            if (section != null) {
                int day = day(text(section.opt("header")), today);
                if (day >= 0) page.lastDay = day;
                page.collect(section.opt("contents"));
            } else if (!element.has("continuationItemRenderer")) {
                page.collect(element);
            }
            String token = token(element);
            if (token != null) page.next = token;
        }
        return page;
    }

    private void collect(Object value) {
        if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;
            for (int i = 0; i < array.length(); i++) collect(array.opt(i));
            return;
        }
        if (!(value instanceof JSONObject)) return;
        JSONObject object = (JSONObject) value;
        Watch watch = null;
        if (object.has("videoRenderer")) watch = video(object.optJSONObject("videoRenderer"));
        else if (object.has("lockupViewModel")) watch = lockup(object.optJSONObject("lockupViewModel"));
        else if (object.has("shortsLockupViewModel")) watch = shortVideo(object.optJSONObject("shortsLockupViewModel"));
        else if (object.has("reelItemRenderer")) watch = reel(object.optJSONObject("reelItemRenderer"));
        else {
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) collect(object.opt(keys.next()));
            return;
        }
        if (watch != null) watches.add(watch);
    }

    private Watch video(JSONObject video) {
        String id = video == null ? "" : video.optString("videoId");
        if (id.isEmpty()) return null;
        Object owner = video.has("ownerText") ? video.opt("ownerText")
                : video.has("longBylineText") ? video.opt("longBylineText") : video.opt("shortBylineText");
        int percent = number(find(video, "percentDurationWatched", Object.class), -1);
        return new Watch(id, or(text(video.opt("title"))), or(text(owner)), photo(video.opt("channelThumbnailSupportedRenderers")),
                seconds(text(video.opt("lengthText"))), percent, "SHORTS".equals(find(video, "style", String.class)), lastDay);
    }

    private Watch lockup(JSONObject lockup) {
        String id = lockup == null ? "" : lockup.optString("contentId");
        String type = lockup == null ? "" : lockup.optString("contentType");
        if (id.isEmpty() || !(type.isEmpty() || type.contains("VIDEO") || type.contains("SHORT"))) return null;
        JSONObject meta = (JSONObject) find(lockup, "lockupMetadataViewModel", JSONObject.class);
        String title = meta == null ? "" : or(text(meta.opt("title")));
        String channel = "";
        JSONArray rows = meta == null ? null : (JSONArray) find(meta, "metadataRows", JSONArray.class);
        if (rows != null && rows.length() > 0) channel = or(text(rows.opt(0)));
        // The length is the thumbnail badge that reads like a time.
        int seconds = 0;
        List<String> badges = new ArrayList<>();
        all(lockup.opt("contentImage"), "text", badges);
        for (String badge : badges) seconds = Math.max(seconds, seconds(badge));
        int percent = number(find(lockup.opt("contentImage"), "startPercent", Object.class), -1);
        return new Watch(id, title, channel, photo(meta == null ? null : meta.opt("image")), seconds, percent, type.contains("SHORT"), lastDay);
    }

    private Watch shortVideo(JSONObject item) {
        String id = item == null ? null : (String) find(item, "videoId", String.class);
        if (id == null || id.isEmpty()) return null;
        JSONObject overlay = item.optJSONObject("overlayMetadata");
        return new Watch(id, overlay == null ? "" : or(text(overlay.opt("primaryText"))), "", "", 0, -1, true, lastDay);
    }

    private Watch reel(JSONObject item) {
        String id = item == null ? "" : item.optString("videoId");
        return id.isEmpty() ? null : new Watch(id, or(text(item.opt("headline"))), "", "", 0, -1, true, lastDay);
    }

    // ── Reading ─────────────────────────────────────────────────────────────────

    private static final String[] MONTHS = {"jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec"};
    private static final String[] WEEKDAYS = {"monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"};

    /** The epoch day a section heading names: "Today", "Tuesday", "Dec 3", "Dec 3, 2025"; -1 for anything else. */
    static int day(String heading, int today) {
        if (heading == null) return -1;
        String text = heading.trim().toLowerCase(Locale.ROOT);
        if (text.equals("today")) return today;
        if (text.equals("yesterday")) return today - 1;
        for (int i = 0; i < 7; i++) {
            if (text.equals(WEEKDAYS[i])) {
                int back = Math.floorMod(Days.weekday(today) - i, 7);
                return today - (back == 0 ? 7 : back);
            }
        }
        String[] parts = text.replace(",", " ").replace(".", " ").trim().split("\\s+");
        if (parts.length < 2) return -1;
        for (int m = 1; m <= 12; m++) {
            boolean first = parts[0].startsWith(MONTHS[m - 1]);
            if (!first && !parts[1].startsWith(MONTHS[m - 1])) continue;
            int thisYear = Days.parts(today)[0];
            int day = number(first ? parts[1] : parts[0], 0);
            int year = parts.length > 2 ? number(parts[2], 0) : thisYear;
            if (year < 2005 || day < 1 || day > Days.length(year, m)) return -1;
            int found = Days.of(year, m, day);
            // Without a year it is the latest such day that has been.
            return parts.length < 3 && found > today ? Days.of(year - 1, m, day) : found;
        }
        return -1;
    }

    /** "1:02:33" in seconds, 0 for anything that isn't a time. */
    static int seconds(String text) {
        if (text == null || !text.trim().matches("\\d{1,3}(:\\d{2}){1,2}")) return 0;
        int sum = 0;
        for (String part : text.trim().split(":")) sum = sum * 60 + Integer.parseInt(part);
        return sum;
    }

    private static int number(Object value, int otherwise) {
        if (value instanceof Number) return ((Number) value).intValue();
        try {
            return value == null ? otherwise : Math.round(Float.parseFloat(value.toString().trim()));
        } catch (NumberFormatException e) {
            return otherwise;
        }
    }

    private static String or(String text) {
        return text == null ? "" : text;
    }

    /** The words in a text renderer of any of YouTube's shapes. */
    static String text(Object value) {
        if (value instanceof String) return (String) value;
        if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;
            for (int i = 0; i < array.length(); i++) {
                String found = text(array.opt(i));
                if (found != null && !found.isEmpty()) return found;
            }
            return null;
        }
        if (!(value instanceof JSONObject)) return null;
        JSONObject object = (JSONObject) value;
        if (object.opt("simpleText") instanceof String) return object.optString("simpleText");
        if (object.opt("content") instanceof String) return object.optString("content");
        JSONArray runs = object.optJSONArray("runs");
        if (runs != null) {
            StringBuilder joined = new StringBuilder();
            for (int i = 0; i < runs.length(); i++) {
                JSONObject run = runs.optJSONObject(i);
                if (run != null) joined.append(run.optString("text"));
            }
            return joined.toString();
        }
        for (String key : new String[] {"title", "text", "itemSectionHeaderRenderer", "metadataParts"}) {
            String found = object.has(key) ? text(object.opt(key)) : null;
            if (found != null && !found.isEmpty()) return found;
        }
        return null;
    }

    private static String photo(Object value) {
        Object url = find(value, "url", String.class);
        String text = url == null ? "" : (String) url;
        return text.startsWith("//") ? "https:" + text : text.startsWith("https://") ? text : "";
    }

    private static String token(JSONObject element) {
        Object command = find(element, "continuationCommand", JSONObject.class);
        String token = command == null ? "" : ((JSONObject) command).optString("token");
        return token.isEmpty() ? null : token;
    }

    private static Object find(Object value, String key, Class<?> type) {
        if (value instanceof JSONObject) {
            JSONObject object = (JSONObject) value;
            Object own = object.opt(key);
            if (type.isInstance(own)) return own;
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                Object found = find(object.opt(keys.next()), key, type);
                if (found != null) return found;
            }
        } else if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;
            for (int i = 0; i < array.length(); i++) {
                Object found = find(array.opt(i), key, type);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void all(Object value, String key, List<String> into) {
        if (value instanceof JSONObject) {
            JSONObject object = (JSONObject) value;
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                String name = keys.next();
                Object child = object.opt(name);
                if (name.equals(key) && child instanceof String) into.add((String) child);
                else all(child, key, into);
            }
        } else if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;
            for (int i = 0; i < array.length(); i++) all(array.opt(i), key, into);
        }
    }
}
