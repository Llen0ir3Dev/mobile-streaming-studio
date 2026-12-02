//! NEXUS application core.
//!
//! Cross-platform application logic lives here: state management,
//! orchestration, configuration and persistence.

use log::info;

/// Initializes the NEXUS application core.
pub fn init() {
    info!("NEXUS app-core initialized");
}

#[cfg(target_os = "android")]
#[no_mangle]
fn android_main(_app: winit::platform::android::activity::AndroidApp) {
    android_logger::init_once(android_logger::Config::default().with_max_level(
        android_logger::LevelFilter::Info,
    ));

    log::info!("hello world");
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn init_does_not_panic() {
        init();
    }
}
