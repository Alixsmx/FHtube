//! The YouTube session from the sign-in window: its cookies, what signs a request with them, and
//! where they are kept (encrypted by Windows for this user). They only ever go to youtube.com.

use std::path::PathBuf;
use std::sync::atomic::{AtomicUsize, Ordering};
use std::sync::{Arc, Mutex};
use std::time::{SystemTime, UNIX_EPOCH};

pub const ORIGIN: &str = "https://www.youtube.com";

type Cookies = Vec<(String, String)>;

/// How many accounts are kept side by side, each with its own file and browser.
pub const MOST: usize = 4;
/// The one in use, or used last.
static SLOT: AtomicUsize = AtomicUsize::new(0);
/// What the file `account` says when nobody of them is: a guest.
const GUEST: &str = "guest";

/// Shared by every request; empty while signed out.
#[derive(Clone, Default)]
pub struct Session(Arc<Mutex<Cookies>>);

impl Session {
    /// The one kept from last time, if there is one.
    pub fn load() -> Self {
        let last = data_dir().and_then(|d| std::fs::read_to_string(d.join("account")).ok()).unwrap_or_default();
        SLOT.store(last.trim().parse().ok().filter(|n| *n < MOST).unwrap_or(0), Ordering::Relaxed);
        Self(Arc::new(Mutex::new(if last.trim() == GUEST { Vec::new() } else { kept(slot()) })))
    }

    /// On to another account kept here, or to none.
    pub fn switch(&self, to: Option<usize>) {
        let mut cookies = self.0.lock().unwrap();
        if let Some(n) = to {
            SLOT.store(n, Ordering::Relaxed);
        }
        *cookies = to.map(kept).unwrap_or_default();
        remember(to);
    }

    pub fn signed_in(&self) -> bool {
        secret(&self.0.lock().unwrap()).is_some()
    }

    /// Takes the cookies the sign-in window came back with, as account `n`. Whether they are a session:
    /// if not, all stays as it was.
    pub fn sign_in(&self, header: &str, n: usize) -> bool {
        let new = parse(header);
        if secret(&new).is_none() {
            return false;
        }
        let mut cookies = self.0.lock().unwrap();
        SLOT.store(n, Ordering::Relaxed);
        *cookies = new;
        save(&cookies);
        remember(Some(n));
        true
    }

    /// Account `n` is no longer kept here.
    pub fn sign_out(&self, n: usize) {
        let mut cookies = self.0.lock().unwrap();
        if n == slot() {
            cookies.clear();
        }
        if let Some(f) = file(n) {
            let _ = std::fs::remove_file(f);
        }
        forget_browser(n);
    }

    /// Takes what the browser has now for the session that had `sent`. Whether Google changed it.
    #[cfg(windows)]
    pub fn replace(&self, sent: &str, header: &str) -> bool {
        let (mut cookies, new) = (self.0.lock().unwrap(), parse(header));
        if secret(&new).is_none() || secret(&cookies).is_none() || secret(&cookies) != secret(&parse(sent)) {
            return false;
        }
        let changed = get(&cookies, "__Secure-1PSIDTS") != get(&new, "__Secure-1PSIDTS");
        *cookies = new;
        // Not from a test, which has none of its own.
        if !cfg!(test) {
            save(&cookies);
        }
        changed
    }

    /// YouTube doesn't take it now. What is kept stays: the next start tries it again.
    pub fn rest(&self) {
        self.0.lock().unwrap().clear();
    }

    /// The names of its cookies, for the log.
    pub fn names(&self) -> String {
        self.0.lock().unwrap().iter().map(|c| c.0.as_str()).collect::<Vec<_>>().join(" ")
    }

    /// The `Cookie` and `Authorization` headers for a request made now.
    pub fn headers(&self) -> Option<(String, String)> {
        self.headers_for(ORIGIN)
    }

    /// The same for a page of `origin`, one of youtube.com's own.
    pub fn headers_for(&self, origin: &str) -> Option<(String, String)> {
        let cookies = self.0.lock().unwrap();
        let now = SystemTime::now().duration_since(UNIX_EPOCH).ok()?.as_secs();
        Some((header(&cookies), authorization(&cookies, now, origin)?))
    }

    /// Google renews its cookies in its answers. `sent` is the `Cookie` header the answer is to: one
    /// that comes after signing out, or in to another account, is not taken. Nor is one that takes
    /// cookies away: YouTube does that when it slips, and only signing out ends a session here.
    pub fn renew<'a>(&self, sent: &str, set: impl Iterator<Item = &'a str>) {
        let mut cookies = self.0.lock().unwrap();
        if secret(&cookies).is_none() || secret(&cookies) != secret(&parse(sent)) {
            return;
        }
        let before = cookies.clone();
        for line in set {
            let mut parts = line.split(';');
            let Some((name, value)) = parts.next().and_then(|p| p.split_once('=')) else { continue };
            let (name, value) = (name.trim(), value.trim());
            let gone = value.is_empty() || value == "EXPIRED" || parts.any(|p| p.trim().eq_ignore_ascii_case("max-age=0"));
            match cookies.iter().position(|(n, _)| n == name) {
                _ if gone => {}
                Some(i) => cookies[i].1 = value.to_owned(),
                None => cookies.push((name.to_owned(), value.to_owned())),
            }
        }
        if *cookies != before {
            save(&cookies);
        }
    }
}

fn parse(header: &str) -> Cookies {
    header.split(';').filter_map(|p| p.split_once('=')).map(|(n, v)| (n.trim().to_owned(), v.trim().to_owned())).filter(|(n, _)| !n.is_empty()).collect()
}

fn header(cookies: &Cookies) -> String {
    cookies.iter().map(|(n, v)| format!("{n}={v}")).collect::<Vec<_>>().join("; ")
}

fn get<'a>(cookies: &'a Cookies, name: &str) -> Option<&'a str> {
    cookies.iter().find(|(n, v)| n == name && !v.is_empty()).map(|(_, v)| v.as_str())
}

/// What proves the session: without it nobody is signed in.
fn secret(cookies: &Cookies) -> Option<&str> {
    get(cookies, "SAPISID").or(get(cookies, "__Secure-3PAPISID"))
}

/// The header youtube.com's own pages sign their requests with.
fn authorization(cookies: &Cookies, now: u64, origin: &str) -> Option<String> {
    let token = |scheme: &str, secret: &str| format!("{scheme} {now}_{}", sha1_smol::Sha1::from(format!("{now} {secret} {origin}")).digest());
    let mut out = token("SAPISIDHASH", secret(cookies)?);
    for (scheme, name) in [("SAPISID1PHASH", "__Secure-1PAPISID"), ("SAPISID3PHASH", "__Secure-3PAPISID")] {
        if let Some(s) = get(cookies, name) {
            out += &format!(" {}", token(scheme, s));
        }
    }
    Some(out)
}

/// Where the settings are kept.
pub fn data_dir() -> Option<PathBuf> {
    match std::env::var_os("FHTUBE_DATA") {
        Some(f) => Some(PathBuf::from(f).parent()?.to_owned()),
        None => eframe::storage_dir("fhtube"),
    }
}

/// The account in use, or used last.
pub fn slot() -> usize {
    SLOT.load(Ordering::Relaxed)
}

/// The accounts kept here.
pub fn all() -> Vec<usize> {
    (0..MOST).filter(|n| file(*n).is_some_and(|f| f.exists())).collect()
}

/// The place for one more; none when it is full.
pub fn free() -> Option<usize> {
    (0..MOST).find(|n| !file(*n).is_some_and(|f| f.exists()))
}

/// The first is where the only one was before there were more.
fn place(what: &str, n: usize) -> Option<PathBuf> {
    Some(data_dir()?.join(if n == 0 { what.to_owned() } else { format!("{what}-{n}") }))
}

fn kept(n: usize) -> Cookies {
    let cookies = file(n).and_then(|f| std::fs::read(f).ok()).and_then(|b| dpapi(&b, false)).and_then(|b| String::from_utf8(b).ok());
    parse(&cookies.unwrap_or_default())
}

/// Who the next start begins with.
fn remember(who: Option<usize>) {
    let Some(d) = data_dir().filter(|_| !cfg!(test)) else { return };
    if let Err(e) = std::fs::write(d.join("account"), who.map_or(GUEST.to_owned(), |n| n.to_string())) {
        log::warn!("the account in use couldn't be kept: {e}");
    }
}

/// The sign-in window's browser, kept while signed in: Google ties a session to a key that only the browser
/// that signed in has, and ends one that isn't renewed with it.
pub fn browser(n: usize) -> Option<PathBuf> {
    place("browser", n)
}

/// Takes that browser away, once it is no longer running.
pub fn forget_browser(n: usize) {
    let Some(dir) = browser(n).filter(|d| d.exists()) else { return };
    std::thread::spawn(move || {
        for _ in 0..60 {
            // Signed in again meanwhile.
            if file(n).is_some_and(|f| f.exists()) || std::fs::remove_dir_all(&dir).is_ok() || !dir.exists() {
                return;
            }
            std::thread::sleep(std::time::Duration::from_secs(1));
        }
        log::warn!("the sign-in browser's folder couldn't be removed");
    });
}

fn file(n: usize) -> Option<PathBuf> {
    place("session", n)
}

fn save(cookies: &Cookies) {
    let Some((f, sealed)) = file(slot()).zip(dpapi(header(cookies).as_bytes(), true)) else { return };
    let kept = f.parent().map_or(Ok(()), std::fs::create_dir_all).and_then(|()| std::fs::write(f, sealed));
    if let Err(e) = kept {
        log::warn!("the session couldn't be kept: {e}");
    }
}

/// `data` encrypted (or decrypted) by Windows with this user's own key.
#[cfg(windows)]
fn dpapi(data: &[u8], seal: bool) -> Option<Vec<u8>> {
    use std::ffi::c_void;
    use std::ptr::{null, null_mut};
    #[repr(C)]
    struct Blob {
        len: u32,
        data: *mut u8,
    }
    type Crypt = unsafe extern "system" fn(*const Blob, *const c_void, *const c_void, *const c_void, *const c_void, u32, *mut Blob) -> i32;
    #[link(name = "crypt32")]
    unsafe extern "system" {
        fn CryptProtectData(input: *const Blob, name: *const c_void, entropy: *const c_void, reserved: *const c_void, prompt: *const c_void, flags: u32, out: *mut Blob) -> i32;
        fn CryptUnprotectData(input: *const Blob, name: *const c_void, entropy: *const c_void, reserved: *const c_void, prompt: *const c_void, flags: u32, out: *mut Blob) -> i32;
    }
    #[link(name = "kernel32")]
    unsafe extern "system" {
        fn LocalFree(p: *mut c_void) -> *mut c_void;
    }
    /// Never shows a prompt: it fails instead.
    const UI_FORBIDDEN: u32 = 1;
    let call: Crypt = if seal { CryptProtectData } else { CryptUnprotectData };
    let input = Blob { len: data.len().try_into().ok()?, data: data.as_ptr().cast_mut() };
    let mut out = Blob { len: 0, data: null_mut() };
    // SAFETY: `input` is only read, and `out` is a buffer of `len` bytes that is ours to free.
    unsafe {
        if call(&input, null(), null(), null(), null(), UI_FORBIDDEN, &mut out) == 0 || out.data.is_null() {
            return None;
        }
        let bytes = std::slice::from_raw_parts(out.data, out.len as usize).to_vec();
        LocalFree(out.data.cast());
        Some(bytes)
    }
}

/// Elsewhere there is no sign-in window yet, so nothing to keep.
#[cfg(not(windows))]
fn dpapi(_: &[u8], _: bool) -> Option<Vec<u8>> {
    None
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn signs_as_the_web_page_does() {
        assert_eq!(authorization(&parse("SID=x; HSID=y"), 1, ORIGIN), None);
        // sha1("1700000000 abc/def https://www.youtube.com")
        let hash = sha1_smol::Sha1::from("1700000000 abc/def https://www.youtube.com").digest();
        assert_eq!(authorization(&parse("SID=x; SAPISID=abc/def"), 1_700_000_000, ORIGIN), Some(format!("SAPISIDHASH 1700000000_{hash}")));
        let all = authorization(&parse("__Secure-3PAPISID=c; __Secure-1PAPISID=b"), 5, ORIGIN).unwrap();
        assert_eq!(all.split(' ').step_by(2).collect::<Vec<_>>(), ["SAPISIDHASH", "SAPISID1PHASH", "SAPISID3PHASH"]);
    }

    #[test]
    fn renews_only_the_session_that_asked() {
        let s = Session(Arc::new(Mutex::new(Vec::new())));
        s.renew("SAPISID=a", ["SIDCC=late"].into_iter());
        assert!(s.0.lock().unwrap().is_empty());
        // Not through `sign_in`, which writes the file.
        *s.0.lock().unwrap() = parse("SAPISID=a; SIDCC=1; OLD=2; T=a=b");
        s.renew("SAPISID=other", ["SIDCC=9"].into_iter());
        s.renew("SAPISID=a", ["SAPISID=EXPIRED; Max-Age=0", "SIDCC=; Path=/", "OLD=x; max-age=0"].into_iter());
        assert_eq!(header(&s.0.lock().unwrap()), "SAPISID=a; SIDCC=1; OLD=2; T=a=b");
    }

    #[cfg(windows)]
    #[test]
    fn takes_the_browsers_cookies_for_the_same_session_only() {
        let s = Session(Arc::new(Mutex::new(parse("SAPISID=a; __Secure-1PSIDTS=1"))));
        assert!(!s.replace("SAPISID=other", "SAPISID=a; __Secure-1PSIDTS=2"));
        assert!(!s.replace("SAPISID=a", "PREF=1"));
        assert_eq!(header(&s.0.lock().unwrap()), "SAPISID=a; __Secure-1PSIDTS=1");
        assert!(s.replace("SAPISID=a", "SAPISID=a; __Secure-1PSIDTS=2"));
        assert!(!s.replace("SAPISID=a", "SAPISID=a; __Secure-1PSIDTS=2; SIDCC=3"));
        assert_eq!(header(&s.0.lock().unwrap()), "SAPISID=a; __Secure-1PSIDTS=2; SIDCC=3");
    }

    #[test]
    fn the_first_account_stays_where_the_only_one_was() {
        let name = |n| place("session", n).map(|p| p.file_name().unwrap().to_str().unwrap().to_owned());
        if data_dir().is_some() {
            assert_eq!([name(0), name(1), name(3)].map(Option::unwrap), ["session", "session-1", "session-3"]);
        }
    }

    #[cfg(windows)]
    #[test]
    fn windows_seals_and_opens() {
        let sealed = dpapi(b"SAPISID=a", true).unwrap();
        assert!(!sealed.windows(9).any(|w| w == b"SAPISID=a"));
        assert_eq!(dpapi(&sealed, false).unwrap(), b"SAPISID=a");
        assert_eq!(dpapi(b"not sealed", false), None);
    }
}
