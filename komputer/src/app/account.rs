//! Signing in and what an account adds: its button, its feeds, and what it likes and follows.

use super::*;

/// Where there is a sign-in window.
pub(super) const CAN_SIGN_IN: bool = cfg!(windows);

/// The account's own lists, as the rail has them: the icon, the same filled, the page's name, and what
/// YouTube calls it.
pub(super) const FEEDS: [(Icon, Icon, &str, &str); 4] = [
    (icon::SUBS, icon::SUBS_FILL, "Subscriptions", "FEsubscriptions"),
    (icon::BOOKMARK, icon::BOOKMARK_FILL, "Watch later", WATCH_LATER),
    (icon::LIKE, icon::LIKE_FILL, "Liked videos", "VLLL"),
    (icon::HISTORY, icon::HISTORY, "History", "FEhistory"),
];
const WATCH_LATER: &str = "VLWL";

/// What was picked in the account's menu, or in "Who's watching?".
enum Does {
    Nothing,
    Profile,
    /// This account, or none.
    Use(Option<usize>),
    Add,
    Out,
}

/// A row of the account's menu: what `mark` draws, a name, and a word on it.
fn row(ui: &mut Ui, g: &Glass, name: &str, sub: &str, on: bool, mark: impl FnOnce(&Ui, egui::Pos2)) -> egui::Response {
    let (r, resp) = ui.allocate_exact_size(vec2(ui.available_width(), 48.0), Sense::click());
    let resp = named(resp, name);
    if on {
        ui.painter().rect_filled(r, 14.0, g.surf);
    }
    g.state(ui.painter(), r, 14.0, g.text, &resp);
    mark(ui, pos2(r.left() + 26.0, r.center().y));
    let line = |text: &str, font: FontId, colour: Color32, y: f32| {
        let mut job = LayoutJob::simple_singleline(text.to_owned(), font, colour);
        job.wrap = egui::text::TextWrapping::truncate_at_width(r.width() - 66.0);
        let text = ui.painter().layout_job(job);
        ui.painter().galley(pos2(r.left() + 54.0, y - text.size().y / 2.0), text, colour);
    };
    line(name, glass::semibold(14.0), g.text, r.center().y - if sub.is_empty() { 0.0 } else { 8.0 });
    line(sub, FontId::proportional(12.0), g.weak, r.center().y + 10.0);
    resp
}

impl App {
    pub(super) fn signed_in(&self) -> bool {
        self.yt.session.signed_in()
    }

    /// Opens Google's page in its own window, once.
    pub(super) fn sign_in(&mut self) {
        #[cfg(windows)]
        if !self.signing_in
            && let Some(n) = crate::session::free()
        {
            self.signing_in = true;
            self.spawn(async move { Msg::SignedIn(n, tokio::task::spawn_blocking(move || crate::signin::ask(n)).await.map_err(Into::into).flatten()) });
        }
    }

    pub(super) fn signed_in_with(&mut self, n: usize, cookies: anyhow::Result<Option<String>>) {
        self.signing_in = false;
        match cookies {
            Ok(Some(c)) if self.yt.session.sign_in(&c, n) => {
                self.accounts.remove(&n);
                self.choosing = false;
                self.account_changed();
                self.load_account();
            }
            Ok(None) => {}
            Ok(_) => self.say("YouTube gave no session. Try again."),
            Err(e) => self.say(format!("{e:#}")),
        }
    }

    /// The account in use goes, and the first of the others comes.
    pub(super) fn sign_out(&mut self) {
        self.sign_out_of(crate::session::slot());
    }

    pub(super) fn sign_out_of(&mut self, n: usize) {
        let using = self.signed_in() && n == crate::session::slot();
        self.yt.session.sign_out(n);
        self.accounts.remove(&n);
        if using {
            self.use_account(crate::session::all().first().copied());
        }
    }

    /// On to account `n`, or to none.
    pub(super) fn use_account(&mut self, n: Option<usize>) {
        self.choosing = false;
        if n.is_some() && n == self.signed_in().then(crate::session::slot) {
            return;
        }
        self.yt.session.switch(n);
        self.account_changed();
        self.pages.truncate(1);
        if self.signed_in() {
            self.account = n.and_then(|n| self.accounts.get(&n).cloned());
            let yt = self.yt.clone();
            tokio::spawn(async move { yt.switched().await });
            self.load_account();
        }
    }

    /// Who the account in use is. The same one signed in twice is kept once.
    pub(super) fn know_account(&mut self, a: &crate::yt::Account) {
        if !self.signed_in() {
            return;
        }
        let n = crate::session::slot();
        let twice: Vec<usize> = self.accounts.iter().filter(|(k, o)| **k != n && !a.handle.is_empty() && o.handle == a.handle).map(|(k, _)| *k).collect();
        for k in twice {
            self.sign_out_of(k);
        }
        self.accounts.insert(n, a.clone());
    }

    /// The accounts kept here: where each is, and who.
    fn kept_accounts(&self) -> Vec<(usize, crate::yt::Account)> {
        let unknown = || crate::yt::Account { name: tr("Your account").to_owned(), ..Default::default() };
        crate::session::all().into_iter().map(|n| (n, self.accounts.get(&n).cloned().unwrap_or_else(unknown))).collect()
    }

    /// What was fetched was for somebody else.
    fn account_changed(&mut self) {
        self.turn += 1;
        self.account = None;
        self.topics.clear();
        self.watches.clear();
        self.fetching.retain(|f| !f.starts_with('w'));
        self.later.clear();
        // Its comments say what the account may do with them.
        self.panel = Default::default();
        self.chip = if self.signed_in() || !self.history.is_empty() { FOR_YOU } else { TOPICS[0] }.to_owned();
        self.list_page = None;
        (self.list, self.kept) = Default::default();
        self.forget_shorts();
        self.pages.retain(|p| !matches!(p, Page::Feed(..)));
    }

    /// Who it is, and their Watch later.
    pub(super) fn load_account(&self) {
        let (yt, turn) = (self.yt.clone(), self.turn);
        self.spawn(async move { Msg::Account(turn, yt.account().await) });
        let yt = self.yt.clone();
        self.spawn(async move { Msg::Later(turn, yt.feed(WATCH_LATER).await.map(|p| p.items).unwrap_or_default()) });
    }

    /// Notices a session that YouTube ended.
    pub(super) fn follow_session(&mut self) {
        if self.account.is_some() && !self.signed_in() {
            self.session_over();
        }
    }

    pub(super) fn session_over(&mut self) {
        self.yt.session.rest();
        self.account_changed();
        self.say("YouTube ended the session. Sign in again.");
    }

    /// Watch later: the account's (its first page), or the one kept here.
    pub(super) fn saved(&self) -> &[Video] {
        if self.signed_in() { &self.later } else { &self.saved }
    }

    /// Onto Watch later, or off it.
    pub(super) fn toggle_saved(&mut self, v: &Video) {
        let signed_in = self.signed_in();
        let list = if signed_in { &mut self.later } else { &mut self.saved };
        let n = list.len();
        list.retain(|s| s.id != v.id);
        let on = list.len() == n;
        if on {
            list.insert(0, v.clone());
        }
        if signed_in {
            let (yt, id) = (self.yt.clone(), v.id.clone());
            self.change(v.id.clone(), async move { yt.watch_later(&id, on).await });
        }
    }

    /// What stands at the video's Like and Dislike: how many there are, or their names where that
    /// isn't known. YouTube counts the likes, unless the uploader hides them.
    pub(super) fn votes(&self, id: &str) -> [String; 2] {
        let theirs = self.votes.get(id).filter(|v| v.0 > 0);
        let likes = self.watches.get(id).and_then(|w| w.as_ref().ok()).and_then(|w| w.likes).or(theirs.map(|v| v.0));
        [likes.map_or_else(|| tr("Like").to_owned(), short), theirs.map_or_else(|| tr("Dislike").to_owned(), |v| short(v.1))]
    }

    /// Likes the video on the watch page (`up`) or dislikes it; again, neither.
    pub(super) fn rate(&mut self, id: &str, up: bool) {
        if !self.signed_in() {
            return self.sign_in();
        }
        let Some(Ok(w)) = self.watches.get_mut(id) else { return };
        w.liked = if w.liked == Some(up) { None } else { Some(up) };
        let (yt, liked, video) = (self.yt.clone(), w.liked, id.to_owned());
        self.change(id.to_owned(), async move { yt.rate(&video, liked).await });
    }

    /// Subscribes to the channel of the video on the watch page, or no longer.
    pub(super) fn subscribe(&mut self, id: &str) {
        if !self.signed_in() {
            return self.sign_in();
        }
        let Some(Ok(w)) = self.watches.get_mut(id) else { return };
        w.subscribed = !w.subscribed;
        let (on, to) = (w.subscribed, w.channel_id.clone());
        // The channel's other videos say the same.
        for w in self.watches.values_mut().flatten().filter(|w| w.channel_id == to) {
            w.subscribed = on;
        }
        let yt = self.yt.clone();
        self.change(id.to_owned(), async move { yt.subscribe(&to, on).await });
    }

    /// Shown as done at once; when YouTube doesn't do it, `video` is asked about again.
    fn change(&self, video: String, does: impl Future<Output = anyhow::Result<()>> + Send + 'static) {
        self.spawn(async move { Msg::Changed(video, does.await) });
    }

    pub(super) fn changed(&mut self, video: &str, done: anyhow::Result<()>) {
        if let Err(e) = done {
            self.say(trf!("That didn't reach YouTube: {}", tr(&format!("{:#}", e))));
            self.watches.remove(video);
            if self.signed_in() {
                self.load_account();
            }
        }
    }

    /// The account's picture and its menu, or Sign in, at the right end of `rect`. What is left of it.
    pub(super) fn account_button(&mut self, ui: &mut Ui, rect: Rect) -> Rect {
        if !CAN_SIGN_IN {
            return rect;
        }
        let g = Glass::of(ui);
        let mut child = ui.new_child(UiBuilder::new().id_salt("account").max_rect(rect).layout(Layout::right_to_left(Align::Center)));
        if !self.signed_in() && crate::session::all().is_empty() {
            let r = g.tonal(&mut child, None, if self.signing_in { "Signing in…" } else { "Sign in" });
            if r.clicked() {
                self.sign_in();
            }
            return rect.with_max_x(r.rect.left() - GAP);
        }
        let (dot, resp) = child.allocate_exact_size(vec2(44.0, 44.0), Sense::click());
        let name = self.account.as_ref().map_or(if self.signed_in() { "Your account" } else { "Guest" }, |a| a.name.as_str());
        let resp = named(resp, name).on_hover_text(name);
        g.state(ui.painter(), dot, 22.0, g.text, &resp);
        match &self.account {
            Some(a) => avatar(ui, &a.avatar, &a.name, dot.center(), 32.0),
            None => {
                ui.painter().circle_filled(dot.center(), 16.0, g.surf);
                paint_icon(ui, icon::YOU, dot.center(), 18.0, g.text);
            }
        }
        // It turns only under the pointer: turning always would draw the whole window all the time.
        let id = resp.id.with("ring");
        let mut turn = ui.data(|d| d.get_temp::<f32>(id)).unwrap_or(0.0);
        if resp.hovered() && !glass::tune().still {
            turn = (turn + ui.input(|i| i.stable_dt.min(0.05)) / 2.5).fract();
            ui.data_mut(|d| d.insert_temp(id, turn));
            ui.ctx().request_repaint();
        }
        let lit = ui.ctx().animate_bool(id, resp.hovered());
        ui.painter().add(typing::ring(dot.center(), turn, lit));
        let mut does = Does::Nothing;
        egui::Popup::menu(&resp).align(egui::RectAlign::BOTTOM_END).gap(8.0).show(|ui| {
            ui.set_width(264.0);
            ui.spacing_mut().item_spacing.y = 2.0;
            self.account_menu(ui, &g, &mut does);
        });
        match does {
            Does::Nothing => {}
            Does::Profile => {
                self.tune.on = false;
                self.go(Page::You);
            }
            Does::Use(n) => self.use_account(n),
            Does::Add => self.sign_in(),
            Does::Out => self.sign_out(),
        }
        rect.with_max_x(dot.left() - GAP)
    }

    fn account_menu(&self, ui: &mut Ui, g: &Glass, does: &mut Does) {
        let using = self.signed_in().then(crate::session::slot);
        for (n, a) in self.kept_accounts() {
            let on = using == Some(n);
            if row(ui, g, &a.name, if on { &a.handle } else { "" }, on, |ui, c| avatar(ui, &a.avatar, &a.name, c, 32.0)).clicked() {
                *does = if on { Does::Profile } else { Does::Use(Some(n)) };
                ui.close();
            }
        }
        let mut item = |ui: &mut Ui, icon: Icon, name: &str, then: Does| {
            if row(ui, g, tr(name), "", false, |ui, c| paint_icon(ui, icon, c, 20.0, g.text)).clicked() {
                *does = then;
                ui.close();
            }
        };
        if using.is_some() {
            item(ui, icon::YOU, "Guest", Does::Use(None));
        }
        if crate::session::free().is_some() {
            item(ui, icon::PLUS, if self.signing_in { "Signing in…" } else { "Add account" }, Does::Add);
        }
        if using.is_some() {
            ui.separator();
            item(ui, icon::YOU, "Your profile", Does::Profile);
            item(ui, icon::LEAVE, "Sign out", Does::Out);
        }
    }

    /// "Who's watching?": the accounts kept here, one more, and a guest, over the whole window.
    pub(super) fn who(&mut self, ui: &mut Ui, g: &Glass, win: Rect) {
        ui.painter().rect_filled(win, 0.0, g.base);
        let accounts = self.kept_accounts();
        let more = crate::session::free().is_some();
        let n = accounts.len() + usize::from(more) + 1;
        let step = ((win.width() - 60.0) / n as f32).min(196.0);
        let size = (step - 44.0).clamp(72.0, 148.0);
        let (left, y) = (win.center().x - step * (n - 1) as f32 / 2.0, win.center().y - 6.0);
        ui.painter().text(pos2(win.center().x, y - size / 2.0 - 84.0), Align2::CENTER_CENTER, tr("Who's watching?"), glass::semibold(32.0), g.text);
        let (mut does, mut gone) = (Does::Nothing, None);
        for i in 0..n {
            let at = pos2(left + step * i as f32, y);
            let who = accounts.get(i);
            let add = who.is_none() && more && i == accounts.len();
            let name = who.map_or_else(|| tr(if add { if self.signing_in { "Signing in…" } else { "Add account" } } else { "Guest" }).to_owned(), |a| a.1.name.clone());
            let r = Rect::from_center_size(at + vec2(0.0, 22.0), vec2(step - 8.0, size + 76.0));
            let resp = named(ui.interact(r, ui.scope_id().with(("who", i)), Sense::click()), &name).on_hover_cursor(CursorIcon::PointingHand);
            let k = ui.ctx().animate_bool_with_time(resp.id, resp.hovered() || resp.has_focus(), 0.15);
            let d = size * (1.0 + 0.05 * k);
            ui.painter().circle_stroke(at, d / 2.0 + 6.0, egui::Stroke::new(4.0, g.text.gamma_multiply(k)));
            if let Some((_, a)) = who {
                avatar(ui, &a.avatar, &a.name, at, d);
            } else {
                ui.painter().circle(at, d / 2.0, if k > 0.0 { g.hov } else { g.surf }, egui::Stroke::new(1.0, g.rim));
                paint_icon(ui, if add { icon::PLUS } else { icon::YOU }, at, d * 0.4, g.text);
            }
            let mut job = LayoutJob::simple_singleline(name, glass::semibold(17.0), glass::mix(g.weak, g.text, k));
            job.wrap = egui::text::TextWrapping::truncate_at_width(step - 12.0);
            let text = ui.painter().layout_job(job);
            ui.painter().galley(pos2(at.x - text.size().x / 2.0, y + size / 2.0 + 20.0), text, g.text);
            if let Some((n, _)) = who {
                egui::Popup::context_menu(&resp).show(|ui| {
                    if ui.button(tr("Sign out")).clicked() {
                        gone = Some(*n);
                    }
                });
            }
            if resp.clicked() {
                does = match who {
                    Some((n, _)) => Does::Use(Some(*n)),
                    None if add => Does::Add,
                    None => Does::Use(None),
                };
            }
        }
        if !accounts.is_empty() {
            ui.painter().text(pos2(win.center().x, win.bottom() - 44.0), Align2::CENTER_CENTER, tr("Right-click a profile to sign it out"), FontId::proportional(14.0), g.weak);
        }
        if let Some(n) = gone {
            self.sign_out_of(n);
            self.choosing = true;
        }
        match does {
            Does::Use(n) => self.use_account(n),
            Does::Add => self.sign_in(),
            _ if ui.input(|i| i.key_pressed(egui::Key::Escape)) => self.choosing = false,
            _ => {}
        }
    }

    /// Says `text` at the bottom of the window for a few seconds.
    pub(super) fn say(&mut self, text: impl Into<String>) {
        self.notice = Some((text.into(), self.ctx.input(|i| i.time)));
    }

    /// Looks for a newer version now and every minute while the app runs, minimised too.
    pub(super) fn watch_updates(&self) {
        let (http, tx, ctx) = (self.yt.http.clone(), self.tx.clone(), self.ctx.clone());
        tokio::spawn(async move {
            loop {
                let found = crate::update::check(&http).await;
                // Nothing new wakes no window.
                if !matches!(found, Ok(None)) {
                    if tx.send(Msg::Update(found, false)).is_err() {
                        return;
                    }
                    ctx.request_repaint();
                }
                tokio::time::sleep(crate::update::EVERY).await;
            }
        });
    }

    pub(super) fn check_update(&mut self, asked: bool) {
        self.updating = asked;
        let http = self.yt.http.clone();
        self.spawn(async move { Msg::Update(crate::update::check(&http).await, asked) });
    }

    pub(super) fn found_update(&mut self, found: anyhow::Result<Option<Update>>, asked: bool) {
        // The minute's own look must not end a download.
        if asked {
            self.updating = false;
        }
        match found {
            // Told once.
            Ok(Some(u)) if self.update.as_ref() == Some(&u) => {}
            Ok(Some(u)) if self.updating => drop(u),
            Ok(Some(u)) => {
                self.say(trf!("FHTube {} is out. Update in Settings.", u.version));
                self.update = Some(u);
            }
            Ok(None) if asked => self.say("This is the newest version."),
            Ok(None) => {}
            Err(e) if asked => self.say(trf!("Couldn't look for updates: {}", tr(&format!("{:#}", e)))),
            Err(e) => log::debug!("updates: {e:#}"),
        }
    }

    pub(super) fn install_update(&mut self, setup: anyhow::Result<std::path::PathBuf>) {
        match setup.and_then(|f| Ok(crate::update::install(&f)?)) {
            // Its installer opens the new one.
            Ok(()) => self.ctx.send_viewport_cmd(egui::ViewportCommand::Close),
            Err(e) => {
                self.updating = false;
                self.say(trf!("The update didn't work: {}", tr(&format!("{:#}", e))));
            }
        }
    }

    /// The version in Settings: looks for a newer one, or gets it.
    pub(super) fn update_button(&mut self, ui: &mut Ui, g: &Glass) {
        ui.add_enabled_ui(!self.updating, |ui| match &self.update {
            Some(u) if self.updating => drop(g.tonal(ui, None, &trf!("Downloading {}…", u.version))),
            Some(u) => {
                if g.main(ui, &trf!("Update to {}", u.version)).clicked() {
                    if !u.installs() {
                        return ui.ctx().open_url(egui::OpenUrl::new_tab(crate::update::PAGE));
                    }
                    let (u, http) = (u.clone(), self.yt.http.clone());
                    self.updating = true;
                    self.spawn(async move { Msg::Installer(u.download(&http).await) });
                }
            }
            None => {
                if g.tonal(ui, None, if self.updating { "Looking…" } else { "Check for updates" }).clicked() {
                    self.check_update(true);
                }
            }
        });
    }

    pub(super) fn show_notice(&mut self, ctx: &egui::Context) {
        const SHOWN: f64 = 5.0;
        let Some((text, at)) = &self.notice else { return };
        let left = SHOWN - (ctx.input(|i| i.time) - at);
        if left <= 0.0 {
            self.notice = None;
            return;
        }
        ctx.request_repaint_after(Duration::from_secs_f64(left));
        egui::Area::new(egui::Id::unique("notice")).order(egui::Order::Tooltip).anchor(Align2::CENTER_BOTTOM, vec2(0.0, -28.0)).interactable(false).show(ctx, |ui| {
            let g = Glass::of(ui);
            let text = ui.painter().layout(tr(text).to_owned(), glass::semibold(14.0), g.base, 480.0);
            let (rect, _) = ui.allocate_exact_size(text.size() + vec2(36.0, 22.0), Sense::hover());
            ui.painter().rect_filled(rect, 20.0, g.text);
            ui.painter().galley(rect.min + vec2(18.0, 11.0), text, g.base);
        });
    }
}
