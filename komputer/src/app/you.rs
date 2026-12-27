//! The profile: whose account this is, their lists, where they left off, and the other devices.

use super::browse::{heading, setting, strip};
use super::*;

/// What the page asks YouTube for.
#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub(super) enum Part {
    Playlists,
    Channels,
    History,
}

#[derive(Default)]
pub(super) struct You {
    asked: Option<Instant>,
    pub(super) playlists: Vec<Video>,
    channels: Vec<Video>,
    history: Vec<Video>,
    waits: usize,
}

/// Asked for again once it is this old.
const FRESH: Duration = Duration::from_secs(300);
pub(super) const PLAYLISTS: &str = "FEplaylist_aggregation";
const CHANNELS: &str = "FEchannels";

impl App {
    fn ask_you(&mut self) {
        if !self.signed_in() || self.you.asked.is_some_and(|a| a.elapsed() < FRESH) {
            return;
        }
        (self.you.asked, self.you.waits) = (Some(Instant::now()), 3);
        for (part, id) in [(Part::Playlists, PLAYLISTS), (Part::Channels, CHANNELS), (Part::History, "FEhistory")] {
            let yt = self.yt.clone();
            self.spawn(async move { Msg::You(part, yt.shelf(id).await.map(|p| p.items)) });
        }
    }

    pub(super) fn told_you(&mut self, part: Part, got: anyhow::Result<Vec<Video>>) {
        self.you.waits = self.you.waits.saturating_sub(1);
        match got {
            Ok(v) => match part {
                Part::Playlists => self.you.playlists = v.into_iter().filter(|v| v.kind == Kind::Playlist).collect(),
                Part::Channels => self.you.channels = v.into_iter().filter(|v| v.kind == Kind::Channel).collect(),
                Part::History => self.you.history = v.into_iter().filter(|v| v.kind == Kind::Video).collect(),
            },
            Err(e) => log::warn!("{part:?}: {e:#}"),
        }
    }

    pub(super) fn you_page(&mut self, ui: &mut Ui) {
        self.ask_you();
        let mut hits = Hits::default();
        let mut to = None;
        egui::ScrollArea::vertical().id_salt("you").auto_shrink(false).show(ui, |ui| {
            pad(ui, |ui| {
                let g = Glass::of(ui);
                ui.add_space(12.0);
                self.you_header(ui, &g, &mut to);
                ui.add_space(20.0);
                self.you_tiles(ui, &g, &mut to);
                ui.add_space(28.0);
                let saved = self.saved().to_vec();
                // Where this computer left off, then the account's: begun on the phone or the TV.
                let mut on: Vec<Video> = Vec::new();
                for v in self.history.iter().chain(&self.you.history) {
                    if queue::seen(v).is_some_and(|p| (0.03..0.95).contains(&p)) && !on.iter().any(|o| o.id == v.id) && on.len() < 16 {
                        on.push(v.clone());
                    }
                }
                let w = browse::columns(ui.available_width(), glass::tune().card).1;
                let h = browse::picture_height(false, w) + card_text();
                let mut shelf = |ui: &mut Ui, id: &str, name: &str, linked: bool, items: &[Video]| strip(ui, &g, id, name, linked, items.len(), w, h, |ui, i| card(ui, &items[i], w, &saved, &mut hits));
                if !on.is_empty() {
                    shelf(ui, "go-on", "Continue watching", false, &on);
                }
                let lately: Vec<Video> = if self.you.history.is_empty() { &self.history } else { &self.you.history }.iter().take(20).cloned().collect();
                if !lately.is_empty() && shelf(ui, "you-history", "History", true, &lately) {
                    to = Some(if self.signed_in() { Page::Feed("History", "FEhistory") } else { Page::History });
                }
                if !self.you.playlists.is_empty() && shelf(ui, "you-lists", "Playlists", true, &self.you.playlists) {
                    to = Some(Page::Feed("Playlists", PLAYLISTS));
                }
                if !saved.is_empty() && shelf(ui, "you-later", "Watch later", true, &saved[..saved.len().min(20)]) {
                    to = Some(if self.signed_in() { Page::Feed("Watch later", "VLWL") } else { Page::Saved });
                }
                let channels = if self.you.channels.is_empty() { self.pinned.iter().map(|c| Video { id: c.channel_id.clone(), title: c.channel.clone(), pic: c.avatar.clone(), ..Default::default() }).collect() } else { self.you.channels.clone() };
                if !channels.is_empty() {
                    strip(ui, &g, "you-channels", if self.you.channels.is_empty() { "Pinned channels" } else { "Your channels" }, false, channels.len(), 104.0, 128.0, |ui, i| {
                        let c = &channels[i];
                        let (r, resp) = ui.allocate_exact_size(vec2(104.0, 128.0), Sense::click());
                        let resp = named(resp, &c.title).on_hover_text(&c.title);
                        let k = ui.ctx().animate_bool_with_time(resp.id.with("lift"), resp.hovered(), 0.15);
                        avatar(ui, &c.pic, &c.title, pos2(r.center().x, r.top() + 48.0 - 3.0 * k), 84.0 + 6.0 * k);
                        let mut job = LayoutJob::simple_singleline(c.title.clone(), FontId::proportional(13.0), if resp.hovered() { g.text } else { g.weak });
                        job.wrap = egui::text::TextWrapping::truncate_at_width(100.0);
                        let text = ui.painter().layout_job(job);
                        ui.painter().galley(pos2(r.center().x - text.size().x / 2.0, r.top() + 100.0), text, g.text);
                        if resp.clicked() {
                            to = Some(Page::Channel { id: c.id.clone(), name: c.title.clone() });
                        }
                    });
                }
                if self.you.waits > 0 {
                    loader::show(ui, 32.0);
                    ui.add_space(16.0);
                }
                heading(ui, &g, "Your devices");
                ui.scope(|ui| {
                    ui.set_max_width(ui.available_width().min(720.0));
                    self.phone_settings(ui, &g);
                    setting(ui, &g, "Go on where another device stopped", "YouTube learns how far you watched, and so do the phone and the TV with the same account", 60.0, |ui| {
                        g.switch(ui, &mut self.settings.tell_place, "Go on where another device stopped");
                    });
                });
                self.end_space(ui);
            });
        });
        self.act(ui, hits);
        if let Some(p) = to {
            self.open(p);
        }
    }

    fn you_header(&mut self, ui: &mut Ui, g: &Glass, to: &mut Option<Page>) {
        let (r, _) = ui.allocate_exact_size(vec2(ui.available_width(), 148.0), Sense::hover());
        let radius = glass::radius() + 8.0;
        g.glass(ui.painter(), r, radius, g.surf);
        motion::light(&ui.painter().with_clip_rect(r.shrink(1.0)), pos2(r.left() + 82.0, r.center().y), 190.0, g.accent.gamma_multiply(0.28));
        let dot = pos2(r.left() + 82.0, r.center().y);
        let (name, handle, face) = match &self.account {
            Some(a) => (a.name.clone(), a.handle.clone(), a.avatar.clone()),
            None if self.signed_in() => (tr("Your account").to_owned(), String::new(), String::new()),
            None => (tr("You are not signed in").to_owned(), String::new(), String::new()),
        };
        ui.painter().circle_filled(dot, 51.0, g.accent);
        ui.painter().circle_filled(dot, 48.0, g.solid);
        if self.signed_in() { avatar(ui, &face, &name, dot, 94.0) } else { paint_icon(ui, icon::YOU, dot, 54.0, g.weak) }
        let mut text = ui.new_child(UiBuilder::new().max_rect(Rect::from_min_max(pos2(r.left() + 154.0, r.top() + 24.0), r.max - vec2(16.0, 12.0))).layout(Layout::top_down(Align::Min)));
        text.spacing_mut().item_spacing.y = 3.0;
        text.add(egui::Label::new(RichText::new(&name).font(glass::bold(26.0)).color(g.text)).truncate());
        let sub = if self.signed_in() { format!("{handle}{}{}", if handle.is_empty() { "" } else { "  ·  " }, tr("The same account as on your phone and TV")) } else { tr("Sign in for the subscriptions, playlists and history you have on your phone").to_owned() };
        text.add(egui::Label::new(RichText::new(sub).color(g.weak).size(13.0)).truncate());
        text.add_space(10.0);
        text.horizontal(|ui| {
            ui.spacing_mut().item_spacing.x = 8.0;
            if !self.signed_in() {
                if account::CAN_SIGN_IN && g.main(ui, if self.signing_in { "Signing in…" } else { "Sign in" }).clicked() {
                    self.sign_in();
                }
                return;
            }
            if !handle.is_empty() && g.tonal(ui, None, "Your channel").clicked() {
                *to = Some(Page::Channel { id: handle.clone(), name: name.clone() });
            }
            if g.tonal(ui, None, "Manage account").clicked() {
                ui.ctx().open_url(egui::OpenUrl::new_tab("https://www.youtube.com/account"));
            }
            if account::CAN_SIGN_IN && g.tonal(ui, None, "Switch account").clicked() {
                self.choosing = true;
            }
            if g.tonal(ui, None, "Sign out").clicked() {
                self.sign_out();
            }
        });
    }

    fn you_tiles(&mut self, ui: &mut Ui, g: &Glass, to: &mut Option<Page>) {
        let n = |n: usize| if n == 0 { String::new() } else { n.to_string() };
        let mut tiles = if self.signed_in() {
            let count = |id: &str| match id {
                "VLWL" => n(self.later.len()),
                "FEsubscriptions" => n(self.you.channels.len()),
                _ => String::new(),
            };
            let mut t: Vec<_> = account::FEEDS.iter().map(|(_, on, name, id)| (*on, *name, count(id), Page::Feed(name, id))).collect();
            t.push((icon::PLAYLIST, "Playlists", n(self.you.playlists.len()), Page::Feed("Playlists", PLAYLISTS)));
            t
        } else {
            vec![(icon::BOOKMARK_FILL, "Watch later", n(self.saved.len()), Page::Saved), (icon::HISTORY, "History", n(self.history.len()), Page::History)]
        };
        tiles.extend([(icon::DOWNLOAD, "Downloads", n(self.downloads.items.len()), Page::Downloads), (icon::REPLAY, "FH Replay", String::new(), Page::Replay)]);
        // A full second row.
        if self.signed_in() {
            tiles.push((icon::SETTINGS, "Settings", String::new(), Page::Settings("")));
        }
        let w = ui.available_width();
        let cols = ((w + 12.0) / 190.0).floor().clamp(2.0, 4.0) as usize;
        let tw = (w - 12.0 * (cols - 1) as f32) / cols as f32;
        let (all, _) = ui.allocate_exact_size(vec2(w, (tiles.len().div_ceil(cols) as f32) * 76.0 - 12.0), Sense::hover());
        for (i, (icon, name, count, page)) in tiles.into_iter().enumerate() {
            let r = Rect::from_min_size(all.min + vec2((i % cols) as f32 * (tw + 12.0), (i / cols) as f32 * 76.0), vec2(tw, 64.0));
            let resp = named(ui.interact(r, ui.scope_id().with(("you", name)), Sense::click()), name).on_hover_cursor(CursorIcon::PointingHand);
            let k = ui.ctx().animate_bool_with_time(resp.id, resp.hovered(), 0.16);
            let r = r.translate(vec2(0.0, -2.0 * k));
            g.glass(ui.painter(), r, glass::radius() + 4.0, if k > 0.0 { g.hov } else { g.surf });
            g.state(ui.painter(), r, glass::radius() + 4.0, g.text, &resp);
            let c = pos2(r.left() + 34.0, r.center().y);
            ui.painter().circle_filled(c, 19.0, g.accent.gamma_multiply(0.16 + 0.16 * k));
            paint_icon(ui, icon, c, 20.0, g.text);
            let mut job = LayoutJob::simple_singleline(tr(name).to_owned(), glass::semibold(14.0), g.text);
            job.wrap = egui::text::TextWrapping::truncate_at_width(tw - 72.0 - if count.is_empty() { 0.0 } else { 34.0 });
            let text = ui.painter().layout_job(job);
            ui.painter().galley(pos2(r.left() + 64.0, r.center().y - text.size().y / 2.0), text, g.text);
            ui.painter().text(pos2(r.right() - 16.0, r.center().y), Align2::RIGHT_CENTER, count, FontId::proportional(13.0), g.weak);
            if resp.clicked() {
                *to = Some(page);
            }
        }
    }
}
