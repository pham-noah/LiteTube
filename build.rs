fn main() {
    // application icon (resource id 1 is what the window and taskbar use)
    #[cfg(windows)]
    {
        println!("cargo:rerun-if-changed=assets/litetube.rc");
        println!("cargo:rerun-if-changed=assets/litetube.ico");
        println!("cargo:rerun-if-changed=assets/accent");
        let _ = embed_resource::compile("assets/litetube.rc", embed_resource::NONE);
    }
}
