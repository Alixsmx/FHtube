// Settings › Effects and motion: what drifts behind the screens (a canvas over the page's colour, under the app), how
// the focused tile stands out, how round the tiles are and how a screen comes (classes on the root: app.css by-focus-,
// by-corners-, by-turn-), and the opening, which index.html plays before the app's script is read (it finds the choice
// under youtube.opening).
// Speed: the canvas is drawn at half the page's size some 20 times a second, not at all while a video plays, the app
// is away or the background is off; the rest is styles alone.

import { h, toggleClass } from '../core/dom.js';
import { save } from '../core/store.js';
import { prefs } from '../api/prefs.js';

var EVERY_MS = 50;
var W = 640;
var H = 360;
/** The same numbers each start, 0..1 */
function noise(i: number, k: number): number {
    var x = Math.sin(i * 127.1 + k * 311.7) * 43758.5453;
    return x - Math.floor(x);
}

var canvas: HTMLCanvasElement | null = null;
var timer = 0;
var time = 0;
var busy: () => boolean = function () { return false; };

/** One picture of the background kind at t seconds, power 0..1 */
function draw(c: CanvasRenderingContext2D, kind: string, t: number, power: number): void {
    c.clearRect(0, 0, W, H);
    var i: number, x: number, y: number, r: number;
    if (kind === 'aurora') {
        var tones = ['255,36,58', '150,60,255', '255,130,70'];
        for (i = 0; i < 3; i++) {
            x = W / 2 + W * 0.45 * Math.cos(t * (0.1 + 0.03 * i) + i * 2.1);
            y = H / 2 + H * 0.42 * Math.sin(t * (0.13 - 0.02 * i) + i * 1.3);
            r = W * (0.42 - 0.05 * i);
            var light = c.createRadialGradient(x, y, 0, x, y, r);
            light.addColorStop(0, 'rgba(' + tones[i] + ',' + 0.32 * power + ')');
            light.addColorStop(1, 'rgba(' + tones[i] + ',0)');
            c.fillStyle = light;
            c.fillRect(0, 0, W, H);
        }
        return;
    }
    var n = kind === 'stars' ? 110 : kind === 'snow' ? 70 : 18;
    for (i = 0; i < n; i++) {
        var deep = 0.4 + 0.6 * noise(i, 3);
        if (kind === 'stars') {
            x = noise(i, 1) * W;
            y = (noise(i, 2) * H + t * deep) % H;
            r = 0.4 + 0.7 * noise(i, 6);
            c.fillStyle = 'rgba(255,255,255,' + (0.6 * power * (0.35 + 0.65 * (0.5 + 0.5 * Math.sin(t * (0.5 + noise(i, 4)) + 9 * noise(i, 5))))).toFixed(3) + ')';
        } else if (kind === 'snow') {
            x = noise(i, 1) * W + 8 * Math.sin(t * 0.7 * deep + 7 * noise(i, 4));
            y = (noise(i, 2) * H + t * 17 * deep) % (H + 6) - 3;
            r = 0.6 + deep;
            c.fillStyle = 'rgba(255,255,255,' + (0.5 * power * deep).toFixed(3) + ')';
        } else {
            r = 6 + 24 * noise(i, 3);
            x = noise(i, 1) * W + 7 * Math.sin(t * 0.4 + i);
            y = H + r - (noise(i, 2) * H + t * (4 + 6 * noise(i, 5))) % (H + 2 * r);
            c.fillStyle = 'rgba(255,255,255,' + 0.04 * power + ')';
            c.strokeStyle = 'rgba(255,255,255,' + 0.2 * power + ')';
        }
        c.beginPath();
        c.arc(x, y, r, 0, 2 * Math.PI);
        c.fill();
        if (kind === 'bubbles') {
            c.stroke();
        }
    }
}

function step(): void {
    timer = 0;
    var kind = prefs().sky;
    var on = !!canvas && kind !== 'off';
    if (!canvas || !on) {
        return;
    }
    if (!document.hidden && !busy()) {
        time += EVERY_MS / 1000;
        var c = canvas.getContext('2d');
        if (c) {
            draw(c, kind, time, prefs().skyPower / 100);
        }
    }
    timer = setTimeout(step, document.hidden || busy() ? 1000 : EVERY_MS) as unknown as number;
}

/** The background as chosen; playing: whether a video has the screen */
export function applySky(playing?: () => boolean): void {
    if (playing) {
        busy = playing;
    }
    var on = prefs().sky !== 'off';
    if (on && !canvas) {
        canvas = h('canvas', 'by-sky') as HTMLCanvasElement;
        canvas.width = W;
        canvas.height = H;
        document.body.insertBefore(canvas, document.getElementById('app'));
    }
    if (canvas) {
        canvas.style.display = on ? '' : 'none';
    }
    toggleClass(document.documentElement, 'by-sky-on', on);
    clearTimeout(timer);
    step();
}

/** The focused tile, the corners and the way a screen comes, as chosen */
export function applyMotion(): void {
    var root = document.documentElement;
    ['frame', 'glow', 'pulse', 'grow'].forEach(function (id) { toggleClass(root, 'by-focus-' + id, prefs().focusStyle === id); });
    ['none', 'small', 'large'].forEach(function (id) { toggleClass(root, 'by-corners-' + id, prefs().corners === id); });
    ['fade', 'rise', 'slide'].forEach(function (id) { toggleClass(root, 'by-turn-' + id, prefs().turn === id); });
}

/** The opening for the next start (index.html), and shown now where the page has one */
export function applyIntro(now?: boolean): void {
    save('youtube.opening', prefs().opening);
    save('youtube.openingTime', prefs().openingTime);
    var play = (window as unknown as { fhIntro?: (kind: string, seconds: number) => void }).fhIntro;
    if (now && play) {
        play(prefs().opening, prefs().openingTime);
    }
}
