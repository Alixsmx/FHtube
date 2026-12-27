//! What moves: the app's opening, the way from page to page, and what drifts behind the pages.

use super::*;

/// How the app opens.
pub(super) const INTROS: [&str; 6] = ["FH", "Gleam", "Curtain", "Zoom in", "Rings", "Off"];
/// How a page comes.
pub(super) const TURNS: [&str; 5] = ["Rise", "Slide", "Fade", "Drop", "Off"];
/// How long that takes, in seconds.
pub(super) const PACES: [(&str, f64); 3] = [("Calm", 0.45), ("Normal", 0.3), ("Quick", 0.18)];
/// What drifts behind the pages.
pub(super) const SKIES: [&str; 5] = ["Off", "Aurora", "Stars", "Snow", "Bubbles"];

const LASTS: f64 = 1.5;
/// F and H, which are apart in the split alone, in the logo's own numbers; and the lean of its strokes.
const F: [(f32, f32); 16] = [(295.0, 153.2), (291.1, 153.8), (287.6, 154.8), (284.3, 156.3), (281.4, 158.3), (278.7, 160.9), (274.1, 167.3), (183.5, 373.3), (241.9, 349.4), (271.1, 283.4), (321.2, 281.1), (347.6, 240.8), (289.1, 240.8), (309.6, 197.0), (417.0, 195.2), (444.9, 153.2)];
const H: [(f32, f32); 12] = [(494.5, 154.4), (457.2, 238.5), (413.4, 239.1), (426.3, 208.7), (372.0, 234.9), (320.0, 342.9), (365.6, 340.6), (394.2, 279.2), (440.9, 278.7), (414.6, 338.3), (460.1, 335.3), (546.5, 136.9)];
const LEAN: f32 = 0.44;
/// The letters' way in and their rest, in seconds, before they part; and how far the curtain's sides trail.
const MEET: f64 = 0.73;
const TRAILS: f32 = 0.24;
const MARK: (&str, &[u8]) = ("bytes://fh-mark.png", include_bytes!("../../assets/mark.png"));
/// Its width to its height.
const SHAPE: f32 = 23.0 / 15.0;

/// 0 to 1, slowing down.
pub(super) fn out(t: f64) -> f32 {
    1.0 - (1.0 - t.clamp(0.0, 1.0) as f32).powi(4)
}

/// 0 to 1, gently at both ends.
fn soft(t: f32) -> f32 {
    let (a, b) = (t.clamp(0.0, 1.0).powf(2.4), (1.0 - t.clamp(0.0, 1.0)).powf(2.4));
    a / (a + b)
}

/// 0 to 1, slow at both ends.
fn inout(t: f64) -> f32 {
    let t = t.clamp(0.0, 1.0) as f32;
    t * t * (3.0 - 2.0 * t)
}

/// A light that fades out to nothing at `r`.
pub(super) fn light(p: &egui::Painter, c: egui::Pos2, r: f32, colour: Color32) {
    let mut m = egui::Mesh::default();
    m.colored_vertex(c, colour);
    for i in 0..=40u32 {
        let a = i as f32 / 40.0 * std::f32::consts::TAU;
        m.colored_vertex(c + r * vec2(a.cos(), a.sin()), Color32::TRANSPARENT);
        if i > 0 {
            m.add_triangle(0, i, i + 1);
        }
    }
    p.add(m);
}

/// `points` filled, of any shape without holes: an ear at a time.
fn filled(p: &egui::Painter, points: &[egui::Pos2], colour: Color32) {
    let mut m = egui::Mesh::default();
    points.iter().for_each(|v| m.colored_vertex(*v, colour));
    let turn = |a: egui::Pos2, b: egui::Pos2, c: egui::Pos2| (b - a).x * (c - a).y - (b - a).y * (c - a).x;
    let way = (0..points.len()).map(|i| points[i].to_vec2()).zip((1..=points.len()).map(|i| points[i % points.len()].to_vec2())).map(|(a, b)| a.x * b.y - a.y * b.x).sum::<f32>().signum();
    let mut left: Vec<usize> = (0..points.len()).collect();
    while left.len() > 2 {
        let n = left.len();
        let ear = (0..n).find(|i| {
            let [a, b, c] = [left[(i + n - 1) % n], left[*i], left[(i + 1) % n]].map(|k| points[k]);
            let inside = |v: egui::Pos2| [turn(a, b, v), turn(b, c, v), turn(c, a, v)].iter().all(|t| t * way > 0.0);
            turn(a, b, c) * way >= 0.0 && !left.iter().any(|k| inside(points[*k]))
        });
        let i = ear.unwrap_or(0);
        m.add_triangle(left[(i + n - 1) % n] as u32, left[i] as u32, left[(i + 1) % n] as u32);
        left.remove(i);
    }
    p.add(m);
    // Its edge, smooth.
    p.add(egui::Shape::closed_line(points.to_vec(), egui::Stroke::new(1.0, colour)));
}

/// The same numbers each time, 0 to 1.
fn noise(i: u32, k: u32) -> f32 {
    let mut x = i.wrapping_mul(374_761_393).wrapping_add(k.wrapping_mul(668_265_263)).wrapping_add(1);
    x = (x ^ (x >> 13)).wrapping_mul(1_274_126_177);
    ((x ^ (x >> 16)) & 0xFFFF) as f32 / 65535.0
}

impl App {
    /// The page on its way in: how much of it shows, and how far it still is from its place.
    pub(super) fn turning(&mut self, ctx: &egui::Context, page: &Page) -> (f32, egui::Vec2) {
        let look = &self.settings.look;
        let now = ctx.input(|i| i.time);
        let depth = self.pages.len();
        // FHTune's pages have their own way in.
        if self.turned.as_ref().is_none_or(|t| t.0 != *page) {
            let by = if self.turned.as_ref().is_some_and(|t| t.2 > depth) { -1.0 } else { 1.0 };
            self.turned = Some((page.clone(), now, depth, by));
        }
        let Some((_, at, _, by)) = &self.turned else { return (1.0, egui::Vec2::ZERO) };
        let t = (now - at) / PACES[look.pace.min(PACES.len() - 1)].1;
        if t >= 1.0 || look.still() || look.turn + 1 >= TURNS.len() || matches!(page, Page::Watch(_) | Page::Short(_)) {
            return (1.0, egui::Vec2::ZERO);
        }
        ctx.request_repaint();
        let k = out(t);
        let from = match look.turn {
            0 => vec2(0.0, 26.0 * by),
            1 => vec2(70.0 * by, 0.0),
            3 => vec2(0.0, -26.0 * by),
            _ => egui::Vec2::ZERO,
        };
        (k, from * (1.0 - k))
    }

    /// Behind the pages, over the window's own light. Some thirty frames a second are enough for it.
    pub(super) fn sky(&self, ui: &Ui, g: &Glass, win: Rect) {
        let look = &self.settings.look;
        let kind = look.sky.min(SKIES.len() - 1);
        if kind == 0 || !g.dark {
            return;
        }
        let (still, seen) = (look.still(), ui.input(|i| i.focused));
        // Out of focus it stands: nobody looks, and it costs nothing then.
        let dt = f64::from(ui.input(|i| i.stable_dt.min(0.1)));
        let t = ui.data_mut(|d| {
            let t = d.get_temp_mut_or_default::<f64>(egui::Id::unique("sky"));
            if !still && seen {
                *t += dt;
            }
            *t
        }) as f32;
        let p = ui.painter().with_clip_rect(win);
        let power = f32::from(look.sky_power.clamp(10, 100)) / 100.0;
        match kind {
            1 => {
                let a = g.accent;
                for (i, c) in [a, glass::mix(a, Color32::from_rgb(0x70, 0x40, 0xFF), 0.6), glass::mix(a, Color32::WHITE, 0.35)].into_iter().enumerate() {
                    let f = i as f32;
                    let at = win.center() + vec2(win.width() * 0.45 * (t * (0.10 + 0.03 * f) + f * 2.1).cos(), win.height() * 0.42 * (t * (0.13 - 0.02 * f) + f * 1.3).sin());
                    light(&p, at, win.width() * (0.42 - 0.05 * f), c.gamma_multiply(0.22 * power));
                }
            }
            2 => {
                for i in 0..140 {
                    let at = win.min + vec2(noise(i, 1) * win.width(), (noise(i, 2) * win.height() + t * (1.0 + 2.0 * noise(i, 3))) % win.height());
                    let lit = 0.35 + 0.65 * (0.5 + 0.5 * (t * (0.5 + noise(i, 4)) + 9.0 * noise(i, 5)).sin());
                    p.circle_filled(at, 0.6 + 1.1 * noise(i, 6), Color32::from_white_alpha((150.0 * lit * power) as u8));
                }
            }
            3 => {
                for i in 0..90 {
                    let deep = 0.4 + 0.6 * noise(i, 3);
                    let y = (noise(i, 2) * win.height() + t * 34.0 * deep) % (win.height() + 12.0) - 6.0;
                    let x = noise(i, 1) * win.width() + 16.0 * (t * 0.7 * deep + 7.0 * noise(i, 4)).sin();
                    p.circle_filled(win.min + vec2(x, y), 1.0 + 1.9 * deep, Color32::from_white_alpha((120.0 * deep * power) as u8));
                }
            }
            _ => {
                for i in 0..22 {
                    let r = 10.0 + 46.0 * noise(i, 3);
                    let y = win.height() + r - (noise(i, 2) * win.height() + t * (8.0 + 12.0 * noise(i, 5))) % (win.height() + 2.0 * r);
                    let at = win.min + vec2(noise(i, 1) * win.width() + 14.0 * (t * 0.4 + i as f32).sin(), y);
                    p.circle(at, r, Color32::from_white_alpha((9.0 * power) as u8), egui::Stroke::new(1.0, Color32::from_white_alpha((46.0 * power) as u8)));
                }
            }
        }
        if !still && seen {
            ui.ctx().request_repaint_after(Duration::from_millis(33));
        }
    }

    /// The app's opening, over everything, once.
    pub(super) fn intro(&mut self, ctx: &egui::Context, win: Rect) {
        let now = ctx.input(|i| i.time);
        let Some(began) = self.intro else { return };
        let look = &self.settings.look;
        let kind = look.opening;
        if kind + 1 >= INTROS.len() || look.still() {
            self.intro = None;
            return;
        }
        // From the first frame shown, not from the process' start.
        let began = if began < 0.0 { *self.intro.insert(now) } else { began };
        let (sec, parts) = (now - began, f64::from(look.parting.clamp(9, 20)) / 10.0);
        let part = ((sec - MEET) / parts).clamp(0.0, 1.0);
        let t = sec / if kind == 0 { MEET + parts } else { LASTS };
        // A click or a key is in a hurry.
        if t >= 1.0 || ctx.input(|i| i.pointer.any_pressed() || i.events.iter().any(|e| matches!(e, egui::Event::Key { pressed: true, .. }))) {
            self.intro = None;
            return;
        }
        ctx.request_repaint();
        let p = ctx.layer_painter(egui::LayerId::new(egui::Order::Tooltip, egui::Id::unique("intro")));
        let c = win.center();
        let red = Color32::from_rgb(0xFF, 0x24, 0x3A);
        let (come, gone) = (out(t / 0.45), inout((t - 0.68) / 0.32));
        let mark = |w: f32, lit: f32, at: egui::Pos2, clip: Rect| {
            let r = Rect::from_center_size(at, vec2(w, w / SHAPE));
            ctx_image(ctx, &p.with_clip_rect(clip), r, Color32::WHITE.gamma_multiply(lit));
        };
        let size = win.width().min(win.height() * 1.4) * 0.24;
        match kind {
            // F and H meet, then part along their own lean, each taking its half of a waving curtain along.
            0 => {
                let (w, h) = (win.width(), win.height());
                let (part, q) = (part as f32, soft(part as f32 / (1.0 - TRAILS)));
                let unit = w.min(h * 1.6) * 0.32 / 363.0;
                let (high, along) = (150.0 * unit, |by: f32| vec2(-by * LEAN, by));
                let far = h / 2.0 + high + 60.0 * unit;
                let sway = (part * std::f32::consts::PI).sin();
                for way in [-1.0, 1.0] {
                    // Its edge: a wave between the letters, whose sides trail a little.
                    let hem: Vec<_> = (0..=64)
                        .map(|i| {
                            let x = w * i as f32 / 64.0;
                            let a = x - w / 2.0;
                            let m = a + way * LEAN * far * q;
                            let off = ((m + way * 50.0 * unit).abs() / (w * 0.75)).min(1.0);
                            let y = high * (m / (55.0 * unit)).tanh() + h * 0.018 * (m / w * 7.2).sin() + h * 0.03 * sway * (a / w * 8.2 - part * 7.0).sin()
                                + way * (far * soft((part - TRAILS * off * off * (3.0 - 2.0 * off)) / (1.0 - TRAILS)) - 2.0);
                            pos2(win.left() + x, c.y + y)
                        })
                        .collect();
                    let mut cloth = egui::Mesh::default();
                    let end = if way > 0.0 { win.bottom() + 9.0 } else { win.top() - 9.0 };
                    for (i, v) in hem.iter().enumerate() {
                        // Beyond the window's edge there is nothing left to cover.
                        cloth.colored_vertex(if way > 0.0 { pos2(v.x, v.y.min(end)) } else { pos2(v.x, v.y.max(end)) }, Color32::BLACK);
                        cloth.colored_vertex(pos2(v.x, end), Color32::BLACK);
                        if i > 0 {
                            let k = 2 * i as u32;
                            cloth.add_triangle(k - 2, k - 1, k);
                            cloth.add_triangle(k - 1, k, k + 1);
                        }
                    }
                    p.add(cloth);
                    p.add(egui::Shape::line(hem, egui::Stroke::new(1.2, Color32::WHITE.gamma_multiply(0.3 * sway))));
                }
                let (come, breath) = (out(sec / 0.5), soft(((sec - 0.5) / (MEET - 0.5)) as f32) * (1.0 - q));
                let off = far * q + unit * (70.0 * (1.0 - come) - 7.0 * breath);
                for (way, letter) in [(1.0, &F[..]), (-1.0, &H[..])] {
                    let shape: Vec<_> = letter.iter().map(|(x, y)| c + unit * vec2(x - 365.0, y - 255.0) + along(off * way)).collect();
                    filled(&p, &shape, Color32::WHITE.gamma_multiply(come));
                }
            }
            2 => {
                let away = win.width() * 0.5 * gone;
                for (half, by) in [(win.with_max_x(c.x), -away), (win.with_min_x(c.x), away)] {
                    let r = half.translate(vec2(by, 0.0));
                    p.rect_filled(r, 0.0, Color32::BLACK);
                    light(&p.with_clip_rect(r), pos2(c.x + by, c.y), size * 1.9 * come, red.gamma_multiply(0.4 * come));
                    mark(size * (0.86 + 0.14 * come), come, pos2(c.x + by, c.y), r);
                }
                if gone > 0.0 && gone < 1.0 {
                    for x in [c.x - away, c.x + away] {
                        p.vline(x, win.y_range(), egui::Stroke::new(2.0, red.gamma_multiply(1.0 - gone)));
                    }
                }
            }
            3 => {
                p.rect_filled(win, 0.0, Color32::BLACK.gamma_multiply(1.0 - gone));
                light(&p, c, size * (1.7 + 6.0 * gone) * come, red.gamma_multiply(0.42 * come * (1.0 - gone)));
                mark(size * (0.6 + 0.4 * come + 9.0 * gone * gone), come * (1.0 - gone), c, win);
            }
            4 => {
                p.rect_filled(win, 0.0, Color32::BLACK.gamma_multiply(1.0 - gone));
                for i in 0..4 {
                    let k = out(t * 1.25 - 0.12 * f64::from(i));
                    p.circle_stroke(c, size * (0.4 + 1.7 * k), egui::Stroke::new(3.0 * (1.0 - k) + 0.5, red.gamma_multiply((1.0 - k) * (1.0 - gone))));
                }
                mark(size * (0.75 + 0.25 * come) * (1.0 + 0.12 * gone), come * (1.0 - gone), c, win);
            }
            _ => {
                p.rect_filled(win, 0.0, Color32::BLACK.gamma_multiply(1.0 - gone));
                light(&p, c, size * (0.6 + 1.5 * come), red.gamma_multiply(0.5 * come * (1.0 - gone)));
                mark(size * (0.88 + 0.12 * come) * (1.0 + 0.08 * gone), come * (1.0 - gone), c, win);
                // A gleam that runs over the mark.
                let x = egui::lerp(c.x - size..=c.x + size, inout((t - 0.22) / 0.42));
                let r = Rect::from_center_size(c, vec2(size, size / SHAPE));
                light(&p.with_clip_rect(r), pos2(x, c.y), size * 0.3, Color32::from_white_alpha((60.0 * (1.0 - gone)) as u8));
            }
        }
    }
}

/// The mark in `r`.
fn ctx_image(ctx: &egui::Context, p: &egui::Painter, r: Rect, tint: Color32) {
    // As one texture whatever size it is drawn at: a new one for every frame of a zoom would stutter.
    let hint = egui::SizeHint::Size { width: 920, height: 600, maintain_aspect_ratio: true };
    ctx.include_bytes(MARK.0, MARK.1);
    if let Ok(egui::load::TexturePoll::Ready { texture }) = ctx.try_load_texture(MARK.0, egui::TextureOptions::LINEAR.with_mipmap_mode(Some(egui::TextureFilter::Linear)), hint) {
        p.image(texture.id, r, browse::FULL_UV, tint);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    /// Every opening, sky and turn is drawn to its end, and then lets the window rest.
    #[test]
    fn everything_that_moves_ends() {
        let rt = tokio::runtime::Builder::new_current_thread().build().unwrap();
        let _enter = rt.enter();
        for kind in 0..6 {
            let ctx = egui::Context::default();
            let mut app = App::new(&eframe::CreationContext::_new_kittest(ctx.clone()));
            app.settings.look.opening = kind;
            app.settings.look.sky = kind.min(4);
            app.settings.look.turn = kind.min(4);
            app.intro = Some(-1.0);
            let win = Rect::from_min_size(pos2(0.0, 0.0), vec2(1200.0, 700.0));
            for f in 0..30 {
                let page = if f < 15 { Page::Home } else { Page::You };
                let input = egui::RawInput { time: Some(f64::from(f) * 0.1), screen_rect: Some(win), focused: true, ..Default::default() };
                ctx.run_ui(input, |ui| {
                    let (k, off) = app.turning(ui.ctx(), &page);
                    assert!((0.0..=1.0).contains(&k) && off.length() < 71.0);
                    app.sky(ui, &glass::of(true), win);
                    app.intro(ui.ctx(), win);
                })
                .textures_delta
                .clear();
            }
            assert_eq!(app.intro, None);
        }
    }
}
