// The profile (the sidebar's You), as the phone app's: whose account this is at the top, then what is theirs and what
// one often wants, as cards in a grid. The arrows move over them, OK opens one; Left on the first column goes to the
// sidebar. Built once; what its cards say (the account, the timer, incognito) is read each time it shows.
// Styled by app.css (by-you).

import { h, setShown, setSrc, setText, toggleClass } from '../core/dom.js';
import { tr } from '../core/i18n.js';
import { KEY } from '../core/keys.js';
import { takesPointer } from '../core/pointer.js';
import { View } from '../core/view.js';
import { icon } from '../ui/icons.js';

export interface YouCard {
    icon: string;
    label: string;
    /** Under the label, read as the page shows */
    note?: () => string;
    act: () => void;
    /** Read as the page shows: false, it is left out */
    shown?: () => boolean;
}

/** Who is signed in (null: a guest) */
export interface YouWho {
    name: string;
    handle: string;
    picture: string;
}

var COLUMNS = 4;

export class ProfileView implements View {
    el: HTMLElement;
    private picture: HTMLElement;
    private name: HTMLElement;
    private handle: HTMLElement;
    private grid: HTMLElement;
    private cards: { card: YouCard; el: HTMLElement; note: HTMLElement }[] = [];
    /** Those shown now, in order, and the one focused */
    private shown: { card: YouCard; el: HTMLElement; note: HTMLElement }[] = [];
    private at = 0;
    private focused = false;

    constructor(cards: YouCard[], private who: () => YouWho | null) {
        var self = this;
        this.el = h('div', 'by-you');
        var head = this.el.appendChild(h('div', 'by-you-head'));
        this.picture = head.appendChild(h('div', 'by-you-picture')) as HTMLElement;
        this.name = head.appendChild(h('div', 'by-you-name')) as HTMLElement;
        this.handle = head.appendChild(h('div', 'by-you-handle')) as HTMLElement;
        this.grid = this.el.appendChild(h('div', 'by-you-grid')) as HTMLElement;
        cards.forEach(function (card) {
            var el = self.grid.appendChild(h('div', 'by-you-card')) as HTMLElement;
            el.appendChild(h('div', 'by-you-mark')).appendChild(icon(card.icon, 'by-you-icon'));
            el.appendChild(h('div', 'by-you-label', card.label));
            var one = { card: card, el: el, note: el.appendChild(h('div', 'by-you-note')) as HTMLElement };
            self.cards.push(one);
            takesPointer(el, function () {
                self.focus(self.shown.indexOf(one));
                return {};
            });
        });
        setShown(this.el, false);
    }

    show(): void {
        this.refreshCards();
        setShown(this.el, true);
    }

    hide(): void {
        setShown(this.el, false);
    }

    setFocused(focused: boolean): void {
        this.focused = focused;
        this.focus(this.at);
    }

    /** Reads who it is and what the cards say anew */
    refreshCards(): void {
        var who = this.who();
        this.picture.innerHTML = '';
        if (who && who.picture) {
            setSrc(this.picture.appendChild(h('img', 'by-you-img')) as HTMLImageElement, who.picture);
        } else if (who && who.name) {
            setText(this.picture, who.name.charAt(0).toUpperCase());
        } else {
            this.picture.appendChild(icon('person', 'by-you-nobody'));
        }
        setText(this.name, who ? who.name || tr('Your account') : tr('Guest'));
        setText(this.handle, who ? (who.handle ? who.handle + '  ·  ' : '') + tr('The same account as on your phone and computer') :
            tr('Sign in for the subscriptions, playlists and history you have on your phone'));
        this.shown = this.cards.filter(function (c) {
            var on = !c.card.shown || c.card.shown();
            c.el.style.display = on ? '' : 'none';
            setText(c.note, on && c.card.note ? c.card.note() : '');
            return on;
        });
        this.focus(this.at);
    }

    private focus(at: number): void {
        this.at = Math.max(0, Math.min(this.shown.length - 1, at));
        for (var i = 0; i < this.shown.length; i++) {
            toggleClass(this.shown[i].el, 'by-you-card--focused', this.focused && i === this.at);
        }
    }

    onKey(code: number): boolean {
        var to = this.at;
        if (code === KEY.OK) {
            var c = this.shown[this.at];
            if (c) {
                c.card.act();
                // (what it changed, e.g. incognito, is said at once)
                this.refreshCards();
            }
            return true;
        }
        if (code === KEY.LEFT && to % COLUMNS) {
            to--;
        } else if (code === KEY.RIGHT && to % COLUMNS < COLUMNS - 1 && to + 1 < this.shown.length) {
            to++;
        } else if (code === KEY.UP && to >= COLUMNS) {
            to -= COLUMNS;
        } else if (code === KEY.DOWN && Math.floor(to / COLUMNS) < Math.floor((this.shown.length - 1) / COLUMNS)) {
            to = Math.min(this.shown.length - 1, to + COLUMNS);
        } else {
            return false;
        }
        this.focus(to);
        return true;
    }
}
