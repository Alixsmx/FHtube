// Replay (the sidebar's entry): the account's watch history read page by page and handed to the Android shell, which
// tells it as the phone app's story (../../../replay, TvReplayActivity). YouTube's history for TVs names no dates, so
// it is the story of the history as a whole. Read anew each time; nothing of it is kept or sent anywhere.

import { android } from '../core/platform.js';
import { allVideos, more, page, Rows, Video } from './feed.js';

/** A page is some thirty videos: enough for a story, and an end to a list that never ends */
var MAX_PAGES = 60;

export function hasReplay(): boolean {
    var shell = android();
    return !!shell && !!shell.replay;
}

/** "1:02:03" in seconds (0: no such text) */
export function secondsOf(text: string): number {
    return /^\d+(:\d\d){1,2}$/.test(text) ? text.split(':').reduce(function (sum, part) { return sum * 60 + +part; }, 0) : 0;
}

/** A video as the shell reads it: [id, title, channel, seconds, percent watched (-1 not said), 1 for a Short] */
export function rowOf(v: Video): (string | number)[] {
    return [v.id, v.title, v.channel, secondsOf(v.length), v.progress === undefined ? -1 : Math.round(v.progress * 100), v.short ? 1 : 0];
}

var reading = 0;

/** Reads the history (told: how many videos so far, now and then) and opens the story as name's. False: too little of a
 * history. A reading started later, or stop(), ends this one (never settles) */
export function openReplay(name: string, told: (count: number) => void): Promise<boolean> {
    var turn = ++reading;
    var seen: { [id: string]: boolean } = {};
    var rows: (string | number)[][] = [];
    var take = function (got: Rows): boolean {
        var before = rows.length;
        // (the Shorts rows too: allVideos leaves them out)
        var videos = allVideos(got.shelves);
        got.shelves.forEach(function (s) {
            if (s.shorts) {
                videos = videos.concat(s.videos);
            }
        });
        videos.forEach(function (v) {
            if (!v.page && /^[\w-]{11}$/.test(v.id) && !seen[v.id]) {
                seen[v.id] = true;
                rows.push(rowOf(v));
            }
        });
        return rows.length > before;
    };
    return new Promise(function (resolve, reject) {
        var end = function (): void {
            resolve(android()!.replay!(JSON.stringify(rows), name));
        };
        var next = function (got: Rows, n: number): void {
            if (turn !== reading) {
                return;
            }
            var grew = take(got);
            var last = got.shelves[got.shelves.length - 1];
            var token = got.next || last && last.next;
            if (!grew || !token || n >= MAX_PAGES) {
                end();
                return;
            }
            if (n % 5 === 0) {
                told(rows.length);
            }
            more(token).then(function (r) { next(r, n + 1); }, function () { if (turn === reading) { end(); } });
        };
        page({ browseId: 'FEhistory' }).then(function (r) { next(r, 1); }, reject);
    });
}

export function stopReplay(): void {
    reading++;
}
