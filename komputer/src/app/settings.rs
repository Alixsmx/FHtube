//! Settings for Home, the sidebar, cards, links and starting; and what they change at once.

use super::browse::{section, setting};
use super::customize::{pick, slider};
use super::*;

/// The pages the app can open on.
const START: [&str; 5] = ["Home", "Subscriptions", "Shorts", "You", "Downloads"];

pub(super) fn start_page(at: usize, signed_in: bool) -> Option<Page> {
    match *START.get(at)? {
        "Subscriptions" if signed_in => Some(Page::Feed("Subscriptions", "FEsubscriptions")),
        "Shorts" => Some(Page::Shorts),
        "You" => Some(Page::You),
        "Downloads" => Some(Page::Downloads),
        _ => None,
    }
}

type Rows = Vec<(Icon, Icon, &'static str, Page)>;

/// Every page the rail can have, in its first order.
const RAIL: [&str; 9] = ["Home", "Shorts", "You", "Subscriptions", "Watch later", "Liked videos", "History", "Downloads", "FH Replay"];

/// `RAIL` in the order `kept` has, with whether each shows. Home always does.
fn arranged(kept: &[(String, bool)]) -> Vec<(&'static str, bool)> {
    let mut out: Vec<(&str, bool)> = kept.iter().filter_map(|(n, on)| RAIL.iter().find(|r| **r == n).map(|r| (*r, *on || *r == "Home"))).collect();
    for r in RAIL {
        if !out.iter().any(|o| o.0 == r) {
            out.push((r, true));
        }
    }
    out
}

impl App {
    pub(super) fn ordered(&self, mut rows: Rows) -> Rows {
        let order = arranged(&self.settings.rail);
        let at = |name: &str| order.iter().position(|o| o.0 == name);
        rows.retain(|r| at(r.2).is_none_or(|i| order[i].1));
        rows.sort_by_key(|r| at(r.2).unwrap_or(usize::MAX));
        rows
    }

    pub(super) fn home_settings(&mut self, ui: &mut Ui, g: &Glass) {
        section(ui, g, "Home", |ui| {
            setting(ui, g, "Open FHTube on", "The first page after starting", 470.0, |ui| pick(ui, g, &START, &mut self.settings.start));
            if super::account::CAN_SIGN_IN {
                setting(ui, g, "Choose an account at start", "After the opening, in place of the account used last", 60.0, |ui| drop(g.switch(ui, &mut self.settings.choose_account, "Choose an account at start")));
            }
            setting(ui, g, "Topics", "Music, Gaming, News and the others above the videos", 60.0, |ui| drop(g.switch(ui, &mut self.settings.topics, "Topics")));
            setting(ui, g, "Watched lately", "The row of videos you watched last", 60.0, |ui| drop(g.switch(ui, &mut self.settings.lately, "Watched lately")));
            setting(ui, g, "Shorts on Home", "Their row under the first videos", 60.0, |ui| drop(g.switch(ui, &mut self.settings.home_shorts, "Shorts on Home")));
            setting(ui, g, "Clock", "In the top row, beside your account", 260.0, |ui| pick(ui, g, &["Off", "24 hours", "12 hours"], &mut self.settings.clock));
        });
        section(ui, g, "Sidebar", |ui| {
            setting(ui, g, "Side", "", 180.0, |ui| {
                if let Some(i) = g.track(ui, &["On the left", "On the right"], usize::from(self.settings.rail_right)) {
                    self.settings.rail_right = i == 1;
                }
            });
            setting(ui, g, "Names", "Beside the icons", 60.0, |ui| drop(g.switch(ui, &mut self.settings.rail_open, "Names")));
        });
        section(ui, g, "The sidebar's pages", |ui| {
            let mut order = arranged(&self.settings.rail);
            let (mut swap, n) = (None, order.len());
            for (i, (name, on)) in order.iter_mut().enumerate() {
                setting(ui, g, name, "", 170.0, |ui| {
                    if *name != "Home" {
                        g.switch(ui, on, name);
                    }
                    if i + 1 < n && g.icon_button(ui, icon::DOWN, 32.0, false, "Move down").clicked() {
                        swap = Some(i);
                    }
                    if i > 0 && g.icon_button(ui, icon::UP, 32.0, false, "Move up").clicked() {
                        swap = Some(i - 1);
                    }
                });
            }
            if let Some(i) = swap {
                order.swap(i, i + 1);
            }
            self.settings.rail = order.into_iter().map(|(n, on)| (n.to_owned(), on)).collect();
            ui.add_space(8.0);
            if g.tonal(ui, None, "Back to the first order").clicked() {
                self.settings.rail.clear();
            }
        });
    }

    pub(super) fn card_settings(&mut self, ui: &mut Ui, g: &Glass) {
        let look = &mut self.settings.look;
        section(ui, g, "Cards", |ui| {
            setting(ui, g, "Space between", "", 230.0, |ui| slider(ui, g, &mut look.gap, 8..=48, "", "Space between"));
            setting(ui, g, "Lines of a title", "", 180.0, |ui| pick(ui, g, &["1", "2", "3"], &mut look.lines));
            setting(ui, g, "Channel", "Its name under the title", 60.0, |ui| drop(g.switch(ui, &mut look.byline, "Channel")));
            if look.byline {
                setting(ui, g, "Views and age", "", 60.0, |ui| drop(g.switch(ui, &mut look.views, "Views and age")));
            }
        });
        section(ui, g, "On the picture", |ui| {
            setting(ui, g, "Length", "", 60.0, |ui| drop(g.switch(ui, &mut look.lengths, "Length")));
            setting(ui, g, "Watched line", "How much of a video you have seen, here or on another device", 60.0, |ui| drop(g.switch(ui, &mut look.progress, "Watched line")));
        });
    }

    pub(super) fn link_settings(&mut self, ui: &mut Ui, g: &Glass) {
        section(ui, g, "YouTube links", |ui| {
            #[cfg(windows)]
            {
                let id = egui::Id::unique("default-links");
                let now = ui.input(|i| i.time);
                // Read again now and then: the choice is made in Windows' settings.
                let (at, on) = ui.data(|d| d.get_temp::<(f64, bool)>(id)).unwrap_or((-9.0, false));
                let on = if now - at > 2.0 { crate::links::is_default() } else { on };
                if now - at > 2.0 {
                    ui.data_mut(|d| d.insert_temp(id, (now, on)));
                }
                ui.ctx().request_repaint_after(Duration::from_secs(2));
                let sub = if on { "YouTube links open here, every other one in your browser" } else { "Pick FHTube for HTTP and HTTPS in the window that opens. Only YouTube links open here, every other one in your browser as before" };
                setting(ui, g, "Open links in FHTube", sub, 230.0, |ui| {
                    if g.tonal(ui, None, if on { "Change in Windows" } else { "Set as default" }).clicked()
                        && let Err(e) = crate::links::choose()
                    {
                        self.say(format!("{e:#}"));
                    }
                });
            }
            setting(ui, g, "Copied links", "Copy a YouTube link anywhere, come back here, and FHTube offers to open it", 60.0, |ui| drop(g.switch(ui, &mut self.settings.clipboard, "Copied links")));
        });
        section(ui, g, "Window", |ui| {
            #[cfg(windows)]
            {
                let id = egui::Id::unique("with-windows");
                let mut on = ui.data(|d| d.get_temp(id)).unwrap_or_else(crate::links::starts_with_windows);
                let was = on;
                setting(ui, g, "Start with Windows", "Minimised, ready at once", 60.0, |ui| drop(g.switch(ui, &mut on, "Start with Windows")));
                if on != was
                    && let Err(e) = crate::links::start_with_windows(on)
                {
                    on = was;
                    self.say(format!("{e:#}"));
                }
                ui.data_mut(|d| d.insert_temp(id, on));
            }
            let was = self.settings.on_top;
            setting(ui, g, "Always on top", "FHTube's window stays over the others", 60.0, |ui| drop(g.switch(ui, &mut self.settings.on_top, "Always on top")));
            if self.settings.on_top != was {
                self.stay_on_top();
            }
            setting(ui, g, "Pause when minimised", "Off, the sound plays on", 60.0, |ui| drop(g.switch(ui, &mut self.settings.pause_hidden, "Pause when minimised")));
        });
    }

    pub(super) fn stay_on_top(&self) {
        let level = if self.settings.on_top { egui::WindowLevel::AlwaysOnTop } else { egui::WindowLevel::Normal };
        self.ctx.send_viewport_cmd(egui::ViewportCommand::WindowLevel(level));
    }

    /// Pauses as the window is minimised, once: played again, it plays on.
    pub(super) fn mind_hidden(&mut self) {
        let hidden = self.ctx.input(|i| i.viewport().minimized) == Some(true);
        if hidden && !std::mem::replace(&mut self.hidden, hidden) && self.settings.pause_hidden && let Some(Ok(p)) = &self.player {
            p.set_paused(true);
        }
        self.hidden = hidden;
    }

    /// The clock at the right end of `rect`; what is left of it.
    pub(super) fn clock(&self, ui: &Ui, g: &Glass, rect: Rect) -> Rect {
        if self.settings.clock == 0 || rect.width() < 640.0 {
            return rect;
        }
        let now = chrono::Local::now();
        let text = now.format(if self.settings.clock == 2 { "%-I:%M %p" } else { "%H:%M" }).to_string();
        use chrono::Timelike;
        ui.ctx().request_repaint_after(Duration::from_secs(u64::from(60 - now.second().min(59))));
        let galley = ui.painter().layout_no_wrap(text, glass::semibold(15.0), g.weak);
        let x = rect.right() - 8.0 - galley.size().x;
        ui.painter().galley(pos2(x, rect.center().y - galley.size().y / 2.0), galley, g.weak);
        rect.with_max_x(x - 14.0)
    }

    /// A YouTube link copied elsewhere is offered as the window comes to the front, once.
    pub(super) fn offer_copied(&mut self, ctx: &egui::Context) {
        if cfg!(test) || !self.settings.clipboard {
            return;
        }
        if ctx.input(|i| i.events.iter().any(|e| matches!(e, egui::Event::WindowFocused(true))))
            && let Ok(text) = arboard::Clipboard::new().and_then(|mut c| c.get_text())
            && text.len() < 300
            && let Some(link) = crate::links::ours(&text).filter(|l| *l != self.copied)
        {
            // What this app copied itself is its own.
            let own = matches!((self.page(), video_id(&link)), (Page::Watch(v) | Page::Short(v), Some(id)) if v.id == id);
            self.copied = link;
            self.offer = (!own).then(|| ctx.input(|i| i.time));
        }
        let now = ctx.input(|i| i.time);
        let Some(at) = self.offer.filter(|at| now - at < 9.0) else { return };
        ctx.request_repaint_after(Duration::from_secs_f64(9.0 - (now - at)));
        let g = glass::of(ctx.global_style().visuals.dark_mode);
        let mut open = None;
        egui::Area::new(egui::Id::unique("copied")).order(egui::Order::Foreground).anchor(Align2::CENTER_BOTTOM, vec2(0.0, -28.0)).show(ctx, |ui| {
            egui::Frame::new().fill(g.solid).stroke(egui::Stroke::new(1.0, g.rim)).corner_radius(26).inner_margin(egui::Margin::symmetric(16, 8)).show(ui, |ui| {
                ui.horizontal(|ui| {
                    ui.label(RichText::new(tr("You copied a YouTube link")).font(glass::semibold(14.0)));
                    if g.main(ui, "Open").clicked() {
                        open = Some(true);
                    }
                    if g.icon_button(ui, icon::CLOSE, 36.0, false, "Close").clicked() {
                        open = Some(false);
                    }
                });
            });
        });
        if let Some(yes) = open {
            self.offer = None;
            if yes {
                let page = asked_for(&self.copied);
                self.open_there(page);
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn the_sidebar_keeps_its_order_and_gains_new_pages() {
        assert_eq!(arranged(&[]).iter().map(|r| r.0).collect::<Vec<_>>(), RAIL);
        let kept = [("Downloads".to_owned(), true), ("Gone".to_owned(), true), ("Home".to_owned(), false), ("Shorts".to_owned(), false)];
        let now = arranged(&kept);
        assert_eq!(&now[..3], [("Downloads", true), ("Home", true), ("Shorts", false)]);
        assert_eq!(now.len(), RAIL.len());
    }

    /// Each page of Settings and the profile, in a narrow window and a wide one, signed out.
    #[test]
    fn every_page_draws() {
        let rt = tokio::runtime::Builder::new_current_thread().build().unwrap();
        let _enter = rt.enter();
        for w in [520.0, 1500.0] {
            let ctx = egui::Context::default();
            let mut app = App::new(&eframe::CreationContext::_new_kittest(ctx.clone()));
            app.history = (0..9).map(|i| Video { id: format!("v{i}"), title: "Film".into(), channel: "Kanał".into(), length: "10:00".into(), seen: i * 11, ..Default::default() }).collect();
            glass::style(&ctx);
            for part in ["Appearance", "Glow and motion", "Home and sidebar", "Cards and lists", "Links and startup", "Playback", "Player", "About", "You"] {
                for f in 0..2 {
                    ctx.run_ui(egui::RawInput { time: Some(f64::from(f)), screen_rect: Some(Rect::from_min_size(pos2(0.0, 0.0), vec2(w, 900.0))), ..Default::default() }, |ui| if part == "You" { app.you_page(ui) } else { app.settings_page(ui, part) }).textures_delta.clear();
                }
            }
        }
    }
}
