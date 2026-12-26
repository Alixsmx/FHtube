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
    since: f64,
    /// What the wheel has turned since the last page.
    wheel: f32,
}

#[derive(Debug, Default)]
pub(super) struct Story {
    films: usize,
    shorts: usize,
    secs: u64,
    /// The most watched first.
    channels: Vec<Channel>,
    longest: Option<(Video, u64)>,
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
    Best,
    End,
}

/// "1:02:03" in seconds; 0 for "LIVE" and the like.
fn seconds(length: &str) -> u64 {
    length.split(':').try_fold(0, |s, p| Some(s * 60 + p.parse::<u64>().ok()?)).unwrap_or(0)
}

fn story(videos: &[Video]) -> Story {
    let mut s = Story::default();
    let (mut seen, mut by) = (HashSet::new(), HashMap::<&str, Channel>::new());
    for v in videos.iter().filter(|v| matches!(v.kind, Kind::Video | Kind::Short) && seen.insert(&v.id)) {
        let secs = seconds(&v.length);
        s.secs += secs;
        if v.is_short() { s.shorts += 1 } else { s.films += 1 }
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
        if !self.channels.is_empty() {
            s.push(Slide::Best);
        }
        s.push(Slide::End);
        s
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

/// A light that fades out to nothing at `r`.
fn light(ui: &Ui, c: egui::Pos2, r: f32, colour: Color32) {
    let mut m = egui::Mesh::default();
    m.colored_vertex(c, colour);
    for i in 0..=48u32 {
        let a = i as f32 / 48.0 * std::f32::consts::TAU;
        m.colored_vertex(c + r * vec2(a.cos(), a.sin()), Color32::TRANSPARENT);
        if i > 0 {
            m.add_triangle(0, i, i + 1);
        }
    }
    ui.painter().add(m);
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
    ui.painter().text(centre, Align2::CENTER_CENTER, text, glass::bold((w / wide * 100.0).min(size)), ink);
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
        light(ui, area.center() + vec2(area.width() * 0.4 * drift.cos(), area.height() * 0.45 * (drift * 0.8).sin()), area.width() * 0.55, Color32::from_rgba_unmultiplied(0xE0, 0x10, 0x28, 95));
        light(ui, area.center() - vec2(area.width() * 0.42 * (drift * 0.7).cos(), area.height() * 0.4 * drift.sin()), area.width() * 0.45, Color32::from_rgba_unmultiplied(0xFF, 0x6A, 0x20, 45));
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
                let t = if glass::tune().still { 99.0 } else { now - self.replay_story.since };
                self.replay_slide(ui, area, slides[at], s, t);
                // Where in the story: a line for each page.
                for i in 0..=last {
                    let y = area.center().y + (i as f32 - last as f32 / 2.0) * 18.0;
                    ui.painter().rect_filled(Rect::from_center_size(pos2(area.right() - 22.0, y), vec2(4.0, if i == at { 16.0 } else { 6.0 })), 2.0, if i == at { RED } else { Color32::from_white_alpha(70) });
                }
                let button = self.replay_button(ui, &g, area, if at == last { "Once more" } else { "Next" });
                let (down, up, wheel) = ui.input(|i| {
                    let any = |k: &[Key]| k.iter().any(|k| i.key_pressed(*k));
                    (any(&[Key::PageDown, Key::Enter]), any(&[Key::PageUp]), i.smooth_scroll_delta().y)
                });
                let r = &mut self.replay_story;
                r.wheel = if now - r.since < 0.5 { 0.0 } else { r.wheel + wheel };
                let next = (down || button && at < last || r.wheel < -60.0).then_some(at + 1).filter(|n| *n <= last);
                let next = next.or((up || r.wheel > 60.0).then_some(at.wrapping_sub(1)).filter(|n| *n < last));
                if let Some(n) = next {
                    (r.at, r.since, r.wheel) = (n, now, 0.0);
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

    fn replay_slide(&self, ui: &Ui, area: Rect, slide: Slide, s: &Story, t: f64) {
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
                light(ui, c, 260.0 * k, Color32::from_rgba_unmultiplied(0xFF, 0x2B, 0x40, 90));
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
                let Some((v, secs)) = &s.longest else { return };
                let k = ease(t, 0.15, 0.9);
                let wide = w.min((area.bottom() - 200.0 - top).max(90.0) * 16.0 / 9.0) * (0.85 + 0.15 * k);
                let r = Rect::from_center_size(pos2(c.x, top + wide * 9.0 / 32.0), vec2(wide, wide * 9.0 / 16.0));
                light(ui, r.center(), wide * 0.75, Color32::from_rgba_unmultiplied(0xFF, 0x2B, 0x40, 70));
                let (url, uv) = v.thumb_at(wide * ui.ctx().pixels_per_point());
                picture(ui, &url, uv, r, 22);
                let y = words(ui, &v.title, pos2(c.x, r.bottom() + 16.0), w, glass::semibold(18.0), WHITE.gamma_multiply(k));
                below(&format!("{}  ·  {}", v.channel, trf!("{} minutes", number(secs / 60))), y + 6.0);
            }
            Slide::Best => {
                title(tr("Your number one channel"));
                let ch = &s.channels[0];
                let k = ease(t, 0.3, 0.9);
                light(ui, c - vec2(0.0, 30.0), 280.0 * k, Color32::from_rgba_unmultiplied(0xFF, 0x2B, 0x40, 110));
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
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn history() -> Vec<Video> {
        let names = ["Kuchnia Bez Granic", "Dokumenty o Kosmosie", "Szachy Codziennie", "Gramy Razem", "Rower i Góry", "Jazz po Zmroku"];
        (0..400).map(|i| Video { id: format!("v{i}"), title: format!("Film numer {i}"), channel: names[(i * i % 23) % 6].into(), length: format!("{}:{:02}", 3 + i % 41, i % 60), short: i % 4 == 0, ..Default::default() }).collect()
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
        assert_eq!(story(&[]).slides(), [Slide::Start, Slide::Minutes, Slide::Films, Slide::End]);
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
            assert_eq!(last, 6);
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
