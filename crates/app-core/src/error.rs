use std::fmt;

/// Domain-level errors for the VEYRA app core.
#[derive(Debug, Clone, PartialEq)]
pub enum DomainError {
    /// A transform field was invalid.
    InvalidTransform(String),
    /// An audio channel volume was outside `0.0..=1.0`.
    InvalidVolume(f32),
    /// An opacity value was outside `0.0..=1.0`.
    InvalidOpacity(f32),
    /// A requested entity was not found.
    NotFound(String),
    /// An entity with the same id already exists.
    DuplicateId(String),
    /// An entity with the same name already exists where uniqueness is required.
    DuplicateName(String),
    /// An operation was invalid in the current state.
    InvalidOperation(String),
}

impl fmt::Display for DomainError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            Self::InvalidTransform(msg) => write!(f, "invalid transform: {msg}"),
            Self::InvalidVolume(v) => write!(f, "invalid volume {v}: expected 0.0..=1.0"),
            Self::InvalidOpacity(v) => write!(f, "invalid opacity {v}: expected 0.0..=1.0"),
            Self::NotFound(msg) => write!(f, "not found: {msg}"),
            Self::DuplicateId(id) => write!(f, "duplicate id: {id}"),
            Self::DuplicateName(name) => write!(f, "duplicate name: {name}"),
            Self::InvalidOperation(msg) => write!(f, "invalid operation: {msg}"),
        }
    }
}

impl std::error::Error for DomainError {}
