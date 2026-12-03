use serde::{Deserialize, Serialize};

use crate::error::DomainError;
use crate::transform::Transform;

/// The kind of a source in a scene.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum SourceKind {
    /// Camera capture source.
    Camera,
    /// Screen capture source.
    Screen,
    /// Avatar/virtual character source.
    Avatar,
    /// Media playback source.
    Media,
    /// Overlay/graphics source.
    Overlay,
    /// Text source.
    Text,
}

/// A visual/audio source placed in a scene.
///
/// Sources are ordered inside a [`crate::scene::Scene`]; order represents layer
/// order (later elements render on top).
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct Source {
    id: String,
    name: String,
    kind: SourceKind,
    visible: bool,
    transform: Transform,
    audio_channel_id: Option<String>,
}

impl Source {
    /// Creates a new visible source with a default transform.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::InvalidOperation`] when `id` or `name` is empty.
    pub fn new(
        id: impl Into<String>,
        name: impl Into<String>,
        kind: SourceKind,
    ) -> Result<Self, DomainError> {
        let id = id.into();
        let name = name.into();
        validate_id_name(&id, &name)?;
        Ok(Self {
            id,
            name,
            kind,
            visible: true,
            transform: Transform::default(),
            audio_channel_id: None,
        })
    }

    /// Creates a new source with an explicit transform.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::InvalidOperation`] when `id` or `name` is empty.
    pub fn with_transform(
        id: impl Into<String>,
        name: impl Into<String>,
        kind: SourceKind,
        transform: Transform,
    ) -> Result<Self, DomainError> {
        let mut source = Self::new(id, name, kind)?;
        source.transform = transform;
        Ok(source)
    }

    /// Validates all field values.
    ///
    /// Useful after deserialization from untrusted data.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::InvalidOperation`] for empty id/name and
    /// propagates transform validation errors.
    pub fn validate(&self) -> Result<(), DomainError> {
        validate_id_name(&self.id, &self.name)?;
        self.transform.validate()
    }

    /// Source identifier.
    pub fn id(&self) -> &str {
        &self.id
    }

    /// Human-readable source name.
    pub fn name(&self) -> &str {
        &self.name
    }

    /// Source kind.
    pub fn kind(&self) -> SourceKind {
        self.kind
    }

    /// Whether the source is visible.
    pub fn is_visible(&self) -> bool {
        self.visible
    }

    /// The source transform.
    pub fn transform(&self) -> &Transform {
        &self.transform
    }

    /// Mutable access to the source transform.
    pub fn transform_mut(&mut self) -> &mut Transform {
        &mut self.transform
    }

    /// The audio channel referenced by this source, if any.
    pub fn audio_channel_id(&self) -> Option<&str> {
        self.audio_channel_id.as_deref()
    }

    /// Sets visibility.
    pub fn set_visible(&mut self, visible: bool) {
        self.visible = visible;
    }

    /// Toggles visibility and returns the new state.
    pub fn toggle_visible(&mut self) -> bool {
        self.visible = !self.visible;
        self.visible
    }

    /// Replaces the transform.
    pub fn set_transform(&mut self, transform: Transform) {
        self.transform = transform;
    }

    /// Renames the source.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::InvalidOperation`] when the name is empty.
    pub fn set_name(&mut self, name: impl Into<String>) -> Result<(), DomainError> {
        let name = name.into();
        if name.trim().is_empty() {
            return Err(DomainError::InvalidOperation(
                "source name must not be empty".into(),
            ));
        }
        self.name = name;
        Ok(())
    }

    /// Sets the referenced audio channel id.
    ///
    /// This mutates only the source. When the source belongs to a
    /// [`crate::project::Project`], use [`crate::project::Project::set_source_audio_channel`]
    /// instead so the channel binding stays coherent.
    pub fn set_audio_channel_id(&mut self, channel_id: Option<String>) {
        self.audio_channel_id = channel_id;
    }
}

fn validate_id_name(id: &str, name: &str) -> Result<(), DomainError> {
    if id.trim().is_empty() {
        return Err(DomainError::InvalidOperation(
            "source id must not be empty".into(),
        ));
    }
    if name.trim().is_empty() {
        return Err(DomainError::InvalidOperation(
            "source name must not be empty".into(),
        ));
    }
    Ok(())
}
