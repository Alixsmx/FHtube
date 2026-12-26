fn main() {
    // The heart icon on fhtube.exe itself (Explorer, shortcuts, the taskbar when pinned), and the
        // name Task Manager shows.
    #[cfg(windows)]
    {
        if let Err(e) = winresource::WindowsResource::new().set_icon("assets/icon.ico").set("FileDescription", "FHTube").set("ProductName", "FHTube").compile() {
            println!("cargo:warning=no exe icon: {e}");
        }
    }
}
