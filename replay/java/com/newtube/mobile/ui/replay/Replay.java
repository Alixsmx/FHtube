package com.newtube.mobile.ui.replay;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Everything the story tells, worked out once from the year's history. */
final class Replay {
    static final class Channel {
        final String name;
        String photo = "";
        /** A video of theirs, whose picture stands in for a missing one. */
        String cover = "";
        int videos;
        long seconds;

        Channel(String name) {
            this.name = name;
        }
    }

    static final class Repeat {
        final Watch watch;
        int times;

        Repeat(Watch watch) {
            this.watch = watch;
        }
    }

    enum Type { SHORTS, FAN, FINISHER, MARATHON, EXPLORER, MIXER }

    final int year;
    final String name;
    /** Whether the history came with days. Without them the pages about time are left out. */
    final boolean dated;
    final int videos;
    final int shorts;
    final int films;
    final long seconds;
    final List<Channel> channels = new ArrayList<>();
    /** Videos per day of the year, from 1 January. */
    final int[] perDay;
    final int[] perMonth = new int[12];
    final int[] perWeekday = new int[7];
    int bestDay = -1;
    int bestDayVideos;
    final List<Watch> bestDayWatches = new ArrayList<>();
    int streak;
    int streakFrom;
    final Repeat repeat;
    final Watch longest;
    final Watch first;
    final int finishedPercent;
    final List<Map.Entry<String, Integer>> words;
    final List<String> covers = new ArrayList<>();
    final List<String> shortCovers = new ArrayList<>();
    /** Pairs of channels to choose between, the one watched more in either place. */
    final List<Channel[]> duels = new ArrayList<>();
    final Type type;

    Replay(int year, String name, List<Watch> watches) {
        this.year = year;
        this.name = name;
        int start = Days.of(year, 1, 1);
        perDay = new int[Days.of(year + 1, 1, 1) - start];
        Map<String, Channel> byName = new HashMap<>();
        Map<String, Repeat> byId = new HashMap<>();
        int shortCount = 0, finished = 0, told = 0;
        long sum = 0;
        boolean anyDay = false;
        Watch longestSoFar = null, firstSoFar = null;
        Random random = new Random(year * 31L + watches.size());
        for (Watch w : watches) {
            sum += w.watched();
            if (w.isShort) {
                shortCount++;
                if (shortCovers.size() < 8) shortCovers.add(cover(w.id));
            } else {
                if (w.percent >= 0) told++;
                if (w.finished()) finished++;
                if (w.percent >= 50 && w.seconds < 24 * 3600 && (longestSoFar == null || w.watched() > longestSoFar.watched())) longestSoFar = w;
                if (covers.size() < 60) covers.add(cover(w.id));
            }
            int at = w.day - start;
            if (w.day >= 0 && at >= 0 && at < perDay.length) {
                anyDay = true;
                perDay[at]++;
                perMonth[Days.parts(w.day)[1] - 1]++;
                perWeekday[Days.weekday(w.day)]++;
                // The list runs from the newest: the last one of the earliest day is the first of the year.
                if (!w.isShort && (firstSoFar == null || w.day <= firstSoFar.day)) firstSoFar = w;
            }
            if (!w.channel.isEmpty()) {
                Channel channel = byName.get(w.channel);
                if (channel == null) byName.put(w.channel, channel = new Channel(w.channel));
                channel.videos++;
                channel.seconds += w.watched();
                if (channel.photo.isEmpty()) channel.photo = w.photo;
                if (channel.cover.isEmpty()) channel.cover = cover(w.id);
            }
            Repeat seen = byId.get(w.id);
            if (seen == null) byId.put(w.id, seen = new Repeat(w));
            seen.times++;
        }
        dated = anyDay;
        videos = watches.size();
        shorts = shortCount;
        films = videos - shorts;
        seconds = sum;
        channels.addAll(byName.values());
        Collections.sort(channels, (a, b) -> a.seconds != b.seconds ? Long.compare(b.seconds, a.seconds) : b.videos - a.videos);

        int run = 0;
        for (int i = 0; i < perDay.length; i++) {
            if (perDay[i] > bestDayVideos) {
                bestDayVideos = perDay[i];
                bestDay = start + i;
            }
            run = perDay[i] > 0 ? run + 1 : 0;
            if (run > streak) {
                streak = run;
                streakFrom = start + i - run + 1;
            }
        }
        for (Watch w : watches) if (bestDay >= 0 && w.day == bestDay && bestDayWatches.size() < 12) bestDayWatches.add(w);

        Repeat most = null;
        for (Repeat r : byId.values()) if (!r.watch.isShort && (most == null || r.times > most.times)) most = r;
        repeat = most != null && most.times >= 2 ? most : null;
        longest = longestSoFar;
        // Only a history that goes back to January knows the year's first.
        first = firstSoFar != null && firstSoFar.day < start + 31 ? firstSoFar : null;
        finishedPercent = told >= 10 ? finished * 100 / told : -1;
        words = words(watches);
        for (int[] pair : new int[][] {{3, 7}, {4, 9}, {5, 11}}) {
            if (channels.size() <= pair[1]) break;
            Channel a = channels.get(pair[0]), b = channels.get(pair[1]);
            duels.add(random.nextBoolean() ? new Channel[] {a, b} : new Channel[] {b, a});
        }
        type = type();
    }

    private Type type() {
        if (shorts > videos * 0.6f) return Type.SHORTS;
        if (!channels.isEmpty() && channels.get(0).seconds > seconds * 0.22f) return Type.FAN;
        if (finishedPercent >= 60) return Type.FINISHER;
        if (films > 0 && seconds / films > 20 * 60) return Type.MARATHON;
        if (channels.size() > videos * 0.45f && channels.size() >= 40) return Type.EXPLORER;
        return Type.MIXER;
    }

    long minutes() {
        return seconds / 60;
    }

    static String cover(String id) {
        return "https://i.ytimg.com/vi/" + id + "/mqdefault.jpg";
    }

    /** How far a thumb has gone over the Shorts, in metres: one screen, about 14 cm, for each. */
    int thumbMetres() {
        return Math.round(shorts * 0.14f);
    }

    /** A whole number the way Polish writes it: 48 213. */
    static String n(long value) {
        return String.format(Locale.US, "%,d", value).replace(',', '\u00A0');
    }

    /** "1 film", "3 filmy", "5 filmów". */
    static String plural(long count, String one, String few, String many) {
        long ten = count % 10, hundred = count % 100;
        return n(count) + " " + (count == 1 ? one : ten >= 2 && ten <= 4 && (hundred < 12 || hundred > 14) ? few : many);
    }

    private static final Set<String> COMMON = new HashSet<>();

    static {
        Collections.addAll(COMMON, ("the and for with you your this that from what why how are was not but all out his her who can will just "
                + "has have have its into our they when one new more most than then here over get got don does did about after before official video "
                + "music audio lyrics lyric feat full episode part live shorts short clip trailer hd 4k oraz jest nie tak jak czy dla ale się sie "
                + "który która które przez przed pod nad tym tego ten jego jej ich był była było być już tylko bez po na za do od we ze co to ta te "
                + "gdy kiedy gdzie dlaczego mój moja moje twój twoja swój bardzo więcej jeszcze wszystko odcinek część film filmy odc cały cała nowy nowa "
                + "nowe polski polska pl vs feat").split(" "));
    }

    /** The words the titles keep coming back to, each counted once a video. */
    static List<Map.Entry<String, Integer>> words(List<Watch> watches) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        Set<String> ids = new HashSet<>();
        for (Watch w : watches) {
            if (!ids.add(w.id)) continue;
            Set<String> own = new HashSet<>();
            for (String word : w.title.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
                if (word.length() < 3 || word.length() > 14 || COMMON.contains(word) || word.matches("\\d+") || !own.add(word)) continue;
                Integer had = counts.get(word);
                counts.put(word, had == null ? 1 : had + 1);
            }
        }
        List<Map.Entry<String, Integer>> list = new ArrayList<>(counts.entrySet());
        Collections.sort(list, (a, b) -> b.getValue() - a.getValue());
        List<Map.Entry<String, Integer>> top = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : list) if (entry.getValue() >= 3 && top.size() < 14) top.add(entry);
        return top;
    }
}
