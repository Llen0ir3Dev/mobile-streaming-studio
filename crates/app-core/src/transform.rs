use serde::{Deserialize, Serialize};

use crate::error::DomainError;

/// Spatial transform for a source on the canvas.
///
/// Coordinates and sizes are expressed in canvas units. Opacity is normalized
/// to `0.0..=1.0`.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct Transform {
    x: f32,
    y: f32,
    width: f32,
    height: f32,
    rotation: f32,
    opacity: f32,
}

impl Transform {
    /// Creates a validated transform.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::InvalidTransform`] when width or height is
    /// negative or not finite, or when coordinates/rotation are not finite.
    /// Returns [`DomainError::InvalidOpacity`] when opacity is outside
    /// `0.0..=1.0` or not finite.
    pub fn new(
        x: f32,
        y: f32,
        width: f32,
        height: f32,
        rotation: f32,
        opacity: f32,
    ) -> Result<Self, DomainError> {
        validate_finite(x, "x")?;
        validate_finite(y, "y")?;
        validate_finite(rotation, "rotation")?;
        validate_non_negative_finite(width, "width")?;
        validate_non_negative_finite(height, "height")?;
        validate_opacity(opacity)?;
        Ok(Self {
            x,
            y,
            width,
            height,
            rotation,
            opacity,
        })
    }

    /// Validates all field values.
    ///
    /// Useful after deserialization from untrusted data.
    ///
    /// # Errors
    ///
    /// Returns [`DomainError::InvalidTransform`] or
    /// [`DomainError::InvalidOpacity`] when any field is invalid.
    pub fn validate(&self) -> Result<(), DomainError> {
        validate_finite(self.x, "x")?;
        validate_finite(self.y, "y")?;
        validate_finite(self.rotation, "rotation")?;
        validate_non_negative_finite(self.width, "width")?;
        validate_non_negative_finite(self.height, "height")?;
        validate_opacity(self.opacity)?;
        Ok(())
    }

    /// Horizontal position in canvas units.
    pub fn x(&self) -> f32 {
        self.x
    }

    /// Vertical position in canvas units.
    pub fn y(&self) -> f32 {
        self.y
    }

    /// Width in canvas units. Always non-negative and finite.
    pub fn width(&self) -> f32 {
        self.width
    }

    /// Height in canvas units. Always non-negative and finite.
    pub fn height(&self) -> f32 {
        self.height
    }

    /// Rotation in degrees.
    pub fn rotation(&self) -> f32 {
        self.rotation
    }

    /// Opacity normalized to `0.0..=1.0`.
    pub fn opacity(&self) -> f32 {
        self.opacity
    }

    /// Updates the position.
    pub fn set_position(&mut self, x: f32, y: f32) -> Result<(), DomainError> {
        validate_finite(x, "x")?;
        validate_finite(y, "y")?;
        self.x = x;
        self.y = y;
        Ok(())
    }

    /// Updates the size.
    pub fn set_size(&mut self, width: f32, height: f32) -> Result<(), DomainError> {
        validate_non_negative_finite(width, "width")?;
        validate_non_negative_finite(height, "height")?;
        self.width = width;
        self.height = height;
        Ok(())
    }

    /// Updates the rotation in degrees.
    pub fn set_rotation(&mut self, rotation: f32) -> Result<(), DomainError> {
        validate_finite(rotation, "rotation")?;
        self.rotation = rotation;
        Ok(())
    }

    /// Updates the opacity.
    pub fn set_opacity(&mut self, opacity: f32) -> Result<(), DomainError> {
        validate_opacity(opacity)?;
        self.opacity = opacity;
        Ok(())
    }
}

impl Default for Transform {
    fn default() -> Self {
        Self {
            x: 0.0,
            y: 0.0,
            width: 1920.0,
            height: 1080.0,
            rotation: 0.0,
            opacity: 1.0,
        }
    }
}

fn validate_finite(value: f32, field: &str) -> Result<(), DomainError> {
    if value.is_finite() {
        Ok(())
    } else {
        Err(DomainError::InvalidTransform(format!(
            "{field} must be finite, got {value}"
        )))
    }
}

fn validate_non_negative_finite(value: f32, field: &str) -> Result<(), DomainError> {
    if value.is_finite() && value >= 0.0 {
        Ok(())
    } else {
        Err(DomainError::InvalidTransform(format!(
            "{field} must be finite and non-negative, got {value}"
        )))
    }
}

fn validate_opacity(value: f32) -> Result<(), DomainError> {
    if value.is_finite() && (0.0..=1.0).contains(&value) {
        Ok(())
    } else {
        Err(DomainError::InvalidOpacity(value))
    }
}
