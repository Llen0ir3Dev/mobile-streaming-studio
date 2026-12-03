use serde::{Deserialize, Serialize};

use crate::error::DomainError;
use crate::source::Source;

/// A scene containing an ordered list of sources.
///
/// Source order is layer order: the last source in [`Scene::sources`] renders
/// on top.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct Scene {
    id: String,
    name: String,
    sources: Vec<Source>,
    active: bool,
}

impl Scene {
    /// Creates a new scene with no sources.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::InvalidOperation`] when `id` or `name` is empty.
    pub fn new(id: impl Into<String>, name: impl Into<String>) -> Result<Self, DomainError> {
        let id = id.into();
        let name = name.into();
        validate_id_name(&id, &name)?;
        Ok(Self {
            id,
            name,
            sources: Vec::new(),
            active: false,
        })
    }

    /// Validates scene fields and all contained sources.
    ///
    /// Useful after deserialization from untrusted data.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::InvalidOperation`] for empty id/name and
    /// propagates source validation errors.
    pub fn validate(&self) -> Result<(), DomainError> {
        validate_id_name(&self.id, &self.name)?;
        for source in &self.sources {
            source.validate()?;
        }
        Ok(())
    }

    /// Scene identifier.
    pub fn id(&self) -> &str {
        &self.id
    }

    /// Human-readable scene name.
    pub fn name(&self) -> &str {
        &self.name
    }

    /// Whether this scene is the active/selected scene.
    pub fn is_active(&self) -> bool {
        self.active
    }

    /// Sources in layer order.
    pub fn sources(&self) -> &[Source] {
        &self.sources
    }

    /// Mutable sources in layer order.
    pub(crate) fn sources_mut(&mut self) -> &mut [Source] {
        &mut self.sources
    }

    /// Finds a source by id.
    pub fn source(&self, source_id: &str) -> Option<&Source> {
        self.sources.iter().find(|s| s.id() == source_id)
    }

    /// Finds a mutable source by id.
    pub(crate) fn source_mut(&mut self, source_id: &str) -> Option<&mut Source> {
        self.sources.iter_mut().find(|s| s.id() == source_id)
    }

    /// Adds a source at the top of the layer stack.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::DuplicateId`] when a source with the same id
    /// already exists in the scene.
    pub(crate) fn add_source(&mut self, source: Source) -> Result<(), DomainError> {
        if self.sources.iter().any(|s| s.id() == source.id()) {
            return Err(DomainError::DuplicateId(source.id().to_owned()));
        }
        self.sources.push(source);
        Ok(())
    }

    /// Inserts a source at a specific layer index.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::DuplicateId`] when the source id already exists.
    /// Returns [`DomainError::InvalidOperation`] when `index` is out of bounds.
    pub(crate) fn insert_source(
        &mut self,
        index: usize,
        source: Source,
    ) -> Result<(), DomainError> {
        if self.sources.iter().any(|s| s.id() == source.id()) {
            return Err(DomainError::DuplicateId(source.id().to_owned()));
        }
        if index > self.sources.len() {
            return Err(DomainError::InvalidOperation(format!(
                "source index {index} out of bounds for {} sources",
                self.sources.len()
            )));
        }
        self.sources.insert(index, source);
        Ok(())
    }

    /// Removes a source by id and returns it.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::NotFound`] when the source does not exist.
    pub(crate) fn remove_source(&mut self, source_id: &str) -> Result<Source, DomainError> {
        let index = self
            .sources
            .iter()
            .position(|s| s.id() == source_id)
            .ok_or_else(|| DomainError::NotFound(format!("source '{source_id}'")))?;
        Ok(self.sources.remove(index))
    }

    /// Moves a source to a new layer index.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::NotFound`] when the source does not exist.
    /// Returns [`DomainError::InvalidOperation`] when `new_index` is out of
    /// bounds.
    pub(crate) fn reorder_source(
        &mut self,
        source_id: &str,
        new_index: usize,
    ) -> Result<(), DomainError> {
        let old_index = self
            .sources
            .iter()
            .position(|s| s.id() == source_id)
            .ok_or_else(|| DomainError::NotFound(format!("source '{source_id}'")))?;
        if new_index >= self.sources.len() {
            return Err(DomainError::InvalidOperation(format!(
                "source index {new_index} out of bounds for {} sources",
                self.sources.len()
            )));
        }
        let source = self.sources.remove(old_index);
        self.sources.insert(new_index, source);
        Ok(())
    }

    /// Renames the scene.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::InvalidOperation`] when the name is empty.
    pub(crate) fn set_name(&mut self, name: impl Into<String>) -> Result<(), DomainError> {
        let name = name.into();
        if name.trim().is_empty() {
            return Err(DomainError::InvalidOperation(
                "scene name must not be empty".into(),
            ));
        }
        self.name = name;
        Ok(())
    }

    pub(crate) fn set_active(&mut self, active: bool) {
        self.active = active;
    }
}

fn validate_id_name(id: &str, name: &str) -> Result<(), DomainError> {
    if id.trim().is_empty() {
        return Err(DomainError::InvalidOperation(
            "scene id must not be empty".into(),
        ));
    }
    if name.trim().is_empty() {
        return Err(DomainError::InvalidOperation(
            "scene name must not be empty".into(),
        ));
    }
    Ok(())
}
