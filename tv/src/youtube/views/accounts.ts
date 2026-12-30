// "Who's watching?" screen, modelled on YouTube's TV app: the accounts on this TV as round
// pictures in a row with their names (the focused one's handle under its name), "Add account"
// and "Guest" at the end. Left/Right move along it (the row scrolls to keep the focus in view, as
// Subscriptions' channels do, where they do not all fit); at most MAX_ACCOUNTS Google accounts, Add account gone at
// that many. OK held on an account signs it out (hold); OK on an account switches to it (on the current one: back), on
// Add account opens the app's sign-in, on Guest watches signed out (as YouTube's "Watch as guest"). Accounts show from storage at once, then as YouTube
// names them now (api/accounts.ts; redrawn only on change). Styled by the theme (by-who), or in YouTube's dark look of
// its own (setDark).

import { h, LAYOUT_WIDTH, setShown, setSrc, setText, toggleClass, translate } from '../core/dom.js';
import { tr } from '../core/i18n.js';
import { View } from '../core/view.js';
import { keptProfiles, Profile, profiles } from '../api/accounts.js';
import { hasPin } from '../api/pins.js';
import { guestChosen } from '../api/youtube.js';
import { icon, setIconIn } from '../ui/icons.js';
import { Pills } from '../ui/pills.js';
import { metrics } from '../ui/theme.js';

/** focusOn's key for the Guest item */
var GUEST_KEY = 'guest';
/** Google accounts signed in at once, a guest besides */
var MAX_ACCOUNTS = 4;

export class AccountsView implements View {
    el: HTMLElement;
    private row: HTMLElement;
    private pills = new Pills('by-who-item--focused');
    /** The accounts in the row (Add account and Guest follow), the key of what was drawn (null: not drawn; '' no
     * accounts), the focused account ('' Add account, GUEST_KEY Guest; null: not set, so the current one) */
    private list: Profile[] = [];
    private drawn: string | null = null;
    private focusKey: string | null = null;
    /** In YouTube's dark look of its own (setDark), and the icons drawn in it (Add account's, Guest's: their names) */
    private dark = false;
    private icons: { el: HTMLElement; name: string }[] = [];
    /** How to sign an account out, said under the row (not with none to sign out) */
    private hint: HTMLElement;

    /** pick: an account chosen; add: Add account; guest: Guest (current: it is already); hold: OK held on an account */
    constructor(private pick: (p: Profile) => void, private add: () => void, private guest: (current: boolean) => void,
        private hold: (p: Profile) => void) {
        this.el = h('div', 'by-who');
        // (its dark look's pointer rules stand under it: ui/theme.ts useWhoDark)
        this.el.id = 'by-who';
        setShown(this.el, false);
        this.el.appendChild(h('div', 'by-who-title', tr('Who\'s watching?')));
        this.row = h('div', 'by-who-row');
        this.el.appendChild(this.row);
        this.hint = h('div', 'by-who-hint', tr('Hold OK on a profile to sign it out'));
        this.el.appendChild(this.hint);
    }

    /** In YouTube's dark look of its own (on: by-who-dark, made from the dark sheets: ui/theme.ts useWhoDark; its icons
     * filled whatever the style chosen), or in the page's look */
    setDark(on: boolean): void {
        this.dark = on;
        toggleClass(this.el, 'by-who-dark', on);
        this.icons.forEach(function (i) { setIconIn(i.el, i.name, on); });
    }

    /** Told when it shows (true) or hides (main.ts: the look it is drawn in) */
    onShown: ((on: boolean) => void) | null = null;

    show(): void {
        if (this.onShown) {
            this.onShown(true);
        }
        var self = this;
        setShown(this.el, true);
        Promise.all<any>([keptProfiles(), guestChosen()]).then(function (got) {
            var guest = got[1] as boolean;
            self.draw(got[0], guest);
            return profiles().then(function (list) { self.draw(list, guest); });
        }).then(null, function () { return undefined; });
    }

    hide(): void {
        setShown(this.el, false);
        if (this.onShown) {
            this.onShown(false);
        }
    }

    /** Focuses this account the next time it shows (e.g. one just signed in; '' Add account; null: the current one) */
    focusOn(key: string | null): void {
        this.focusKey = key;
        this.drawn = null;
    }

    setFocused(focused: boolean): void {
        this.pills.setFocused(focused);
    }

    /** Whether OK held means something: on an account, which it asks to sign out (main.ts screenHolds) */
    holds(): boolean {
        return !!this.list[this.pills.at];
    }

    onHold(): boolean {
        this.hold(this.list[this.pills.at]);
        return true;
    }

    onKey(code: number): boolean {
        var self = this;
        return this.pills.key(code, { moved: function () {
            var p = self.list[self.pills.at];
            self.focusKey = p ? p.key : self.pills.at === self.pills.count - 1 ? GUEST_KEY : '';
            self.scroll();
        } });
    }

    /** Draws the row: the accounts, then Add account and Guest, focus on its account (initially the current one, Guest
     * where it was chosen) */
    private draw(list: Profile[], guest: boolean): void {
        var self = this;
        var drawn = list.map(function (p) { return [p.key, p.name, p.picture, p.handle, hasPin(p.key)].join('|'); }).join(';') + (guest ? ';guest' : '');
        if (drawn === this.drawn) {
            return;
        }
        this.drawn = drawn;
        this.list = list;
        this.row.innerHTML = '';
        this.icons = [];
        this.pills.clear();
        list.forEach(function (p, i) {
            var el = h('div', 'by-who-item');
            // (each a moment after the one before it, as they come: by-who-come)
            el.style.webkitAnimationDelay = i * 0.05 + 's';
            var picture = el.appendChild(h('div', 'by-who-picture')) as HTMLElement;
            if (p.picture) {
                setSrc(picture.appendChild(h('img', 'by-who-img')) as HTMLImageElement, p.picture);
            } else {
                setText(picture, (p.name || '?').charAt(0).toUpperCase());
            }
            var name = el.appendChild(h('div', 'by-who-name', p.name)) as HTMLElement;
            if (hasPin(p.key)) {
                name.insertBefore(icon('lock', 'by-who-lock'), name.firstChild);
            }
            el.appendChild(h('div', 'by-who-handle', p.handle));
            self.row.appendChild(self.pills.add(el, function () { self.pick(p); }));
        });
        var owners: { [owner: string]: boolean } = {};
        list.forEach(function (p) { owners[p.identity.ownerObfuscatedGaiaId] = true; });
        var full = Object.keys(owners).length >= MAX_ACCOUNTS;
        if (!full) {
            this.tile('add', tr('Add account'), function () { self.add(); });
        }
        setShown(this.hint, list.length > 0);
        this.tile('person', tr('Guest'), function () { self.guest(guest); });
        var keys = list.map(function (p) { return p.key; });
        var current = list.filter(function (p) { return p.current; })[0];
        var at = this.focusKey === null ? (current ? keys.indexOf(current.key) : guest ? this.pills.count - 1 : 0) :
            this.focusKey === '' ? list.length : this.focusKey === GUEST_KEY ? this.pills.count - 1 : keys.indexOf(this.focusKey);
        this.pills.focus(Math.max(0, at));
        this.scroll();
    }

    /** An item after the accounts: an icon in a circle and a label */
    private tile(iconName: string, label: string, act: () => void): void {
        var el = h('div', 'by-who-item by-who-add');
        var mark = el.appendChild(h('div', 'by-who-picture')).appendChild(icon(iconName, 'by-who-plus')) as HTMLElement;
        this.icons.push({ el: mark, name: iconName });
        if (this.dark) {
            setIconIn(mark, iconName, true);
        }
        el.appendChild(h('div', 'by-who-name', label));
        this.row.appendChild(this.pills.add(el, act));
    }

    /** Stands the row in the middle where it all fits, else scrolls it so the focused item is in view */
    private scroll(): void {
        var wide = this.pills.count * metrics().whoStep;
        var fits = wide <= LAYOUT_WIDTH - 40;
        // (13: half the gap after the last one)
        this.row.style.left = fits ? Math.round((LAYOUT_WIDTH - wide) / 2 + 13) + 'px' : '';
        if (fits) {
            translate(this.row, 0, 0);
            return;
        }
        this.pills.slide(this.row, metrics().whoStep);
    }
}
