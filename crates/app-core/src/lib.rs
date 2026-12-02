//! VEYRA application core.
//!
//! Cross-platform application logic lives here: state management,
//! orchestration, configuration and persistence.
//!
//! A future revision exposes this core to the Android application through a
//! thin JNI bridge.

use log::info;

/// Initializes the VEYRA application core.
pub fn init() {
    info!("VEYRA app-core initialized");
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn init_does_not_panic() {
        init();
    }
}
