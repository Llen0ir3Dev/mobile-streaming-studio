use app_core::{
    AudioChannel, DomainError, Project, Scene, SceneCollection, Source, SourceKind, Transform,
};

fn source(id: &str, name: &str, kind: SourceKind) -> Source {
    Source::new(id, name, kind).expect("valid source")
}

fn scene(id: &str, name: &str) -> Scene {
    Scene::new(id, name).expect("valid scene")
}

fn channel(id: &str, name: &str, volume: f32) -> AudioChannel {
    AudioChannel::new(id, name, volume).expect("valid channel")
}

fn transform() -> Transform {
    Transform::new(10.0, 20.0, 640.0, 360.0, 90.0, 0.5).expect("valid transform")
}

fn source_ids(p: &Project, scene_id: &str) -> Vec<String> {
    p.scene(scene_id)
        .expect("scene exists")
        .sources()
        .iter()
        .map(|s| s.id().to_owned())
        .collect()
}

fn strings(values: &[&str]) -> Vec<String> {
    values.iter().map(|s| (*s).to_owned()).collect()
}

// --- Transform -----------------------------------------------------------

#[test]
fn transform_new_and_getters() {
    let t = transform();
    assert_eq!(t.x(), 10.0);
    assert_eq!(t.y(), 20.0);
    assert_eq!(t.width(), 640.0);
    assert_eq!(t.height(), 360.0);
    assert_eq!(t.rotation(), 90.0);
    assert_eq!(t.opacity(), 0.5);
    assert_eq!(t.validate(), Ok(()));
}

#[test]
fn transform_default_is_valid() {
    let t = Transform::default();
    assert_eq!(t.x(), 0.0);
    assert_eq!(t.y(), 0.0);
    assert_eq!(t.width(), 1920.0);
    assert_eq!(t.height(), 1080.0);
    assert_eq!(t.rotation(), 0.0);
    assert_eq!(t.opacity(), 1.0);
    assert_eq!(t.validate(), Ok(()));
}

#[test]
fn transform_rejects_negative_size() {
    assert!(matches!(
        Transform::new(0.0, 0.0, -1.0, 10.0, 0.0, 1.0),
        Err(DomainError::InvalidTransform(_))
    ));
    assert!(matches!(
        Transform::new(0.0, 0.0, 10.0, -0.1, 0.0, 1.0),
        Err(DomainError::InvalidTransform(_))
    ));
}

#[test]
fn transform_rejects_invalid_opacity() {
    assert_eq!(
        Transform::new(0.0, 0.0, 1.0, 1.0, 0.0, -0.1),
        Err(DomainError::InvalidOpacity(-0.1))
    );
    assert_eq!(
        Transform::new(0.0, 0.0, 1.0, 1.0, 0.0, 1.1),
        Err(DomainError::InvalidOpacity(1.1))
    );
    assert!(matches!(
        Transform::new(0.0, 0.0, 1.0, 1.0, 0.0, f32::NAN),
        Err(DomainError::InvalidOpacity(_))
    ));
    assert_eq!(
        Transform::new(0.0, 0.0, 1.0, 1.0, 0.0, 0.0)
            .unwrap()
            .opacity(),
        0.0
    );
    assert_eq!(
        Transform::new(0.0, 0.0, 1.0, 1.0, 0.0, 1.0)
            .unwrap()
            .opacity(),
        1.0
    );
}

#[test]
fn transform_rejects_non_finite_values() {
    assert!(matches!(
        Transform::new(f32::INFINITY, 0.0, 1.0, 1.0, 0.0, 1.0),
        Err(DomainError::InvalidTransform(_))
    ));
    assert!(matches!(
        Transform::new(0.0, f32::NEG_INFINITY, 1.0, 1.0, 0.0, 1.0),
        Err(DomainError::InvalidTransform(_))
    ));
    assert!(matches!(
        Transform::new(0.0, 0.0, f32::NAN, 1.0, 0.0, 1.0),
        Err(DomainError::InvalidTransform(_))
    ));
    assert!(matches!(
        Transform::new(0.0, 0.0, 1.0, 1.0, f32::NAN, 1.0),
        Err(DomainError::InvalidTransform(_))
    ));
}

#[test]
fn transform_setters_validate_and_preserve_state() {
    let mut t = transform();
    assert_eq!(t.set_position(-5.0, 7.0), Ok(()));
    assert_eq!((t.x(), t.y()), (-5.0, 7.0));
    assert_eq!(t.set_size(100.0, 200.0), Ok(()));
    assert_eq!((t.width(), t.height()), (100.0, 200.0));
    assert_eq!(t.set_rotation(-45.0), Ok(()));
    assert_eq!(t.rotation(), -45.0);
    assert_eq!(t.set_opacity(0.25), Ok(()));
    assert_eq!(t.opacity(), 0.25);

    assert!(t.set_size(-1.0, 10.0).is_err());
    assert_eq!((t.width(), t.height()), (100.0, 200.0));
    assert!(t.set_opacity(2.0).is_err());
    assert_eq!(t.opacity(), 0.25);
    assert!(t.set_position(f32::NAN, 0.0).is_err());
    assert_eq!((t.x(), t.y()), (-5.0, 7.0));
}

#[test]
fn transform_validate_detects_deserialized_invalid_values() {
    let json = r#"{"x":0.0,"y":0.0,"width":-1.0,"height":10.0,"rotation":0.0,"opacity":1.0}"#;
    let t: Transform = serde_json::from_str(json).expect("deserializes");
    assert!(matches!(
        t.validate(),
        Err(DomainError::InvalidTransform(_))
    ));
}

// --- AudioChannel --------------------------------------------------------

#[test]
fn audio_channel_new_and_getters() {
    let c = channel("mic", "Microphone", 0.8);
    assert_eq!(c.id(), "mic");
    assert_eq!(c.name(), "Microphone");
    assert!(!c.is_muted());
    assert_eq!(c.volume(), 0.8);
    assert_eq!(c.bound_source_id(), None);
    assert_eq!(c.validate(), Ok(()));
}

#[test]
fn audio_channel_rejects_invalid_volume() {
    assert_eq!(
        AudioChannel::new("m", "Mic", -0.01),
        Err(DomainError::InvalidVolume(-0.01))
    );
    assert_eq!(
        AudioChannel::new("m", "Mic", 1.01),
        Err(DomainError::InvalidVolume(1.01))
    );
    assert!(matches!(
        AudioChannel::new("m", "Mic", f32::NAN),
        Err(DomainError::InvalidVolume(_))
    ));
    assert_eq!(AudioChannel::new("m", "Mic", 0.0).unwrap().volume(), 0.0);
    assert_eq!(AudioChannel::new("m", "Mic", 1.0).unwrap().volume(), 1.0);
}

#[test]
fn audio_channel_rejects_empty_id_or_name() {
    assert!(matches!(
        AudioChannel::new("", "Mic", 1.0),
        Err(DomainError::InvalidOperation(_))
    ));
    assert!(matches!(
        AudioChannel::new("mic", "   ", 1.0),
        Err(DomainError::InvalidOperation(_))
    ));
}

#[test]
fn audio_channel_validate_detects_deserialized_invalid_values() {
    let json = r#"{"id":"m","name":"Mic","muted":false,"volume":2.0,"bound_source_id":null}"#;
    let c: AudioChannel = serde_json::from_str(json).expect("deserializes");
    assert_eq!(c.validate(), Err(DomainError::InvalidVolume(2.0)));
}

// --- Source --------------------------------------------------------------

#[test]
fn source_new_defaults() {
    let s = source("cam", "Camera", SourceKind::Camera);
    assert_eq!(s.id(), "cam");
    assert_eq!(s.name(), "Camera");
    assert_eq!(s.kind(), SourceKind::Camera);
    assert!(s.is_visible());
    assert_eq!(s.transform(), &Transform::default());
    assert_eq!(s.audio_channel_id(), None);
    assert_eq!(s.validate(), Ok(()));
}

#[test]
fn source_with_transform() {
    let t = transform();
    let s = Source::with_transform("ov", "Overlay", SourceKind::Overlay, t.clone())
        .expect("valid source");
    assert_eq!(s.transform(), &t);
    assert_eq!(s.validate(), Ok(()));
}

#[test]
fn source_rejects_empty_id_or_name() {
    assert!(matches!(
        Source::new("", "Name", SourceKind::Text),
        Err(DomainError::InvalidOperation(_))
    ));
    assert!(matches!(
        Source::new("id", "", SourceKind::Text),
        Err(DomainError::InvalidOperation(_))
    ));
}

#[test]
fn source_visibility_transform_and_name_mutation() {
    let mut s = source("txt", "Text", SourceKind::Text);
    assert!(!s.toggle_visible());
    assert!(!s.is_visible());
    s.set_visible(true);
    assert!(s.is_visible());

    s.transform_mut().set_opacity(0.3).expect("valid opacity");
    assert_eq!(s.transform().opacity(), 0.3);
    s.set_transform(transform());
    assert_eq!(s.transform(), &transform());

    assert_eq!(s.set_name("Renamed"), Ok(()));
    assert_eq!(s.name(), "Renamed");
    assert!(matches!(
        s.set_name(" "),
        Err(DomainError::InvalidOperation(_))
    ));
    assert_eq!(s.name(), "Renamed");
}

#[test]
fn source_all_kinds_serialize_to_snake_case() {
    let kinds = [
        SourceKind::Camera,
        SourceKind::Screen,
        SourceKind::Avatar,
        SourceKind::Media,
        SourceKind::Overlay,
        SourceKind::Text,
    ];
    let expected = ["camera", "screen", "avatar", "media", "overlay", "text"];
    for (kind, name) in kinds.iter().zip(expected.iter()) {
        let json = serde_json::to_string(kind).expect("serializes");
        assert_eq!(json, format!("\"{name}\""));
        let back: SourceKind = serde_json::from_str(&json).expect("deserializes");
        assert_eq!(&back, kind);
    }
}

#[test]
fn source_validate_detects_deserialized_invalid_transform() {
    let json = r#"{
        "id":"s","name":"S","kind":"camera","visible":true,
        "transform":{"x":0.0,"y":0.0,"width":0.0,"height":0.0,"rotation":0.0,"opacity":3.0},
        "audio_channel_id":null
    }"#;
    let s: Source = serde_json::from_str(json).expect("deserializes");
    assert_eq!(s.validate(), Err(DomainError::InvalidOpacity(3.0)));
}

// --- Scene ---------------------------------------------------------------

#[test]
fn scene_new_and_empty_restrictions() {
    let s = scene("s1", "Scene 1");
    assert_eq!(s.id(), "s1");
    assert_eq!(s.name(), "Scene 1");
    assert!(!s.is_active());
    assert!(s.sources().is_empty());
    assert_eq!(s.validate(), Ok(()));

    assert!(matches!(
        Scene::new("", "Name"),
        Err(DomainError::InvalidOperation(_))
    ));
    assert!(matches!(
        Scene::new("id", " "),
        Err(DomainError::InvalidOperation(_))
    ));
}

#[test]
fn project_add_source_rejects_duplicate_in_scene() {
    let mut p = Project::new();
    p.add_scene(scene("s1", "Scene 1")).expect("add scene");
    p.add_source("s1", source("cam", "Camera", SourceKind::Camera))
        .expect("add source");
    assert_eq!(
        p.add_source("s1", source("cam", "Camera 2", SourceKind::Camera)),
        Err(DomainError::DuplicateId("cam".into()))
    );
}

#[test]
fn scene_roundtrip_preserves_layer_order() {
    let mut s = scene("s1", "Scene 1");
    // Use Project to add sources (scene-level mutation is internal).
    let mut p = Project::new();
    p.add_scene(s).expect("add scene");
    p.add_source("s1", source("a", "A", SourceKind::Camera))
        .expect("add a");
    p.add_source("s1", source("b", "B", SourceKind::Overlay))
        .expect("add b");
    p.add_source("s1", source("c", "C", SourceKind::Text))
        .expect("add c");

    s = p.scene("s1").expect("scene").clone();
    let ids: Vec<&str> = s.sources().iter().map(|src| src.id()).collect();
    assert_eq!(ids, vec!["a", "b", "c"]);
    assert_eq!(s.source("b").map(|src| src.name()), Some("B"));

    let json = serde_json::to_string(&s).expect("serializes");
    let back: Scene = serde_json::from_str(&json).expect("deserializes");
    assert_eq!(back, s);
    assert_eq!(back.validate(), Ok(()));
}

// --- Project: scenes -------------------------------------------------------

#[test]
fn project_new_is_empty() {
    let p = Project::new();
    assert!(p.scenes().is_empty());
    assert!(p.audio_channels().is_empty());
    assert_eq!(p.active_scene(), None);
    assert_eq!(p.scene("missing"), None);
    assert_eq!(p.audio_channel("missing"), None);
    assert_eq!(p.validate(), Ok(()));

    let p2 = Project::default();
    assert_eq!(p2, p);

    let alias: SceneCollection = Project::new();
    assert!(alias.scenes().is_empty());
}

#[test]
fn project_add_scene_activates_first_only() {
    let mut p = Project::new();
    assert!(p.add_scene(scene("s1", "Scene 1")).is_ok());
    assert_eq!(p.active_scene().map(|s| s.id()), Some("s1"));

    assert!(p.add_scene(scene("s2", "Scene 2")).is_ok());
    assert_eq!(p.scenes().len(), 2);
    assert!(!p.scene("s2").unwrap().is_active());
    assert_eq!(p.validate(), Ok(()));
}

#[test]
fn project_rejects_duplicate_scene_id_and_name() {
    let mut p = Project::new();
    p.add_scene(scene("s1", "Scene 1")).expect("add scene");
    assert_eq!(
        p.add_scene(scene("s1", "Other")),
        Err(DomainError::DuplicateId("s1".into()))
    );
    assert_eq!(
        p.add_scene(scene("s2", "Scene 1")),
        Err(DomainError::DuplicateName("Scene 1".into()))
    );
    assert_eq!(p.scenes().len(), 1);
}

#[test]
fn project_rejects_duplicate_source_id_across_scenes() {
    let mut p = Project::new();
    p.add_scene(scene("s1", "Scene 1")).expect("add s1");
    p.add_scene(scene("s2", "Scene 2")).expect("add s2");
    p.add_source("s1", source("cam", "Camera", SourceKind::Camera))
        .expect("add cam");
    assert_eq!(
        p.add_source("s2", source("cam", "Camera 2", SourceKind::Camera)),
        Err(DomainError::DuplicateId("cam".into()))
    );
}

#[test]
fn project_load_scene_with_duplicate_source_is_rejected() {
    let mut p = Project::new();
    p.add_scene(scene("s1", "Scene 1")).expect("add s1");
    p.add_source("s1", source("cam", "Camera", SourceKind::Camera))
        .expect("add cam");

    // Scene-level add is crate-private, so build via JSON.
    let json = r#"{
        "id":"s2","name":"Scene 2","active":false,
        "sources":[{"id":"cam","name":"Dup","kind":"camera","visible":true,
        "transform":{"x":0.0,"y":0.0,"width":1.0,"height":1.0,"rotation":0.0,"opacity":1.0},
        "audio_channel_id":null}]
    }"#;
    let bad: Scene = serde_json::from_str(json).expect("deserialize scene");
    assert_eq!(
        p.add_scene(bad),
        Err(DomainError::DuplicateId("cam".into()))
    );
}

#[test]
fn project_select_scene_is_exclusive() {
    let mut p = Project::new();
    p.add_scene(scene("s1", "Scene 1")).expect("s1");
    p.add_scene(scene("s2", "Scene 2")).expect("s2");
    p.select_scene("s2").expect("select s2");
    assert!(!p.scene("s1").unwrap().is_active());
    assert!(p.scene("s2").unwrap().is_active());
    assert_eq!(p.active_scene().map(|s| s.id()), Some("s2"));
    assert_eq!(
        p.select_scene("missing"),
        Err(DomainError::NotFound("scene 'missing'".into()))
    );
}

#[test]
fn project_rename_scene_enforces_uniqueness() {
    let mut p = Project::new();
    p.add_scene(scene("s1", "Scene 1")).expect("s1");
    p.add_scene(scene("s2", "Scene 2")).expect("s2");

    assert_eq!(p.rename_scene("s1", "Renamed"), Ok(()));
    assert_eq!(p.scene("s1").unwrap().name(), "Renamed");
    assert_eq!(
        p.rename_scene("s1", "Scene 2"),
        Err(DomainError::DuplicateName("Scene 2".into()))
    );
    assert!(matches!(
        p.rename_scene("s1", " "),
        Err(DomainError::InvalidOperation(_))
    ));
    assert_eq!(
        p.rename_scene("missing", "X"),
        Err(DomainError::NotFound("scene 'missing'".into()))
    );
}

#[test]
fn project_remove_scene_promotes_first_and_unbinds_audio() {
    let mut p = Project::new();
    p.add_scene(scene("s1", "Scene 1")).expect("s1");
    p.add_scene(scene("s2", "Scene 2")).expect("s2");
    p.add_audio_channel(channel("mic", "Microphone", 1.0))
        .expect("mic");
    let mut cam = source("cam", "Camera", SourceKind::Camera);
    cam.set_audio_channel_id(Some("mic".into()));
    p.add_source("s1", cam).expect("add cam");

    let removed = p.remove_scene("s1").expect("remove s1");
    assert_eq!(removed.id(), "s1");
    assert_eq!(p.scenes().len(), 1);
    assert!(p.scene("s2").unwrap().is_active());
    assert_eq!(p.audio_channel("mic").unwrap().bound_source_id(), None);
    assert_eq!(p.validate(), Ok(()));
    assert_eq!(
        p.remove_scene("missing"),
        Err(DomainError::NotFound("scene 'missing'".into()))
    );
}

#[test]
fn project_remove_last_active_scene_leaves_no_active_scene() {
    let mut p = Project::new();
    p.add_scene(scene("s1", "Scene 1")).expect("s1");
    p.remove_scene("s1").expect("remove");
    assert_eq!(p.active_scene(), None);
}

// --- Project: audio channels ----------------------------------------------

#[test]
fn project_add_audio_channel_uniqueness() {
    let mut p = Project::new();
    p.add_audio_channel(channel("mic", "Microphone", 1.0))
        .expect("mic");
    assert_eq!(
        p.add_audio_channel(channel("mic", "Other", 1.0)),
        Err(DomainError::DuplicateId("mic".into()))
    );
    assert_eq!(
        p.add_audio_channel(channel("other", "Microphone", 1.0)),
        Err(DomainError::DuplicateName("Microphone".into()))
    );
    assert_eq!(p.audio_channels().len(), 1);
}

#[test]
fn project_audio_channel_settings_and_rename() {
    let mut p = Project::new();
    p.add_audio_channel(channel("mic", "Microphone", 0.7))
        .expect("mic");

    assert_eq!(p.set_audio_channel_muted("mic", true), Ok(()));
    assert!(p.audio_channel("mic").unwrap().is_muted());
    assert_eq!(p.toggle_audio_channel_muted("mic"), Ok(false));
    assert!(!p.audio_channel("mic").unwrap().is_muted());

    assert_eq!(p.set_audio_channel_volume("mic", 0.3), Ok(()));
    assert_eq!(p.audio_channel("mic").unwrap().volume(), 0.3);
    assert_eq!(
        p.set_audio_channel_volume("mic", 1.5),
        Err(DomainError::InvalidVolume(1.5))
    );
    assert_eq!(p.audio_channel("mic").unwrap().volume(), 0.3);

    assert_eq!(p.rename_audio_channel("mic", "Mic"), Ok(()));
    assert_eq!(p.audio_channel("mic").unwrap().name(), "Mic");
    assert!(matches!(
        p.rename_audio_channel("mic", ""),
        Err(DomainError::InvalidOperation(_))
    ));
    assert_eq!(
        p.rename_audio_channel("missing", "X"),
        Err(DomainError::NotFound("audio channel 'missing'".into()))
    );
    assert_eq!(
        p.set_audio_channel_muted("missing", true),
        Err(DomainError::NotFound("audio channel 'missing'".into()))
    );
    assert_eq!(
        p.toggle_audio_channel_muted("missing"),
        Err(DomainError::NotFound("audio channel 'missing'".into()))
    );
    assert_eq!(
        p.set_audio_channel_volume("missing", 1.0),
        Err(DomainError::NotFound("audio channel 'missing'".into()))
    );
}

#[test]
fn project_rename_audio_channel_enforces_uniqueness() {
    let mut p = Project::new();
    p.add_audio_channel(channel("a", "A", 1.0)).expect("a");
    p.add_audio_channel(channel("b", "B", 1.0)).expect("b");
    assert_eq!(
        p.rename_audio_channel("a", "B"),
        Err(DomainError::DuplicateName("B".into()))
    );
}

#[test]
fn project_remove_audio_channel_clears_source_references() {
    let mut p = Project::new();
    p.add_scene(scene("s1", "Scene 1")).expect("s1");
    p.add_audio_channel(channel("mic", "Mic", 1.0))
        .expect("mic");
    let mut cam = source("cam", "Camera", SourceKind::Camera);
    cam.set_audio_channel_id(Some("mic".into()));
    p.add_source("s1", cam).expect("add cam");
    assert_eq!(
        p.audio_channel("mic").unwrap().bound_source_id(),
        Some("cam")
    );

    let removed = p.remove_audio_channel("mic").expect("remove mic");
    assert_eq!(removed.id(), "mic");
    assert_eq!(p.audio_channel("mic"), None);
    assert_eq!(
        p.scene("s1")
            .unwrap()
            .source("cam")
            .unwrap()
            .audio_channel_id(),
        None
    );
    assert_eq!(p.validate(), Ok(()));
    assert_eq!(
        p.remove_audio_channel("missing"),
        Err(DomainError::NotFound("audio channel 'missing'".into()))
    );
}

// --- Project: sources -----------------------------------------------------

#[test]
fn project_add_source_binds_channel_and_rejects_unknown_channel() {
    let mut p = Project::new();
    p.add_scene(scene("s1", "Scene 1")).expect("s1");
    p.add_audio_channel(channel("mic", "Mic", 1.0))
        .expect("mic");

    let mut cam = source("cam", "Camera", SourceKind::Camera);
    cam.set_audio_channel_id(Some("mic".into()));
    p.add_source("s1", cam).expect("add cam");
    assert_eq!(
        p.audio_channel("mic").unwrap().bound_source_id(),
        Some("cam")
    );
    assert_eq!(
        p.scene("s1")
            .unwrap()
            .source("cam")
            .unwrap()
            .audio_channel_id(),
        Some("mic")
    );
    assert_eq!(p.validate(), Ok(()));

    let mut bad = source("bad", "Bad", SourceKind::Camera);
    bad.set_audio_channel_id(Some("missing".into()));
    assert_eq!(
        p.add_source("s1", bad),
        Err(DomainError::NotFound("audio channel 'missing'".into()))
    );
    assert_eq!(
        p.add_source("missing", source("x", "X", SourceKind::Text)),
        Err(DomainError::NotFound("scene 'missing'".into()))
    );
}

#[test]
fn project_remove_source_unbinds_channel() {
    let mut p = Project::new();
    p.add_scene(scene("s1", "Scene 1")).expect("s1");
    p.add_audio_channel(channel("mic", "Mic", 1.0))
        .expect("mic");
    let mut cam = source("cam", "Camera", SourceKind::Camera);
    cam.set_audio_channel_id(Some("mic".into()));
    p.add_source("s1", cam).expect("add cam");

    let removed = p.remove_source("s1", "cam").expect("remove cam");
    assert_eq!(removed.id(), "cam");
    assert!(p.scene("s1").unwrap().sources().is_empty());
    assert_eq!(p.audio_channel("mic").unwrap().bound_source_id(), None);
    assert_eq!(p.validate(), Ok(()));
    assert_eq!(
        p.remove_source("s1", "missing"),
        Err(DomainError::NotFound("source 'missing'".into()))
    );
    assert_eq!(
        p.remove_source("missing", "cam"),
        Err(DomainError::NotFound("scene 'missing'".into()))
    );
}

#[test]
fn project_reorder_source_preserves_layer_order() {
    let mut p = Project::new();
    p.add_scene(scene("s1", "Scene 1")).expect("s1");
    p.add_source("s1", source("a", "A", SourceKind::Camera))
        .expect("a");
    p.add_source("s1", source("b", "B", SourceKind::Overlay))
        .expect("b");
    p.add_source("s1", source("c", "C", SourceKind::Text))
        .expect("c");

    assert_eq!(source_ids(&p, "s1"), strings(&["a", "b", "c"]));
    p.reorder_source("s1", "c", 0).expect("move c to bottom");
    assert_eq!(source_ids(&p, "s1"), strings(&["c", "a", "b"]));
    p.reorder_source("s1", "c", 2).expect("move c to top");
    assert_eq!(source_ids(&p, "s1"), strings(&["a", "b", "c"]));

    assert_eq!(
        p.reorder_source("s1", "missing", 0),
        Err(DomainError::NotFound("source 'missing'".into()))
    );
    assert!(matches!(
        p.reorder_source("s1", "a", 99),
        Err(DomainError::InvalidOperation(_))
    ));
    assert_eq!(source_ids(&p, "s1"), strings(&["a", "b", "c"]));
    assert_eq!(
        p.reorder_source("missing", "a", 0),
        Err(DomainError::NotFound("scene 'missing'".into()))
    );
}

#[test]
fn project_visibility_and_transform_operations() {
    let mut p = Project::new();
    p.add_scene(scene("s1", "Scene 1")).expect("s1");
    p.add_source("s1", source("cam", "Camera", SourceKind::Camera))
        .expect("cam");

    assert_eq!(p.toggle_source_visibility("s1", "cam"), Ok(false));
    assert!(!p.scene("s1").unwrap().source("cam").unwrap().is_visible());
    p.set_source_visibility("s1", "cam", true)
        .expect("make visible");
    assert!(p.scene("s1").unwrap().source("cam").unwrap().is_visible());

    p.update_source_transform("s1", "cam", transform())
        .expect("update transform");
    assert_eq!(
        p.scene("s1").unwrap().source("cam").unwrap().transform(),
        &transform()
    );

    assert_eq!(
        p.toggle_source_visibility("missing", "cam"),
        Err(DomainError::NotFound("scene 'missing'".into()))
    );
    assert_eq!(
        p.toggle_source_visibility("s1", "missing"),
        Err(DomainError::NotFound("source 'missing'".into()))
    );
    assert_eq!(
        p.set_source_visibility("missing", "cam", false),
        Err(DomainError::NotFound("scene 'missing'".into()))
    );
    assert_eq!(
        p.update_source_transform("s1", "missing", transform()),
        Err(DomainError::NotFound("source 'missing'".into()))
    );
}

#[test]
fn project_move_source_between_scenes() {
    let mut p = Project::new();
    p.add_scene(scene("s1", "Scene 1")).expect("s1");
    p.add_scene(scene("s2", "Scene 2")).expect("s2");
    p.add_source("s1", source("a", "A", SourceKind::Camera))
        .expect("a");
    p.add_source("s1", source("b", "B", SourceKind::Text))
        .expect("b");

    p.move_source_between_scenes("s1", "s2", "a", 0)
        .expect("move a");
    let ids_s1: Vec<&str> = p
        .scene("s1")
        .unwrap()
        .sources()
        .iter()
        .map(|s| s.id())
        .collect();
    let ids_s2: Vec<&str> = p
        .scene("s2")
        .unwrap()
        .sources()
        .iter()
        .map(|s| s.id())
        .collect();
    assert_eq!(ids_s1, vec!["b"]);
    assert_eq!(ids_s2, vec!["a"]);
    assert_eq!(p.validate(), Ok(()));

    assert_eq!(
        p.move_source_between_scenes("s1", "s1", "b", 0),
        Err(DomainError::InvalidOperation(
            "source move target scene must differ from source scene".into()
        ))
    );
    assert_eq!(
        p.move_source_between_scenes("s1", "missing", "b", 0),
        Err(DomainError::NotFound("scene 'missing'".into()))
    );
    assert_eq!(
        p.move_source_between_scenes("missing", "s2", "b", 0),
        Err(DomainError::NotFound("scene 'missing'".into()))
    );
    assert_eq!(
        p.move_source_between_scenes("s1", "s2", "missing", 0),
        Err(DomainError::NotFound("source 'missing'".into()))
    );
}

#[test]
fn project_move_source_between_scenes_rolls_back_on_bad_index() {
    let mut p = Project::new();
    p.add_scene(scene("s1", "Scene 1")).expect("s1");
    p.add_scene(scene("s2", "Scene 2")).expect("s2");
    p.add_source("s1", source("a", "A", SourceKind::Camera))
        .expect("a");

    assert!(matches!(
        p.move_source_between_scenes("s1", "s2", "a", 5),
        Err(DomainError::InvalidOperation(_))
    ));
    assert!(p.scene("s1").unwrap().source("a").is_some());
    assert!(p.scene("s2").unwrap().sources().is_empty());
    assert_eq!(p.validate(), Ok(()));
}

#[test]
fn project_set_source_audio_channel_keeps_bindings_coherent() {
    let mut p = Project::new();
    p.add_scene(scene("s1", "Scene 1")).expect("s1");
    p.add_scene(scene("s2", "Scene 2")).expect("s2");
    p.add_audio_channel(channel("a", "A", 1.0)).expect("a");
    p.add_audio_channel(channel("b", "B", 1.0)).expect("b");
    p.add_source("s1", source("cam", "Camera", SourceKind::Camera))
        .expect("cam");
    p.add_source("s2", source("mic", "Mic", SourceKind::Camera))
        .expect("mic");

    p.set_source_audio_channel("s1", "cam", Some("a".into()))
        .expect("assign a");
    assert_eq!(p.audio_channel("a").unwrap().bound_source_id(), Some("cam"));
    assert_eq!(
        p.scene("s1")
            .unwrap()
            .source("cam")
            .unwrap()
            .audio_channel_id(),
        Some("a")
    );

    // Reassign channel "a" to another source; previous source must be unbound.
    p.set_source_audio_channel("s2", "mic", Some("a".into()))
        .expect("reassign a");
    assert_eq!(p.audio_channel("a").unwrap().bound_source_id(), Some("mic"));
    assert_eq!(
        p.scene("s1")
            .unwrap()
            .source("cam")
            .unwrap()
            .audio_channel_id(),
        None
    );
    assert_eq!(p.validate(), Ok(()));

    // Unbind.
    p.set_source_audio_channel("s2", "mic", None)
        .expect("unbind");
    assert_eq!(p.audio_channel("a").unwrap().bound_source_id(), None);
    assert_eq!(
        p.scene("s2")
            .unwrap()
            .source("mic")
            .unwrap()
            .audio_channel_id(),
        None
    );
    assert_eq!(p.validate(), Ok(()));

    assert_eq!(
        p.set_source_audio_channel("s1", "cam", Some("missing".into())),
        Err(DomainError::NotFound("audio channel 'missing'".into()))
    );
    assert_eq!(
        p.set_source_audio_channel("s1", "missing", None),
        Err(DomainError::NotFound("source 'missing'".into()))
    );
    assert_eq!(
        p.set_source_audio_channel("missing", "cam", None),
        Err(DomainError::NotFound("scene 'missing'".into()))
    );
}

// --- Validation and serialization ---------------------------------------

#[test]
fn project_validate_detects_duplicate_scene_id_from_deserialization() {
    let json = r#"{
        "scenes":[
            {"id":"s1","name":"One","sources":[],"active":true},
            {"id":"s1","name":"Two","sources":[],"active":false}
        ],
        "audio_channels":[]
    }"#;
    let p: Project = serde_json::from_str(json).expect("deserializes");
    assert_eq!(p.validate(), Err(DomainError::DuplicateId("s1".into())));
}

#[test]
fn project_validate_detects_multiple_active_scenes() {
    let json = r#"{
        "scenes":[
            {"id":"s1","name":"One","sources":[],"active":true},
            {"id":"s2","name":"Two","sources":[],"active":true}
        ],
        "audio_channels":[]
    }"#;
    let p: Project = serde_json::from_str(json).expect("deserializes");
    assert!(matches!(
        p.validate(),
        Err(DomainError::InvalidOperation(_))
    ));
}

#[test]
fn project_validate_detects_dangling_audio_reference() {
    let json = r#"{
        "scenes":[
            {"id":"s1","name":"One","sources":[{
                "id":"cam","name":"Cam","kind":"camera","visible":true,
                "transform":{"x":0.0,"y":0.0,"width":1.0,"height":1.0,"rotation":0.0,"opacity":1.0},
                "audio_channel_id":"missing"
            }],"active":true}
        ],
        "audio_channels":[]
    }"#;
    let p: Project = serde_json::from_str(json).expect("deserializes");
    assert_eq!(
        p.validate(),
        Err(DomainError::NotFound("audio channel 'missing'".into()))
    );
}

#[test]
fn project_serialization_roundtrip_preserves_full_state() {
    let mut p = Project::new();
    p.add_scene(scene("s1", "Main")).expect("s1");
    p.add_scene(scene("s2", "Backup")).expect("s2");
    p.add_audio_channel(channel("mic", "Microphone", 0.75))
        .expect("mic");
    p.set_audio_channel_muted("mic", true).expect("mute");

    let mut cam =
        Source::with_transform("cam", "Camera", SourceKind::Camera, transform()).expect("cam");
    cam.set_audio_channel_id(Some("mic".into()));
    p.add_source("s1", cam).expect("cam");
    p.add_source("s1", source("txt", "Title", SourceKind::Text))
        .expect("txt");
    p.set_source_visibility("s1", "txt", false)
        .expect("hide txt");
    p.select_scene("s2").expect("select s2");

    assert_eq!(p.validate(), Ok(()));
    let json = serde_json::to_string(&p).expect("serialize");
    let back: Project = serde_json::from_str(&json).expect("deserialize");
    assert_eq!(back, p);
    assert_eq!(back.validate(), Ok(()));
    assert_eq!(back.active_scene().map(|s| s.id()), Some("s2"));
    assert_eq!(
        back.audio_channel("mic").unwrap().bound_source_id(),
        Some("cam")
    );
    assert!(!back
        .scene("s1")
        .unwrap()
        .source("txt")
        .unwrap()
        .is_visible());
}
