use serde::{Deserialize, Serialize};

use crate::error::DomainError;

/// An audio mixer channel.
///
/// Channels may be bound to a source by id. The binding is informational in the
/// domain model; [`crate::project::Project`] provides operations that keep
/// source/channel references coherent.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct AudioChannel {
    id: String,
    name: String,
    muted: bool,
    volume: f32,
    bound_source_id: Option<String>,
}

impl AudioChannel {
    /// Creates a new audio channel.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::InvalidVolume`] when volume is outside
    /// `0.0..=1.0` or not finite. Returns [`DomainError::InvalidOperation`]
    /// when `id` or `name` is empty.
    pub fn new(
        id: impl Into<String>,
        name: impl Into<String>,
        volume: f32,
    ) -> Result<Self, DomainError> {
        let id = id.into();
        let name = name.into();
        validate_id_name(&id, &name)?;
        validate_volume(volume)?;
        Ok(Self {
            id,
            name,
            muted: false,
            volume,
            bound_source_id: None,
        })
    }

    /// Validates all field values.
    ///
    /// Useful after deserialization from untrusted data.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::InvalidOperation`] for empty id/name and
    /// [`DomainError::InvalidVolume`] for an invalid volume.
    pub fn validate(&self) -> Result<(), DomainError> {
        validate_id_name(&self.id, &self.name)?;
        validate_volume(self.volume)
    }

    /// Channel identifier.
    pub fn id(&self) -> &str {
        &self.id
    }

    /// Human-readable channel name.
    pub fn name(&self) -> &str {
        &self.name
    }

    /// Whether the channel is muted.
    pub fn is_muted(&self) -> bool {
        self.muted
    }

    /// Channel volume in `0.0..=1.0`.
    pub fn volume(&self) -> f32 {
        self.volume
    }

    /// Source id bound to this channel, if any.
    pub fn bound_source_id(&self) -> Option<&str> {
        self.bound_source_id.as_deref()
    }

    /// Sets the muted state.
    pub(crate) fn set_muted(&mut self, muted: bool) {
        self.muted = muted;
    }

    /// Toggles muted state and returns the new state.
    pub(crate) fn toggle_muted(&mut self) -> bool {
        self.muted = !self.muted;
        self.muted
    }

    /// Sets the channel volume.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::InvalidVolume`] when volume is outside
    /// `0.0..=1.0` or not finite.
    pub(crate) fn set_volume(&mut self, volume: f32) -> Result<(), DomainError> {
        validate_volume(volume)?;
        self.volume = volume;
        Ok(())
    }

    /// Renames the channel.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::InvalidOperation`] when the name is empty.
    pub(crate) fn set_name(&mut self, name: impl Into<String>) -> Result<(), DomainError> {
        let name = name.into();
        if name.trim().is_empty() {
            return Err(DomainError::InvalidOperation(
                "audio channel name must not be empty".into(),
            ));
        }
        self.name = name;
        Ok(())
    }

    /// Binds this channel to a source id.
    pub(crate) fn bind_source(&mut self, source_id: impl Into<String>) {
        self.bound_source_id = Some(source_id.into());
    }

    /// Clears the source binding.
    pub(crate) fn unbind_source(&mut self) {
        self.bound_source_id = None;
    }
}

fn validate_volume(volume: f32) -> Result<(), DomainError> {
    if volume.is_finite() && (0.0..=1.0).contains(&volume) {
        Ok(())
    } else {
        Err(DomainError::InvalidVolume(volume))
    }
}

fn validate_id_name(id: &str, name: &str) -> Result<(), DomainError> {
    if id.trim().is_empty() {
        return Err(DomainError::InvalidOperation(
            "audio channel id must not be empty".into(),
        ));
    }
    if name.trim().is_empty() {
        return Err(DomainError::InvalidOperation(
            "audio channel name must not be empty".into(),
        ));
    }
    Ok(())
}
