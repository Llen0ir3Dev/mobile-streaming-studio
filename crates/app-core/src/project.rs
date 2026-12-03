use serde::{Deserialize, Serialize};

use crate::audio::AudioChannel;
use crate::error::DomainError;
use crate::scene::Scene;
use crate::source::Source;
use crate::transform::Transform;

/// Root domain model owning scenes and audio channels.
///
/// `Project` enforces project-wide invariants:
/// - scene ids are unique
/// - scene names are unique
/// - audio channel ids are unique
/// - audio channel names are unique
/// - source ids are unique across all scenes
/// - at most one scene is active at a time
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct Project {
    scenes: Vec<Scene>,
    audio_channels: Vec<AudioChannel>,
}

impl Project {
    /// Creates an empty project.
    pub fn new() -> Self {
        Self {
            scenes: Vec::new(),
            audio_channels: Vec::new(),
        }
    }

    /// All scenes in insertion order.
    pub fn scenes(&self) -> &[Scene] {
        &self.scenes
    }

    /// All audio channels.
    pub fn audio_channels(&self) -> &[AudioChannel] {
        &self.audio_channels
    }

    /// Returns the active scene, if any.
    pub fn active_scene(&self) -> Option<&Scene> {
        self.scenes.iter().find(|s| s.is_active())
    }

    /// Returns the active scene mutably, if any.
    pub fn active_scene_mut(&mut self) -> Option<&mut Scene> {
        self.scenes.iter_mut().find(|s| s.is_active())
    }

    /// Finds a scene by id.
    pub fn scene(&self, scene_id: &str) -> Option<&Scene> {
        self.scenes.iter().find(|s| s.id() == scene_id)
    }

    /// Finds a mutable scene by id.
    pub fn scene_mut(&mut self, scene_id: &str) -> Option<&mut Scene> {
        self.scenes.iter_mut().find(|s| s.id() == scene_id)
    }

    /// Finds an audio channel by id.
    pub fn audio_channel(&self, channel_id: &str) -> Option<&AudioChannel> {
        self.audio_channels.iter().find(|c| c.id() == channel_id)
    }

    /// Finds a mutable audio channel by id.
    pub(crate) fn audio_channel_mut(&mut self, channel_id: &str) -> Option<&mut AudioChannel> {
        self.audio_channels
            .iter_mut()
            .find(|c| c.id() == channel_id)
    }

    /// Adds a scene.
    ///
    /// If the project has no active scene, the added scene becomes active.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::DuplicateId`] or [`DomainError::DuplicateName`]
    /// when the scene conflicts with an existing scene. Returns
    /// [`DomainError::DuplicateId`] when any source id in the scene already
    /// exists in the project.
    pub fn add_scene(&mut self, mut scene: Scene) -> Result<(), DomainError> {
        if self.scenes.iter().any(|s| s.id() == scene.id()) {
            return Err(DomainError::DuplicateId(scene.id().to_owned()));
        }
        if self.scenes.iter().any(|s| s.name() == scene.name()) {
            return Err(DomainError::DuplicateName(scene.name().to_owned()));
        }
        for source in scene.sources() {
            if self.contains_source(source.id()) {
                return Err(DomainError::DuplicateId(source.id().to_owned()));
            }
        }
        let should_activate = !self.scenes.iter().any(|s| s.is_active());
        if should_activate {
            scene.set_active(true);
        } else {
            scene.set_active(false);
        }
        self.scenes.push(scene);
        Ok(())
    }

    /// Removes a scene by id and returns it.
    ///
    /// Sources removed with the scene unbind their corresponding audio channels.
    /// If the active scene is removed, the first remaining scene becomes active.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::NotFound`] when the scene does not exist.
    pub fn remove_scene(&mut self, scene_id: &str) -> Result<Scene, DomainError> {
        let index = self
            .scenes
            .iter()
            .position(|s| s.id() == scene_id)
            .ok_or_else(|| DomainError::NotFound(format!("scene '{scene_id}'")))?;
        let was_active = self.scenes[index].is_active();
        let removed = self.scenes.remove(index);
        for source in removed.sources() {
            self.unbind_audio_channel_for_source(source.id());
        }
        if was_active {
            if let Some(first) = self.scenes.first_mut() {
                first.set_active(true);
            }
        }
        Ok(removed)
    }

    /// Selects the active scene.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::NotFound`] when the scene does not exist.
    pub fn select_scene(&mut self, scene_id: &str) -> Result<(), DomainError> {
        if !self.scenes.iter().any(|s| s.id() == scene_id) {
            return Err(DomainError::NotFound(format!("scene '{scene_id}'")));
        }
        for scene in &mut self.scenes {
            let active = scene.id() == scene_id;
            scene.set_active(active);
        }
        Ok(())
    }

    /// Renames a scene, enforcing project-wide name uniqueness.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::NotFound`] when the scene does not exist.
    /// Returns [`DomainError::InvalidOperation`] when the name is empty.
    /// Returns [`DomainError::DuplicateName`] when another scene already uses
    /// the name.
    pub fn rename_scene(
        &mut self,
        scene_id: &str,
        name: impl Into<String>,
    ) -> Result<(), DomainError> {
        let name = name.into();
        if name.trim().is_empty() {
            return Err(DomainError::InvalidOperation(
                "scene name must not be empty".into(),
            ));
        }
        if self
            .scenes
            .iter()
            .any(|s| s.id() != scene_id && s.name() == name)
        {
            return Err(DomainError::DuplicateName(name));
        }
        let scene = self
            .scene_mut(scene_id)
            .ok_or_else(|| DomainError::NotFound(format!("scene '{scene_id}'")))?;
        scene.set_name(name)
    }

    /// Adds an audio channel.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::DuplicateId`] or [`DomainError::DuplicateName`]
    /// when the channel conflicts with an existing channel.
    pub fn add_audio_channel(&mut self, channel: AudioChannel) -> Result<(), DomainError> {
        if self.audio_channels.iter().any(|c| c.id() == channel.id()) {
            return Err(DomainError::DuplicateId(channel.id().to_owned()));
        }
        if self
            .audio_channels
            .iter()
            .any(|c| c.name() == channel.name())
        {
            return Err(DomainError::DuplicateName(channel.name().to_owned()));
        }
        self.audio_channels.push(channel);
        Ok(())
    }

    /// Renames an audio channel, enforcing project-wide name uniqueness.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::NotFound`] when the channel does not exist.
    /// Returns [`DomainError::InvalidOperation`] when the name is empty.
    /// Returns [`DomainError::DuplicateName`] when another channel already uses
    /// the name.
    pub fn rename_audio_channel(
        &mut self,
        channel_id: &str,
        name: impl Into<String>,
    ) -> Result<(), DomainError> {
        let name = name.into();
        if name.trim().is_empty() {
            return Err(DomainError::InvalidOperation(
                "audio channel name must not be empty".into(),
            ));
        }
        if self
            .audio_channels
            .iter()
            .any(|c| c.id() != channel_id && c.name() == name)
        {
            return Err(DomainError::DuplicateName(name));
        }
        let channel = self
            .audio_channel_mut(channel_id)
            .ok_or_else(|| DomainError::NotFound(format!("audio channel '{channel_id}'")))?;
        channel.set_name(name)
    }

    /// Sets an audio channel muted state.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::NotFound`] when the channel does not exist.
    pub fn set_audio_channel_muted(
        &mut self,
        channel_id: &str,
        muted: bool,
    ) -> Result<(), DomainError> {
        let channel = self
            .audio_channel_mut(channel_id)
            .ok_or_else(|| DomainError::NotFound(format!("audio channel '{channel_id}'")))?;
        channel.set_muted(muted);
        Ok(())
    }

    /// Toggles an audio channel muted state and returns the new state.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::NotFound`] when the channel does not exist.
    pub fn toggle_audio_channel_muted(&mut self, channel_id: &str) -> Result<bool, DomainError> {
        let channel = self
            .audio_channel_mut(channel_id)
            .ok_or_else(|| DomainError::NotFound(format!("audio channel '{channel_id}'")))?;
        Ok(channel.toggle_muted())
    }

    /// Sets an audio channel volume.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::NotFound`] when the channel does not exist.
    /// Returns [`DomainError::InvalidVolume`] when volume is outside
    /// `0.0..=1.0` or not finite.
    pub fn set_audio_channel_volume(
        &mut self,
        channel_id: &str,
        volume: f32,
    ) -> Result<(), DomainError> {
        let channel = self
            .audio_channel_mut(channel_id)
            .ok_or_else(|| DomainError::NotFound(format!("audio channel '{channel_id}'")))?;
        channel.set_volume(volume)
    }

    /// Validates all project-wide invariants.
    ///
    /// Useful after deserialization from untrusted or older data. Returns a
    /// [`DomainError`] describing the first violation found.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::DuplicateId`] or [`DomainError::DuplicateName`]
    /// for id/name conflicts, [`DomainError::InvalidOperation`] for more than
    /// one active scene, and [`DomainError::NotFound`] for dangling references.
    pub fn validate(&self) -> Result<(), DomainError> {
        let mut scene_ids = std::collections::HashSet::new();
        let mut scene_names = std::collections::HashSet::new();
        let mut source_ids = std::collections::HashSet::new();
        let mut active_count = 0usize;

        for scene in &self.scenes {
            scene.validate()?;
            if !scene_ids.insert(scene.id()) {
                return Err(DomainError::DuplicateId(scene.id().to_owned()));
            }
            if !scene_names.insert(scene.name()) {
                return Err(DomainError::DuplicateName(scene.name().to_owned()));
            }
            if scene.is_active() {
                active_count += 1;
            }
            for source in scene.sources() {
                if !source_ids.insert(source.id()) {
                    return Err(DomainError::DuplicateId(source.id().to_owned()));
                }
                if let Some(channel_id) = source.audio_channel_id() {
                    let channel = self.audio_channel(channel_id).ok_or_else(|| {
                        DomainError::NotFound(format!("audio channel '{channel_id}'"))
                    })?;
                    if channel.bound_source_id() != Some(source.id()) {
                        return Err(DomainError::InvalidOperation(format!(
                            "source '{}' references channel '{}' but channel is bound to {:?}",
                            source.id(),
                            channel_id,
                            channel.bound_source_id()
                        )));
                    }
                }
            }
        }

        if active_count > 1 {
            return Err(DomainError::InvalidOperation(
                "at most one scene may be active".into(),
            ));
        }

        let mut channel_ids = std::collections::HashSet::new();
        let mut channel_names = std::collections::HashSet::new();
        for channel in &self.audio_channels {
            channel.validate()?;
            if !channel_ids.insert(channel.id()) {
                return Err(DomainError::DuplicateId(channel.id().to_owned()));
            }
            if !channel_names.insert(channel.name()) {
                return Err(DomainError::DuplicateName(channel.name().to_owned()));
            }
            if let Some(source_id) = channel.bound_source_id() {
                let source = self
                    .scenes
                    .iter()
                    .flat_map(|s| s.sources())
                    .find(|s| s.id() == source_id)
                    .ok_or_else(|| DomainError::NotFound(format!("source '{source_id}'")))?;
                if source.audio_channel_id() != Some(channel.id()) {
                    return Err(DomainError::InvalidOperation(format!(
                        "channel '{}' is bound to source '{}' but source references {:?}",
                        channel.id(),
                        source_id,
                        source.audio_channel_id()
                    )));
                }
            }
        }
        Ok(())
    }

    /// Removes an audio channel by id.
    ///
    /// Any source referencing the channel has its audio reference cleared.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::NotFound`] when the channel does not exist.
    pub fn remove_audio_channel(&mut self, channel_id: &str) -> Result<AudioChannel, DomainError> {
        let index = self
            .audio_channels
            .iter()
            .position(|c| c.id() == channel_id)
            .ok_or_else(|| DomainError::NotFound(format!("audio channel '{channel_id}'")))?;
        let removed = self.audio_channels.remove(index);
        for scene in &mut self.scenes {
            for source in scene.sources_mut() {
                if source.audio_channel_id() == Some(channel_id) {
                    source.set_audio_channel_id(None);
                }
            }
        }
        Ok(removed)
    }

    /// Adds a source to a scene at the top of the layer stack.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::NotFound`] when the scene does not exist.
    /// Returns [`DomainError::DuplicateId`] when the source id already exists
    /// in the project. Returns [`DomainError::NotFound`] when the source
    /// references an unknown audio channel.
    pub fn add_source(&mut self, scene_id: &str, source: Source) -> Result<(), DomainError> {
        self.ensure_scene_exists(scene_id)?;
        if self.contains_source(source.id()) {
            return Err(DomainError::DuplicateId(source.id().to_owned()));
        }
        if let Some(channel_id) = source.audio_channel_id() {
            self.ensure_audio_channel_exists(channel_id)?;
        }

        let source_id = source.id().to_owned();
        let requested_channel = source.audio_channel_id().map(str::to_owned);

        // If the channel is already bound to another source, clear that binding.
        if let Some(ref channel_id) = requested_channel {
            let previous_source = self
                .audio_channel(channel_id)
                .and_then(|c| c.bound_source_id().map(str::to_owned));
            if let Some(previous_source_id) = previous_source {
                if previous_source_id != source_id {
                    if let Some((scene_idx, source_idx)) =
                        self.find_source_index(&previous_source_id)
                    {
                        self.scenes[scene_idx].sources_mut()[source_idx].set_audio_channel_id(None);
                    }
                }
            }
        }

        let scene = self.scene_mut(scene_id).expect("scene checked above");
        scene.add_source(source)?;

        if let Some(channel_id) = requested_channel {
            if let Some(channel) = self.audio_channel_mut(&channel_id) {
                channel.bind_source(&source_id);
            }
        }
        Ok(())
    }

    /// Removes a source from a scene.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::NotFound`] when the scene or source does not exist.
    pub fn remove_source(
        &mut self,
        scene_id: &str,
        source_id: &str,
    ) -> Result<Source, DomainError> {
        let scene = self
            .scene_mut(scene_id)
            .ok_or_else(|| DomainError::NotFound(format!("scene '{scene_id}'")))?;
        let removed = scene.remove_source(source_id)?;
        self.unbind_audio_channel_for_source(source_id);
        Ok(removed)
    }

    /// Reorders a source within a scene.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::NotFound`] when the scene or source does not exist.
    /// Returns [`DomainError::InvalidOperation`] when the index is out of bounds.
    pub fn reorder_source(
        &mut self,
        scene_id: &str,
        source_id: &str,
        new_index: usize,
    ) -> Result<(), DomainError> {
        let scene = self
            .scene_mut(scene_id)
            .ok_or_else(|| DomainError::NotFound(format!("scene '{scene_id}'")))?;
        scene.reorder_source(source_id, new_index)
    }

    /// Moves a source from one scene to another, inserting at `new_index`.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::NotFound`] when scenes or source do not exist.
    /// Returns [`DomainError::InvalidOperation`] when the target index is out
    /// of bounds or source/target scenes are the same.
    pub fn move_source_between_scenes(
        &mut self,
        from_scene_id: &str,
        to_scene_id: &str,
        source_id: &str,
        new_index: usize,
    ) -> Result<(), DomainError> {
        if from_scene_id == to_scene_id {
            return Err(DomainError::InvalidOperation(
                "source move target scene must differ from source scene".into(),
            ));
        }
        if !self.scenes.iter().any(|s| s.id() == to_scene_id) {
            return Err(DomainError::NotFound(format!("scene '{to_scene_id}'")));
        }
        let source = {
            let from = self
                .scene_mut(from_scene_id)
                .ok_or_else(|| DomainError::NotFound(format!("scene '{from_scene_id}'")))?;
            from.remove_source(source_id)?
        };
        let to = self.scene_mut(to_scene_id).expect("target checked above");
        if let Err(err) = to.insert_source(new_index, source.clone()) {
            // Restore source to origin to keep project coherent on failure.
            let from = self.scene_mut(from_scene_id).expect("source scene exists");
            from.add_source(source)
                .expect("restoring moved source should succeed");
            return Err(err);
        }
        Ok(())
    }

    /// Toggles visibility for a source.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::NotFound`] when the scene or source does not exist.
    pub fn toggle_source_visibility(
        &mut self,
        scene_id: &str,
        source_id: &str,
    ) -> Result<bool, DomainError> {
        let source = self.find_source_mut(scene_id, source_id)?;
        Ok(source.toggle_visible())
    }

    /// Sets source visibility.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::NotFound`] when the scene or source does not exist.
    pub fn set_source_visibility(
        &mut self,
        scene_id: &str,
        source_id: &str,
        visible: bool,
    ) -> Result<(), DomainError> {
        let source = self.find_source_mut(scene_id, source_id)?;
        source.set_visible(visible);
        Ok(())
    }

    /// Updates a source transform.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::NotFound`] when the scene or source does not exist.
    pub fn update_source_transform(
        &mut self,
        scene_id: &str,
        source_id: &str,
        transform: Transform,
    ) -> Result<(), DomainError> {
        let source = self.find_source_mut(scene_id, source_id)?;
        source.set_transform(transform);
        Ok(())
    }

    /// Assigns an audio channel to a source, keeping channel bindings coherent.
    ///
    /// Passing `None` unbinds the source from its current channel. If the
    /// channel was previously bound to another source, that source is unbound.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::NotFound`] when scene/source/channel do not exist.
    pub fn set_source_audio_channel(
        &mut self,
        scene_id: &str,
        source_id: &str,
        channel_id: Option<String>,
    ) -> Result<(), DomainError> {
        if let Some(ref channel_id) = channel_id {
            self.ensure_audio_channel_exists(channel_id)?;
        }
        // Ensure source exists in the given scene.
        self.find_source_mut(scene_id, source_id)?;

        // Unbind current channel from this source.
        self.unbind_audio_channel_for_source(source_id);

        if let Some(channel_id) = channel_id {
            // If channel is bound to another source, clear that source reference.
            let previous_source = self
                .audio_channel(&channel_id)
                .and_then(|c| c.bound_source_id().map(str::to_owned));
            if let Some(previous_source_id) = previous_source {
                if previous_source_id != source_id {
                    if let Some((scene_idx, source_idx)) =
                        self.find_source_index(&previous_source_id)
                    {
                        self.scenes[scene_idx].sources_mut()[source_idx].set_audio_channel_id(None);
                    }
                }
            }

            if let Some(channel) = self.audio_channel_mut(&channel_id) {
                channel.bind_source(source_id);
            }
            let source = self.find_source_mut(scene_id, source_id)?;
            source.set_audio_channel_id(Some(channel_id));
        }
        Ok(())
    }

    fn find_source_mut(
        &mut self,
        scene_id: &str,
        source_id: &str,
    ) -> Result<&mut Source, DomainError> {
        let scene = self
            .scene_mut(scene_id)
            .ok_or_else(|| DomainError::NotFound(format!("scene '{scene_id}'")))?;
        scene
            .source_mut(source_id)
            .ok_or_else(|| DomainError::NotFound(format!("source '{source_id}'")))
    }

    fn contains_source(&self, source_id: &str) -> bool {
        self.scenes
            .iter()
            .flat_map(|s| s.sources())
            .any(|s| s.id() == source_id)
    }

    fn ensure_scene_exists(&self, scene_id: &str) -> Result<(), DomainError> {
        if self.scenes.iter().any(|s| s.id() == scene_id) {
            Ok(())
        } else {
            Err(DomainError::NotFound(format!("scene '{scene_id}'")))
        }
    }

    fn ensure_audio_channel_exists(&self, channel_id: &str) -> Result<(), DomainError> {
        if self.audio_channels.iter().any(|c| c.id() == channel_id) {
            Ok(())
        } else {
            Err(DomainError::NotFound(format!(
                "audio channel '{channel_id}'"
            )))
        }
    }

    fn unbind_audio_channel_for_source(&mut self, source_id: &str) {
        for channel in &mut self.audio_channels {
            if channel.bound_source_id() == Some(source_id) {
                channel.unbind_source();
            }
        }
        if let Some((scene_idx, source_idx)) = self.find_source_index(source_id) {
            self.scenes[scene_idx].sources_mut()[source_idx].set_audio_channel_id(None);
        }
    }

    fn find_source_index(&self, source_id: &str) -> Option<(usize, usize)> {
        for (scene_idx, scene) in self.scenes.iter().enumerate() {
            if let Some(source_idx) = scene.sources().iter().position(|s| s.id() == source_id) {
                return Some((scene_idx, source_idx));
            }
        }
        None
    }
}

impl Default for Project {
    fn default() -> Self {
        Self::new()
    }
}

/// Alias used by some callers when reasoning about scene collections.
pub type SceneCollection = Project;
