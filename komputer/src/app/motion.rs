//! What moves: the app's opening, the way from page to page, and what drifts behind the pages.

use super::*;

/// How the app opens.
pub(super) const INTROS: [&str; 5] = ["Gleam", "Curtain", "Zoom in", "Rings", "Off"];
/// How a page comes.
pub(super) const TURNS: [&str; 5] = ["Rise", "Slide", "Fade", "Drop", "Off"];
/// How long that takes, in seconds.
pub(super) const PACES: [(&str, f64); 3] = [("Calm", 0.45), ("Normal", 0.3), ("Quick", 0.18)];
/// What drifts behind the pages.
pub(super) const SKIES: [&str; 5] = ["Off", "Aurora", "Stars", "Snow", "Bubbles"];

const LASTS: f64 = 1.5;
const MARK: (&str, &[u8]) = ("bytes://fh-mark.png", include_bytes!("../../assets/mark.png"));
/// Its width to its height.
const SHAPE: f32 = 23.0 / 15.0;

/// 0 to 1, slowing down.
pub(super) fn out(t: f64) -> f32 {
    1.0 - (1.0 - t.clamp(0.0, 1.0) as f32).powi(4)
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
        let kind = look.intro;
        if kind + 1 >= INTROS.len() || look.still() {
            self.intro = None;
            return;
        }
        // From the first frame shown, not from the process' start.
        let began = if began < 0.0 { *self.intro.insert(now) } else { began };
        let t = (now - began) / LASTS;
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
            1 => {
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
            2 => {
                p.rect_filled(win, 0.0, Color32::BLACK.gamma_multiply(1.0 - gone));
                light(&p, c, size * (1.7 + 6.0 * gone) * come, red.gamma_multiply(0.42 * come * (1.0 - gone)));
                mark(size * (0.6 + 0.4 * come + 9.0 * gone * gone), come * (1.0 - gone), c, win);
            }
            3 => {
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
        for kind in 0..5 {
            let ctx = egui::Context::default();
            let mut app = App::new(&eframe::CreationContext::_new_kittest(ctx.clone()));
            app.settings.look.intro = kind;
            app.settings.look.sky = kind;
            app.settings.look.turn = kind;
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
