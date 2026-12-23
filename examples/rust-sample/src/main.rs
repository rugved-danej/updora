use updora::{ExtensionHost, SemVer};

fn main() {
    let cur = SemVer::parse("1.0.0").unwrap();
    let next = SemVer::parse("1.2.0").unwrap();
    let host = ExtensionHost::new(None);
    println!(
        "Updora Rust Example | Update: {} | Extensions: {}",
        next > cur,
        host.discovered_files().len()
    );
}
