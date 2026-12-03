//! VEYRA application core.
//!
//! Cross-platform application logic lives here: state management,
//! orchestration, configuration and persistence.
//!
//! The Phase 3 domain model provides scenes, ordered sources, transforms, and
//! audio channels that can be consumed by the Android application through a
//! thin JNI bridge.
//!
//! Serialization note: `serde`/`serde_json` are used for domain serialization
//! because the model crosses the JNI boundary and benefits from a stable,
//! inspectable wire format. This is a lightweight, already-justified dependency.

pub mod audio;
pub mod error;
pub mod project;
pub mod scene;
pub mod source;
pub mod transform;

pub use audio::AudioChannel;
pub use error::DomainError;
pub use project::{Project, SceneCollection};
pub use scene::Scene;
pub use source::{Source, SourceKind};
pub use transform::Transform;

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
