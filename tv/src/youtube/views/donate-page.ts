// Settings › About › Help and Discord: two codes to scan with a phone over the whole screen, the Discord server and the
// repository. Back or OK closes it. Styled by themes/youtube.css (by-donate).

import { h, setShown } from '../core/dom.js';
import { tr } from '../core/i18n.js';
import { KEY } from '../core/keys.js';
import { drawQr } from '../ui/qr.js';

function card(address: string, name: string, way: string): HTMLElement {
    var el = h('div', 'by-donate-card');
    var code = el.appendChild(h('canvas', 'by-donate-code')) as HTMLCanvasElement;
    drawQr(code, address, 420);
    el.appendChild(h('div', 'by-donate-name', name));
    el.appendChild(h('div', 'by-settings-summary', way));
    return el;
}

export class DonatePage {
    private el: HTMLElement;
    shown = false;

    constructor(parent: HTMLElement) {
        this.el = h('div', 'by-settings by-settings-log by-donate');
        this.el.appendChild(h('div', 'by-settings-heading', tr('Help and Discord')));
        this.el.appendChild(h('div', 'by-settings-summary', tr('Scan a code with your phone camera')));
        var cards = this.el.appendChild(h('div', 'by-donate-cards'));
        cards.appendChild(card('https://discord.gg/vkRAj2PfSE', 'Discord', 'discord.gg/vkRAj2PfSE'));
        cards.appendChild(card('https://github.com/Alixsmx/FHtube', tr('Phone, TV and computer'), 'github.com/Alixsmx/FHtube'));
        setShown(this.el, false);
        parent.appendChild(this.el);
    }

    open(): void {
        this.shown = true;
        setShown(this.el, true);
    }

    close(): void {
        this.shown = false;
        setShown(this.el, false);
    }

    layer(): HTMLElement | null {
        return this.shown ? this.el : null;
    }

    onKey(code: number): boolean {
        if (code === KEY.BACK || code === KEY.OK) {
            this.close();
        }
        return true;
    }
}
