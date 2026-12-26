//! Replay: the history told in a few animated pages, turned by the wheel, the arrows or a click.
//! Made anew each time from the account's history, or this computer's; nothing of it is kept.

use super::browse::picture;
use super::*;

/// Of the account's history, some 100 videos each.
const PAGES: usize = 40;
const WHITE: Color32 = Color32::WHITE;
const RED: Color32 = Color32::from_rgb(0xFF, 0x2B, 0x40);
const SOFT: Color32 = Color32::from_rgb(0xC9, 0xB3, 0xB6);

#[derive(Default)]
pub(super) struct Replay {
    asked: bool,
    story: Option<Result<Story, String>>,
    at: usize,
    /// Where the story stands between its pages, on its way to `at`.
    pos: f32,
    since: f64,
    /// What the wheel has turned since the last page.
    wheel: f32,
    /// The channel picked in the quiz, and when.
    guess: Option<(usize, f64)>,
}

#[derive(Debug, Default)]
pub(super) struct Story {
    films: usize,
    shorts: usize,
    secs: u64,
    /// The most watched first.
    channels: Vec<Channel>,
    longest: Option<(Video, u64)>,
    /// The words of the titles, the commonest first.
    words: Vec<(String, usize)>,
}

#[derive(Debug, Default)]
struct Channel {
    name: String,
    avatar: String,
    films: usize,
    secs: u64,
}

#[derive(Clone, Copy, Debug, PartialEq)]
enum Slide {
    Start,
    Minutes,
    Films,
    Race,
    Longest,
    Words,
    Quiz,
    Best,
    Kind,
    End,
}

/// Words that say nothing of a video.
const DULL: [&str; 30] = ["jest", "jako", "tylko", "czyli", "które", "który", "która", "przez", "nasz", "będzie", "może", "dlaczego", "official", "video", "music", "feat", "shorts", "odcinek", "część", "with", "this", "that", "from", "your", "what", "have", "youtube", "audio", "lyrics", "live"];

/// "1:02:03" in seconds; 0 for "LIVE" and the like.
fn seconds(length: &str) -> u64 {
    length.split(':').try_fold(0, |s, p| Some(s * 60 + p.parse::<u64>().ok()?)).unwrap_or(0)
}

fn story(videos: &[Video]) -> Story {
    let mut s = Story::default();
    let (mut seen, mut by, mut words) = (HashSet::new(), HashMap::<&str, Channel>::new(), HashMap::<String, usize>::new());
    for v in videos.iter().filter(|v| matches!(v.kind, Kind::Video | Kind::Short) && seen.insert(&v.id)) {
        let secs = seconds(&v.length);
        s.secs += secs;
        if v.is_short() { s.shorts += 1 } else { s.films += 1 }
        // Once a title: one that says a word five times is one title.
        let own: HashSet<String> = v.title.to_lowercase().split(|c: char| !c.is_alphanumeric()).filter(|w| w.chars().count() > 3 && w.chars().any(char::is_alphabetic) && !DULL.contains(w)).map(str::to_owned).collect();
        own.into_iter().for_each(|w| *words.entry(w).or_default() += 1);
        if !v.channel.is_empty() {
            let c = by.entry(&v.channel).or_default();
            (c.films, c.secs) = (c.films + 1, c.secs + secs);
            if c.avatar.is_empty() {
                (c.name, c.avatar) = (v.channel.clone(), v.avatar.clone());
            }
        }
        if s.longest.as_ref().is_none_or(|l| l.1 < secs) && secs > 0 {
            s.longest = Some((v.clone(), secs));
        }
    }
    s.words = words.into_iter().filter(|w| w.1 > 1).collect();
    s.words.sort_by(|a, b| b.1.cmp(&a.1).then(a.0.cmp(&b.0)));
    s.words.truncate(18);
    s.channels = by.into_values().collect();
    s.channels.sort_by(|a, b| b.films.cmp(&a.films).then(b.secs.cmp(&a.secs)).then(a.name.cmp(&b.name)));
    s
}

impl Story {
    fn slides(&self) -> Vec<Slide> {
        let mut s = vec![Slide::Start, Slide::Minutes, Slide::Films];
        if self.channels.len() > 1 {
            s.push(Slide::Race);
        }
        if self.longest.is_some() {
            s.push(Slide::Longest);
        }
        if self.words.len() > 5 {
            s.push(Slide::Words);
        }
        if self.channels.len() > 3 {
            s.push(Slide::Quiz);
        }
        if !self.channels.is_empty() {
            s.push(Slide::Best);
        }
        s.push(Slide::Kind);
        s.push(Slide::End);
        s
    }

    /// The quiz's four, the best among them, in an order that doesn't tell.
    fn four(&self) -> Vec<usize> {
        let mut four: Vec<usize> = (0..self.channels.len().min(4)).collect();
        four.sort_by_key(|i| self.channels[*i].name.bytes().fold(7u32, |h, b| h.wrapping_mul(31).wrapping_add(u32::from(b))));
        four
    }

    /// What kind of a viewer it tells of: a name and why.
    fn kind(&self) -> (&'static str, &'static str) {
        let all = (self.films + self.shorts).max(1);
        let top = self.channels.first().map_or(0, |c| c.films);
        if self.shorts * 2 > all {
            ("Sprinter", "Shorts one after the other: you like it quick")
        } else if self.secs / all as u64 > 25 * 60 {
            ("Film lover", "You sit down for the long ones and see them through")
        } else if top * 10 > all * 3 {
            ("Faithful fan", "You have your channel and you stay with it")
        } else if self.channels.len() * 2 > all {
            ("Explorer", "Always another channel, always something new")
        } else {
            ("Mixer", "A bit of everything, at any time")
        }
    }
}

/// 12 345, with a space that doesn't break.
fn number(n: u64) -> String {
    let s = n.to_string();
    let mut out = String::new();
    for (i, c) in s.chars().enumerate() {
        if i > 0 && (s.len() - i).is_multiple_of(3) {
            out.push('\u{a0}');
        }
        out.push(c);
    }
    out
}

/// 0 to 1 from `from` on, over `over` seconds, slowing down.
fn ease(t: f64, from: f64, over: f64) -> f32 {
    1.0 - (1.0 - ((t - from) / over).clamp(0.0, 1.0) as f32).powi(3)
}

/// Words in the middle, no wider than `w`; where they end.
fn words(ui: &Ui, text: &str, top: egui::Pos2, w: f32, font: FontId, ink: Color32) -> f32 {
    let mut job = LayoutJob::simple(text.to_owned(), font, ink, w);
    job.halign = Align::Center;
    let g = ui.painter().layout_job(job);
    let end = top.y + g.size().y;
    ui.painter().galley(top, g, ink);
    end
}

/// One line as large as fits in `w`, at most `size`.
fn large(ui: &Ui, text: &str, centre: egui::Pos2, w: f32, size: f32, ink: Color32) {
    let wide = ui.painter().layout_no_wrap(text.to_owned(), glass::bold(100.0), ink).size().x;
    let galley = ui.painter().layout_no_wrap(text.to_owned(), glass::bold((w / wide * 100.0).min(size)), Color32::PLACEHOLDER);
    let r = Rect::from_center_size(centre, galley.size());
    // White that turns red towards its foot, in bands: a text has one colour.
    let bands = (r.height() / 5.0).clamp(8.0, 40.0) as usize;
    for i in 0..bands {
        let y = |i: usize| egui::lerp(r.top() + r.height() * 0.18..=r.bottom() - r.height() * 0.14, i as f32 / bands as f32);
        let band = Rect::from_min_max(pos2(r.left() - 4.0, if i == 0 { r.top() } else { y(i) }), pos2(r.right() + 4.0, if i + 1 == bands { r.bottom() } else { y(i + 1) }));
        let k = i as f32 / (bands - 1) as f32;
        let c = glass::mix(WHITE, Color32::from_rgb(0xFF, 0x5A, 0x66), k * k * 0.95).gamma_multiply(f32::from(ink.a()) / 255.0);
        ui.painter().with_clip_rect(band.intersect(ui.clip_rect())).galley(r.min, galley.clone(), c);
    }
}

impl App {
    /// Asks for the history once, and again after another account came.
    fn tell_replay(&mut self) {
        self.replay_story = Replay { asked: true, ..Default::default() };
        if !self.signed_in() {
            self.told_replay(Ok(self.history.clone()));
            return;
        }
        let yt = self.yt.clone();
        self.spawn(async move {
            let got = async {
                let mut page = yt.feed("FEhistory").await?;
                let mut all = std::mem::take(&mut page.items);
                for _ in 1..PAGES {
                    let Some(next) = page.cont.take() else { break };
                    match yt.browse_more(&next).await {
                        Ok(p) if !p.items.is_empty() => page = p,
                        // What came is enough for a story.
                        _ => break,
                    }
                    all.append(&mut page.items);
                }
                Ok(all)
            };
            Msg::Replay(got.await)
        });
    }

    pub(super) fn told_replay(&mut self, got: anyhow::Result<Vec<Video>>) {
        self.replay_story.story = Some(match got {
            Ok(v) => {
                let s = story(&v);
                if s.films + s.shorts < 5 { Err(tr("There is too little in your watch history yet. Watch something and come back!").to_owned()) } else { Ok(s) }
            }
            Err(e) => Err(trf!("Couldn't read your history: {}", tr(&format!("{:#}", e)))),
        });
        self.replay_story.since = self.ctx.input(|i| i.time);
    }

    pub(super) fn replay_page(&mut self, ui: &mut Ui) {
        if !self.replay_story.asked {
            self.tell_replay();
        }
        let (area, now, g) = (ui.max_rect(), ui.input(|i| i.time), Glass::of(ui));
        let area = area.shrink2(vec2(0.0, 12.0));
        ui.painter().rect_filled(area, 24.0, Color32::from_rgb(0x07, 0x02, 0x03));
        let clip = ui.clip_rect();
        ui.set_clip_rect(area);
        // Two slow lights; with less motion they stand still.
        let drift = if glass::tune().still { 0.0 } else { now as f32 * 0.25 + self.replay_story.at as f32 };
        motion::light(ui.painter(), area.center() + vec2(area.width() * 0.4 * drift.cos(), area.height() * 0.45 * (drift * 0.8).sin()), area.width() * 0.55, Color32::from_rgba_unmultiplied(0xE0, 0x10, 0x28, 95));
        motion::light(ui.painter(), area.center() - vec2(area.width() * 0.42 * (drift * 0.7).cos(), area.height() * 0.4 * drift.sin()), area.width() * 0.45, Color32::from_rgba_unmultiplied(0xFF, 0x6A, 0x20, 45));
        if !glass::tune().still {
            ui.ctx().request_repaint();
        }
        let again = match &self.replay_story.story {
            None => {
                loader::paint(ui, glass::tune().loader, Rect::from_center_size(area.center(), vec2(56.0, 56.0)), true);
                words(ui, tr("Reading your history…"), area.center() + vec2(0.0, 52.0), area.width() - 60.0, FontId::proportional(15.0), SOFT);
                false
            }
            Some(Err(e)) => {
                words(ui, e, area.center() - vec2(0.0, 40.0), area.width().min(560.0) - 60.0, glass::semibold(18.0), WHITE);
                self.replay_button(ui, &g, area, "Try again")
            }
            Some(Ok(s)) => {
                let slides = s.slides();
                let last = slides.len() - 1;
                let at = self.replay_story.at.min(last);
                let r = &self.replay_story;
                let (pos, since) = (r.pos, r.since);
                let mut act = Act::None;
                // The one on show, and the one that comes or goes.
                for i in [pos.floor() as usize, pos.ceil() as usize].into_iter().filter(|i| *i <= last).collect::<std::collections::BTreeSet<_>>() {
                    let off = i as f32 - pos;
                    let place = area.translate(vec2(0.0, off * area.height()));
                    let t = if glass::tune().still || i != at { 99.0 } else { now - since };
                    let mut child = ui.new_child(UiBuilder::new().id_salt(("slide", i)).max_rect(place));
                    child.set_clip_rect(area);
                    child.multiply_opacity(1.0 - 0.8 * off.abs());
                    if let a @ (Act::Guess(_) | Act::Confetti) = self.replay_slide(&mut child, place, slides[i], s, t) {
                        act = a;
                    }
                    if act == Act::Confetti && i == at {
                        confetti(ui, area, now - since - 0.9);
                    }
                }
                // Where in the story: a line for each page, which leads there.
                let mut next = None;
                for i in 0..=last {
                    let c = pos2(area.right() - 22.0, area.center().y + (i as f32 - last as f32 / 2.0) * 20.0);
                    let near = 1.0 - (i as f32 - pos).abs().min(1.0);
                    let resp = named(ui.interact(Rect::from_center_size(c, vec2(24.0, 20.0)), ui.scope_id().with(("dot", i)), Sense::click()), &format!("{}", i + 1)).on_hover_cursor(CursorIcon::PointingHand);
                    let k = if resp.hovered() { 1.5 } else { 1.0 };
                    ui.painter().rect_filled(Rect::from_center_size(c, vec2(4.0 * k, 6.0 + 11.0 * near)), 3.0, glass::mix(Color32::from_rgb(0x70, 0x5C, 0x60), RED, near));
                    if resp.clicked() {
                        next = Some(i);
                    }
                }
                let button = self.replay_button(ui, &g, area, if at == last { "Once more" } else { "Next" });
                let (down, up, wheel) = ui.input_mut(|i| {
                    let mut any = |k: &[Key]| k.iter().any(|k| i.consume_key(egui::Modifiers::NONE, *k));
                    let (down, up) = (any(&[Key::PageDown, Key::ArrowDown, Key::ArrowRight, Key::Enter, Key::Space]), any(&[Key::PageUp, Key::ArrowUp, Key::ArrowLeft]));
                    (down, up, i.smooth_scroll_delta().y)
                });
                let r = &mut self.replay_story;
                if let Act::Guess(i) = act {
                    r.guess = Some((i, now));
                }
                // One turn of the wheel is one page, however far it glides on.
                r.wheel = if now - r.since < 0.55 || wheel == 0.0 { 0.0 } else { r.wheel + wheel };
                let next = next.or((down || button && at < last || r.wheel < -40.0).then_some(at + 1)).filter(|n| *n <= last);
                let next = next.or((up || r.wheel > 40.0).then_some(at.wrapping_sub(1)).filter(|n| *n < last));
                if let Some(n) = next.filter(|n| *n != at) {
                    (r.at, r.since, r.wheel) = (n, now + 0.12, 0.0);
                }
                // A spring without a bounce, the same at any rate of frames.
                let dt = ui.input(|i| i.stable_dt.min(0.05));
                r.pos = if glass::tune().still || (r.pos - r.at as f32).abs() < 0.001 { r.at as f32 } else { r.at as f32 + (r.pos - r.at as f32) * (-9.0 * dt).exp() };
                if (r.pos - r.at as f32).abs() > 1.0 {
                    r.pos = r.at as f32 - (r.at as f32 - r.pos).signum();
                }
                button && at == last
            }
        };
        if again {
            self.tell_replay();
        }
        ui.set_clip_rect(clip);
    }

    fn replay_button(&self, ui: &mut Ui, g: &Glass, area: Rect, label: &str) -> bool {
        let r = Rect::from_center_size(pos2(area.center().x, area.bottom() - 46.0), vec2(180.0, 44.0));
        let mut child = ui.new_child(UiBuilder::new().id_salt("replay-next").max_rect(r).layout(Layout::top_down(Align::Center)));
        g.main(&mut child, label).clicked()
    }

    fn replay_slide(&self, ui: &mut Ui, area: Rect, slide: Slide, s: &Story, t: f64) -> Act {
        let mut act = Act::None;
        let (c, w) = (area.center(), (area.width() - 110.0).min(820.0));
        let title = |text: &str| words(ui, text, pos2(c.x, area.top() + 34.0 + 24.0 * (1.0 - ease(t, 0.0, 0.6))), w, glass::bold(28.0), WHITE.gamma_multiply(ease(t, 0.0, 0.5)));
        let below = |text: &str, y: f32| words(ui, text, pos2(c.x, y), w, FontId::proportional(17.0), SOFT.gamma_multiply(ease(t, 1.3, 0.7)));
        let count = |n: u64| number((n as f64 * f64::from(ease(t, 0.2, 1.6))).round() as u64);
        let high = area.height();
        match slide {
            Slide::Start => {
                let name = self.account.as_ref().map(|a| a.name.split(' ').next().unwrap_or_default().to_owned()).unwrap_or_default();
                title(&if name.is_empty() { tr("Your history on YouTube").to_owned() } else { trf!("{}, this is your history on YouTube", name) });
                let k = ease(t, 0.15, 0.9);
                motion::light(ui.painter(), c, 260.0 * k, Color32::from_rgba_unmultiplied(0xFF, 0x2B, 0x40, 90));
                large(ui, "Replay", c, w, high * 0.36 * (0.7 + 0.3 * k), WHITE.gamma_multiply(k));
            }
            Slide::Minutes => {
                title(tr("So many minutes flew by on YouTube"));
                large(ui, &count(s.secs / 60), c - vec2(0.0, 10.0), w, high * 0.34, WHITE);
                let y = below(&trf!("That is about {} hours without a break", number(s.secs / 3600)), c.y + high * 0.17);
                below(tr("Counted from how long the videos are"), y + 6.0);
            }
            Slide::Films => {
                title(tr("All this is in your history"));
                for (i, (n, what)) in [(s.films, "Videos"), (s.shorts, "Shorts")].into_iter().enumerate() {
                    let x = c.x + (i as f32 - 0.5) * w * 0.5;
                    let card = Rect::from_center_size(pos2(x, c.y + 60.0 * (1.0 - ease(t, 0.1 + 0.15 * i as f64, 0.7))), vec2(w * 0.47, high * 0.42));
                    ui.painter().rect(card, 28.0, Color32::from_white_alpha(16), egui::Stroke::new(1.0, Color32::from_white_alpha(60)), egui::StrokeKind::Inside);
                    large(ui, &count(n as u64), card.center() - vec2(0.0, 14.0), card.width() - 48.0, 84.0, if i == 0 { WHITE } else { RED });
                    ui.painter().text(pos2(x, card.bottom() - 34.0), Align2::CENTER_CENTER, tr(what), glass::semibold(17.0), SOFT);
                }
            }
            Slide::Race => {
                let top = title(tr("The race for your attention")) + 22.0;
                let row = ((area.bottom() - 90.0 - top) / 5.0).min(82.0);
                let most = s.channels[0].films as f32;
                for (i, ch) in s.channels.iter().take(5).enumerate() {
                    let y = top + row * i as f32;
                    let k = ease(t, 0.2 + 0.1 * i as f64, 1.6);
                    ui.painter().text(pos2(c.x - w / 2.0, y + 10.0), Align2::LEFT_CENTER, format!("{}. {}", i + 1, ch.name), glass::semibold(15.0), WHITE);
                    ui.painter().text(pos2(c.x + w / 2.0, y + 10.0), Align2::RIGHT_CENTER, number(ch.films as u64), glass::semibold(15.0), SOFT);
                    let bar = Rect::from_min_size(pos2(c.x - w / 2.0, y + 22.0), vec2(w, (row - 34.0).max(10.0)));
                    let r = bar.height() / 2.0;
                    ui.painter().rect_filled(bar, r, Color32::from_white_alpha(18));
                    let full = bar.with_max_x(bar.left() + (bar.width() * k * ch.films as f32 / most).max(bar.height()));
                    ui.painter().rect_filled(full, r, if i == 0 { RED } else { RED.gamma_multiply(0.5) });
                    avatar(ui, &ch.avatar, &ch.name, pos2(full.right() - r, full.center().y), bar.height() - 4.0);
                }
            }
            Slide::Longest => {
                let top = title(tr("The longest one")) + 20.0;
                let Some((v, secs)) = &s.longest else { return act };
                let k = ease(t, 0.15, 0.9);
                let wide = w.min((area.bottom() - 200.0 - top).max(90.0) * 16.0 / 9.0) * (0.85 + 0.15 * k);
                let r = Rect::from_center_size(pos2(c.x, top + wide * 9.0 / 32.0), vec2(wide, wide * 9.0 / 16.0));
                motion::light(ui.painter(), r.center(), wide * 0.75, Color32::from_rgba_unmultiplied(0xFF, 0x2B, 0x40, 70));
                let (url, uv) = v.thumb_at(wide * ui.ctx().pixels_per_point());
                picture(ui, &url, uv, r, 22);
                let y = words(ui, &v.title, pos2(c.x, r.bottom() + 16.0), w, glass::semibold(18.0), WHITE.gamma_multiply(k));
                below(&format!("{}  ·  {}", v.channel, trf!("{} minutes", number(secs / 60))), y + 6.0);
            }
            Slide::Words => {
                let top = title(tr("Words from the titles you clicked")) + 20.0;
                let most = s.words[0].1 as f32;
                let (mut x, mut y, mut line) = (0.0, top, Vec::<(std::sync::Arc<egui::Galley>, f32, usize)>::new());
                let put = |line: &mut Vec<(std::sync::Arc<egui::Galley>, f32, usize)>, wide: f32, y: f32| {
                    let high = line.iter().map(|l| l.0.size().y).fold(0.0, f32::max);
                    for (g, x, i) in line.drain(..) {
                        let k = ease(t, 0.15 + 0.06 * i as f64, 0.6);
                        let at = pos2(c.x - wide / 2.0 + x, y + (high - g.size().y) / 2.0 + 26.0 * (1.0 - k));
                        let ink = [RED, WHITE, Color32::from_rgb(0xFF, 0x9A, 0x62), SOFT][i % 4];
                        ui.painter().galley(at, g, ink.gamma_multiply(k));
                    }
                    high
                };
                for (i, (word, n)) in s.words.iter().enumerate() {
                    let g = ui.painter().layout_no_wrap(word.clone(), glass::bold(20.0 + 40.0 * *n as f32 / most), Color32::PLACEHOLDER);
                    if x + g.size().x > w && !line.is_empty() {
                        y += put(&mut line, x - 22.0, y) + 4.0;
                        x = 0.0;
                        if y > area.bottom() - 150.0 {
                            break;
                        }
                    }
                    let wide = g.size().x;
                    line.push((g, x, i));
                    x += wide + 22.0;
                }
                if !line.is_empty() {
                    put(&mut line, x - 22.0, y);
                }
            }
            Slide::Quiz => {
                let top = title(tr("Guess: which channel did you watch the most?")) + 26.0;
                let four = s.four();
                let (cw, ch) = ((w - 16.0) / 2.0, ((area.bottom() - 110.0 - top - 16.0) / 2.0).min(170.0));
                for (n, i) in four.into_iter().enumerate() {
                    let ch_of = &s.channels[i];
                    let k = ease(t, 0.1 + 0.08 * n as f64, 0.6);
                    let r = Rect::from_min_size(pos2(c.x - w / 2.0 + (cw + 16.0) * (n % 2) as f32, top + (ch + 16.0) * (n / 2) as f32 + 40.0 * (1.0 - k)), vec2(cw, ch));
                    let resp = named(ui.interact(r, ui.scope_id().with(("quiz", n)), Sense::click()), &ch_of.name).on_hover_cursor(CursorIcon::PointingHand);
                    let told = self.replay_story.guess;
                    let right = told.is_some() && i == 0;
                    let wrong = told.is_some_and(|g| g.0 == i) && i != 0;
                    let over = ui.ctx().animate_bool_with_time(resp.id, resp.hovered() || right, 0.18);
                    let r = r.expand(3.0 * over);
                    if right {
                        motion::light(ui.painter(), r.center(), cw * 0.8, RED.gamma_multiply(0.4));
                    }
                    let fill = if right { RED.gamma_multiply(0.75) } else { Color32::from_white_alpha(14 + (16.0 * over) as u8) };
                    ui.painter().rect(r, 24.0, fill, egui::Stroke::new(1.0, Color32::from_white_alpha(if wrong { 20 } else { 70 })), egui::StrokeKind::Inside);
                    let ink = if told.is_some() && !right { WHITE.gamma_multiply(0.45) } else { WHITE };
                    avatar(ui, &ch_of.avatar, &ch_of.name, pos2(r.left() + 54.0, r.center().y), 64.0);
                    let mut job = LayoutJob::simple(ch_of.name.clone(), glass::semibold(18.0), ink, cw - 120.0);
                    job.wrap.max_rows = 2;
                    let g = ui.painter().layout_job(job);
                    ui.painter().galley(pos2(r.left() + 100.0, r.center().y - g.size().y / 2.0 - if told.is_some() { 10.0 } else { 0.0 }), g.clone(), ink);
                    if told.is_some() {
                        ui.painter().text(pos2(r.left() + 100.0, r.center().y + g.size().y / 2.0 - 4.0), Align2::LEFT_TOP, trf!("Videos: {}", number(ch_of.films as u64)), FontId::proportional(13.0), ink);
                    } else if resp.clicked() {
                        act = Act::Guess(i);
                    }
                }
                if let Some((i, _)) = self.replay_story.guess {
                    words(ui, tr(if i == 0 { "That's it! You know yourself" } else { "Not this time. Surprised?" }), pos2(c.x, area.bottom() - 100.0), w, glass::semibold(16.0), WHITE);
                }
            }
            Slide::Kind => {
                title(tr("Your viewer card"));
                let (name, why) = s.kind();
                // It turns over once, from its back to its face.
                let k = ease(t, 0.3, 1.0);
                let turn = (k * std::f32::consts::PI - std::f32::consts::PI).cos().abs().max(0.02);
                let card = Rect::from_center_size(c + vec2(0.0, 4.0), vec2(330.0 * turn, (high * 0.6).min(420.0)));
                motion::light(ui.painter(), c, card.height() * 0.95, Color32::from_rgba_unmultiplied(0xFF, 0x2B, 0x40, (110.0 * k) as u8));
                ui.painter().rect(card, 28.0, Color32::from_rgb(0x24, 0x0A, 0x10), egui::Stroke::new(1.5, Color32::from_white_alpha(110)), egui::StrokeKind::Inside);
                glass::fade(ui.painter(), card.with_max_y(card.center().y), 28.0, Color32::from_white_alpha(28), Color32::TRANSPARENT);
                if k > 0.5 {
                    let face = ((k - 0.5) * 2.0).powi(2);
                    let at = pos2(c.x, card.top() + card.height() * 0.3);
                    for (i, r) in [62.0, 48.0, 34.0].into_iter().enumerate() {
                        let turn = if glass::tune().still { 0.0 } else { t as f32 * (0.5 + 0.3 * i as f32) };
                        let arc: Vec<egui::Pos2> = (0..=36).map(|a| turn + a as f32 / 36.0 * 4.4 + i as f32).map(|a| at + r * vec2(a.cos(), a.sin())).collect();
                        ui.painter().line(arc, egui::Stroke::new(5.0, [RED, Color32::from_rgb(0xFF, 0x7A, 0x45), WHITE][i].gamma_multiply(face)));
                    }
                    let y = words(ui, tr(name), pos2(c.x, card.top() + card.height() * 0.54), 290.0 * turn, glass::bold(32.0), WHITE.gamma_multiply(face));
                    words(ui, tr(why), pos2(c.x, y + 8.0), 270.0 * turn, FontId::proportional(15.0), SOFT.gamma_multiply(face));
                }
            }
            Slide::Best => {
                act = Act::Confetti;
                title(tr("Your number one channel"));
                let ch = &s.channels[0];
                let k = ease(t, 0.3, 0.9);
                motion::light(ui.painter(), c - vec2(0.0, 30.0), 280.0 * k, Color32::from_rgba_unmultiplied(0xFF, 0x2B, 0x40, 110));
                let size = (high * 0.34).min(220.0) * k.max(0.05);
                ui.painter().circle_filled(c - vec2(0.0, 30.0), size / 2.0 + 5.0, RED);
                avatar(ui, &ch.avatar, &ch.name, c - vec2(0.0, 30.0), size);
                let y = words(ui, &ch.name, pos2(c.x, c.y + high * 0.17), w, glass::bold(30.0), WHITE.gamma_multiply(k));
                below(&trf!("Videos watched: {}, about {} min", number(ch.films as u64), number(ch.secs / 60)), y + 4.0);
            }
            Slide::End => {
                let top = title(tr("Your Replay in one place")) + 24.0;
                let box_h = ((area.bottom() - 100.0 - top) * 0.3).min(110.0);
                let facts = [(s.secs / 60, "minutes"), (s.films as u64, "Videos"), (s.shorts as u64, "Shorts"), (s.channels.len() as u64, "Channels")];
                for (i, (n, what)) in facts.into_iter().enumerate() {
                    let cw = (w - 36.0) / 4.0;
                    let k = ease(t, 0.1 * i as f64, 0.6);
                    let r = Rect::from_min_size(pos2(c.x - w / 2.0 + (cw + 12.0) * i as f32, top + 40.0 * (1.0 - k)), vec2(cw, box_h));
                    ui.painter().rect(r, 22.0, Color32::from_white_alpha(16), egui::Stroke::new(1.0, Color32::from_white_alpha(60)), egui::StrokeKind::Inside);
                    large(ui, &count(n), r.center() - vec2(0.0, 10.0), cw - 24.0, 36.0, WHITE);
                    ui.painter().text(pos2(r.center().x, r.bottom() - 18.0), Align2::CENTER_CENTER, tr(what), FontId::proportional(13.0), SOFT);
                }
                let row = ((area.bottom() - 90.0 - top - box_h - 20.0) / 5.0).min(44.0);
                for (i, ch) in s.channels.iter().take(5).enumerate() {
                    let y = top + box_h + 20.0 + row * (i as f32 + 0.5);
                    let ink = WHITE.gamma_multiply(ease(t, 0.5 + 0.1 * i as f64, 0.5));
                    ui.painter().text(pos2(c.x - w / 2.0 + 4.0, y), Align2::LEFT_CENTER, i + 1, glass::bold(18.0), RED);
                    avatar(ui, &ch.avatar, &ch.name, pos2(c.x - w / 2.0 + 48.0, y), (row - 8.0).max(8.0));
                    ui.painter().text(pos2(c.x - w / 2.0 + 78.0, y), Align2::LEFT_CENTER, &ch.name, glass::semibold(16.0), ink);
                }
            }
        }
        act
    }
}

/// What a page asks for.
#[derive(Clone, Copy, PartialEq)]
enum Act {
    None,
    Confetti,
    Guess(usize),
}

/// Paper from above, for some seconds.
fn confetti(ui: &Ui, area: Rect, t: f64) {
    if !(0.0..5.0).contains(&t) || glass::tune().still {
        return;
    }
    let (t, p) = (t as f32, ui.painter());
    for i in 0..110u32 {
        let n = |k: u32| (i.wrapping_mul(2_654_435_761).rotate_left(k * 5) >> 12 & 0x3FF) as f32 / 1023.0;
        let y = area.top() - 30.0 - 260.0 * n(1) + t * (190.0 + 170.0 * n(2));
        let at = pos2(area.left() + area.width() * n(3) + 26.0 * (t * (1.5 + n(4)) + 6.0 * n(5)).sin(), y);
        let ink = [RED, WHITE, Color32::from_rgb(0xFF, 0x9A, 0x62), Color32::from_rgb(0xFF, 0xC3, 0x40)][i as usize % 4].gamma_multiply((5.0 - t).min(1.0));
        let (a, half) = (t * (2.0 + 3.0 * n(6)) + i as f32, vec2(5.0, 2.6 * (t * 5.0 + i as f32).cos().abs().max(0.2)));
        let (sin, cos) = a.sin_cos();
        let corner = |x: f32, y: f32| at + vec2(x * half.x * cos - y * half.y * sin, x * half.x * sin + y * half.y * cos);
        p.add(egui::Shape::convex_polygon(vec![corner(-1.0, -1.0), corner(1.0, -1.0), corner(1.0, 1.0), corner(-1.0, 1.0)], ink, egui::Stroke::NONE));
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn history() -> Vec<Video> {
        let names = ["Kuchnia Bez Granic", "Dokumenty o Kosmosie", "Szachy Codziennie", "Gramy Razem", "Rower i Góry", "Jazz po Zmroku"];
        (0..400).map(|i| Video { id: format!("v{i}"), title: format!("Film {} {}", ["góry", "szachy", "kosmos", "kuchnia"][i % 4], ["zimą", "nocą", "powoli"][i % 3]), channel: names[(i * i % 23) % 6].into(), length: format!("{}:{:02}", 3 + i % 41, i % 60), short: i % 4 == 0, ..Default::default() }).collect()
    }

    #[test]
    fn figures_add_up() {
        assert_eq!([seconds("1:02:03"), seconds("0:45"), seconds("LIVE"), seconds("")], [3723, 45, 0, 0]);
        assert_eq!(number(1234567), "1\u{a0}234\u{a0}567");
        let mut all = history();
        all.extend(history()); // watched twice, told once
        let s = story(&all);
        assert_eq!((s.films, s.shorts), (300, 100));
        assert_eq!(s.channels.iter().map(|c| c.films).sum::<usize>(), 400);
        assert!(s.channels.is_sorted_by(|a, b| a.films >= b.films));
        assert_eq!(s.longest.as_ref().unwrap().1, all.iter().map(|v| seconds(&v.length)).max().unwrap());
        assert_eq!(story(&[]).slides(), [Slide::Start, Slide::Minutes, Slide::Films, Slide::Kind, Slide::End]);
        assert_eq!((s.words[0].0.as_str(), s.words.len()), ("film", 8));
        assert!(s.four().contains(&0) && s.four().len() == 4);
    }

    /// Turned to its end by keys and back, at a few sizes of the window.
    #[test]
    fn it_is_told_to_the_end() {
        let rt = tokio::runtime::Builder::new_current_thread().build().unwrap();
        let _enter = rt.enter();
        for size in [vec2(600.0, 420.0), vec2(1360.0, 860.0), vec2(2400.0, 1200.0)] {
            let ctx = egui::Context::default();
            let mut app = App::new(&eframe::CreationContext::_new_kittest(ctx.clone()));
            app.history = history();
            let mut time = 0.0;
            let mut frame = |app: &mut App, key: Option<Key>| {
                time += 1.0;
                let events = key.into_iter().flat_map(|key| [true, false].map(|pressed| egui::Event::Key { key, physical_key: None, pressed, repeat: false, modifiers: Default::default() })).collect();
                ctx.run_ui(egui::RawInput { time: Some(time), screen_rect: Some(Rect::from_min_size(pos2(0.0, 0.0), size)), events, ..Default::default() }, |ui| app.replay_page(ui)).textures_delta.clear();
            };
            frame(&mut app, None);
            let last = app.replay_story.story.as_ref().unwrap().as_ref().unwrap().slides().len() - 1;
            assert_eq!(last, 9);
            for i in 1..=last + 2 {
                frame(&mut app, Some(Key::PageDown));
                frame(&mut app, None);
                assert_eq!(app.replay_story.at, i.min(last));
            }
            frame(&mut app, Some(Key::PageUp));
            assert_eq!(app.replay_story.at, last - 1);
        }
    }
}
