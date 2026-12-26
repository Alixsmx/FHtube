fn main() {
    // The icon on fhtube.exe itself (Explorer, shortcuts, the taskbar when pinned), and the
        // name Task Manager shows.
    #[cfg(windows)]
    {
        if let Err(e) = winresource::WindowsResource::new()
            .set_icon("assets/icon.ico")
            .set("FileDescription", "FHTube")
            .set("ProductName", "FHTube")
            .set("CompanyName", "FHTube")
            .set("LegalCopyright", "GPL-3.0, github.com/Alixsmx/FHtube")
            .set("OriginalFilename", "fhtube.exe")
            .set("InternalName", "fhtube")
            .set_manifest(include_str!("packaging/fhtube.manifest"))
            .compile() {
            println!("cargo:warning=no exe details: {e}");
        }
    }
}
