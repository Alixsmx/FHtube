//! Links from other programs: which are FHTube's, and on Windows being the app that opens them.
//! Windows has no app for one site only, so FHTube is offered as the one for web links: it opens
//! YouTube's itself and hands every other to the browser that opened them before.

/// The YouTube address in `link` when it is one FHTube has a page for ("fhtube:" links too).
pub fn ours(link: &str) -> Option<String> {
    let link = link.trim();
    if let Some(rest) = strip(link, "fhtube:") {
        return Some(format!("https://www.youtube.com/{}", rest.trim_start_matches('/')));
    }
    let rest = strip(link, "https://").or_else(|| strip(link, "http://"))?;
    let (host, path) = rest.split_once('/').unwrap_or((rest, ""));
    let host = host.to_ascii_lowercase();
    // "youtube.com@evil.example" and "youtube.com.evil.example" are not YouTube's.
    let known = match host.as_str() {
        "youtu.be" => !path.is_empty(),
        "youtube.com" | "www.youtube.com" | "m.youtube.com" | "music.youtube.com" => {
            let first = path.split(['/', '?', '#']).next().unwrap_or_default();
            matches!(first, "watch" | "shorts" | "live" | "embed" | "playlist" | "channel") || first.starts_with('@')
        }
        _ => false,
    };
    known.then(|| link.to_owned())
}

#[cfg_attr(not(windows), allow(dead_code))]
pub fn web(link: &str) -> bool {
    strip(link, "https://").or_else(|| strip(link, "http://")).is_some()
}

fn strip<'a>(s: &'a str, start: &str) -> Option<&'a str> {
    s.get(..start.len()).filter(|h| h.eq_ignore_ascii_case(start)).map(|_| &s[start.len()..])
}

#[cfg(windows)]
pub use windows::*;

#[cfg(windows)]
mod windows {
    use windows_registry::{CURRENT_USER, LOCAL_MACHINE};

    const KEY: &str = r"Software\FHTube";
    const PROG: &str = "FHTube.Url";
    const CHOICE: &str = r"Software\Microsoft\Windows\Shell\Associations\UrlAssociations\https\UserChoice";
    const RUN: &str = r"Software\Microsoft\Windows\CurrentVersion\Run";

    /// Whether Windows opens web links with FHTube.
    pub fn is_default() -> bool {
        choice().is_some_and(|c| c == PROG)
    }

    fn choice() -> Option<String> {
        CURRENT_USER.open(CHOICE).ok()?.get_string("ProgId").ok()
    }

    /// Notes the browser that has web links now, for when FHTube has them.
    pub fn note_browser() {
        if let Some(c) = choice().filter(|c| c != PROG)
            && let Ok(k) = CURRENT_USER.create(KEY)
        {
            let _ = k.set_string("Browser", &c);
        }
    }

    /// Tells Windows what FHTube can open, for this user only. The installer writes the same.
    pub fn register() -> anyhow::Result<()> {
        note_browser();
        let exe = std::env::current_exe()?.to_string_lossy().into_owned();
        let open = format!("\"{exe}\" \"%1\"");
        for (class, name) in [(PROG, "FHTube"), ("fhtube", "URL:FHTube")] {
            let k = CURRENT_USER.create(format!(r"Software\Classes\{class}"))?;
            k.set_string("", name)?;
            k.set_string("URL Protocol", "")?;
            k.create("DefaultIcon")?.set_string("", format!("{exe},0"))?;
            k.create(r"shell\open\command")?.set_string("", &open)?;
        }
        let c = CURRENT_USER.create(format!(r"{KEY}\Capabilities"))?;
        c.set_string("ApplicationName", "FHTube")?;
        c.set_string("ApplicationDescription", "Linki YouTube w FHTube, pozostałe w Twojej przeglądarce")?;
        c.set_string("ApplicationIcon", format!("{exe},0"))?;
        let u = c.create("URLAssociations")?;
        for scheme in ["http", "https", "fhtube"] {
            u.set_string(scheme, if scheme == "fhtube" { scheme } else { PROG })?;
        }
        CURRENT_USER.create(r"Software\RegisteredApplications")?.set_string("FHTube", format!(r"{KEY}\Capabilities"))?;
        Ok(())
    }

    /// The page of Windows' settings where the user makes the choice; no program may make it for them.
    pub fn choose() -> anyhow::Result<()> {
        register()?;
        shell("ms-settings:defaultapps?registeredAppUser=FHTube")
    }

    fn shell(what: &str) -> anyhow::Result<()> {
        std::process::Command::new("rundll32.exe").args(["url.dll,FileProtocolHandler", what]).spawn()?;
        Ok(())
    }

    /// Opens a link that isn't FHTube's in the browser that had them before, else in any there is.
    pub fn pass_on(link: &str) {
        let noted = CURRENT_USER.open(KEY).and_then(|k| k.get_string("Browser")).ok();
        let command = noted.and_then(|p| command(&p)).or_else(any_browser).unwrap_or_else(|| r#""C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe""#.to_owned());
        let Some(exe) = super::program(&command) else { return };
        // The link as one argument: nothing in it is read as an option or a command.
        if let Err(e) = std::process::Command::new(&exe).arg(link).spawn() {
            log::warn!("{exe}: {e}");
        }
    }

    fn command(prog: &str) -> Option<String> {
        let path = format!(r"Software\Classes\{prog}\shell\open\command");
        let get = |k: &windows_registry::Key| k.open(&path).and_then(|k| k.get_string("")).ok();
        get(CURRENT_USER).or_else(|| get(LOCAL_MACHINE)).filter(|c| !c.is_empty())
    }

    fn any_browser() -> Option<String> {
        const ALL: &str = r"Software\Clients\StartMenuInternet";
        [CURRENT_USER, LOCAL_MACHINE].into_iter().find_map(|root| {
            let all = root.open(ALL).ok()?;
            let names: Vec<String> = all.keys().ok()?.filter(|n| !n.eq_ignore_ascii_case("IEXPLORE.EXE")).collect();
            names.iter().find_map(|n| all.open(format!(r"{n}\shell\open\command")).and_then(|k| k.get_string("")).ok())
        })
    }

    pub fn starts_with_windows() -> bool {
        CURRENT_USER.open(RUN).and_then(|k| k.get_string("FHTube")).is_ok()
    }

    pub fn start_with_windows(on: bool) -> anyhow::Result<()> {
        let k = CURRENT_USER.create(RUN)?;
        if on {
            k.set_string("FHTube", format!("\"{}\" {}", std::env::current_exe()?.to_string_lossy(), super::QUIET))?;
        } else {
            k.remove_value("FHTube")?;
        }
        Ok(())
    }
}

/// Started with Windows: minimised.
pub const QUIET: &str = "--w-tle";

/// The program of a registered command: `"C:\a b\x.exe" -- "%1"`, or without quotes.
#[cfg_attr(not(windows), allow(dead_code))]
fn program(command: &str) -> Option<String> {
    let c = command.trim();
    let exe = match c.strip_prefix('"') {
        Some(rest) => rest.split('"').next()?,
        None => c.to_ascii_lowercase().find(".exe").map(|i| &c[..i + 4])?,
    };
    (!exe.is_empty()).then(|| exe.to_owned())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_youtubes_pages_are_ours() {
        for yes in ["https://www.youtube.com/watch?v=aqz-KE-bpKQ", "http://youtu.be/aqz-KE-bpKQ?si=1", "https://m.youtube.com/shorts/aqz-KE-bpKQ", "HTTPS://YOUTUBE.COM/@fh", "https://music.youtube.com/playlist?list=PL1", "https://www.youtube.com/live/aqz-KE-bpKQ"] {
            assert_eq!(ours(yes).as_deref(), Some(yes));
        }
        for no in ["https://youtube.com.evil.example/watch?v=1", "https://youtube.com@evil.example/watch?v=1", "https://evil.example/?u=youtube.com/watch", "https://accounts.google.com/", "https://www.youtube.com/account", "https://www.youtube.com/", "https://youtu.be/", "watch", "ż"] {
            assert_eq!(ours(no), None, "{no}");
        }
        assert_eq!(ours("fhtube://watch?v=aqz-KE-bpKQ").as_deref(), Some("https://www.youtube.com/watch?v=aqz-KE-bpKQ"));
        assert!(web("https://a.example") && !web("file:///c:/x") && !web("-x"));
    }

    #[test]
    fn a_commands_program() {
        assert_eq!(program(r#""C:\Program Files\B\b.exe" --single-argument %1"#).as_deref(), Some(r"C:\Program Files\B\b.exe"));
        assert_eq!(program(r"C:\B\b.exe -url %1").as_deref(), Some(r"C:\B\b.exe"));
        assert_eq!(program(""), None);
    }
}
