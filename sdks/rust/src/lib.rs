use std::cmp::Ordering;
use std::collections::HashMap;
use std::fs;
use std::path::{Path, PathBuf};

/// Semantic Version 2.0.0 representation.
#[derive(Debug, Clone, Eq, PartialEq)]
pub struct SemVer {
    pub major: u64,
    pub minor: u64,
    pub patch: u64,
    pub prerelease: Option<String>,
    pub build_metadata: Option<String>,
}

impl SemVer {
    pub fn parse(raw: &str) -> Result<Self, String> {
        let trimmed = raw.trim().trim_start_matches(['v', 'V']);
        if trimmed.is_empty() {
            return Err("Version string is empty".to_string());
        }
        let (core_and_pre, build_metadata) = match trimmed.split_once('+') {
            Some((left, meta)) => (left, Some(meta.to_string())),
            None => (trimmed, None),
        };
        let (core, prerelease) = match core_and_pre.split_once('-') {
            Some((left, pre)) => (left, Some(pre.to_string())),
            None => (core_and_pre, None),
        };
        let parts: Vec<&str> = core.split('.').collect();
        if parts.is_empty() || parts.len() > 3 {
            return Err(format!("Invalid version format: {raw}"));
        }
        let parse_num = |idx: usize| -> Result<u64, String> {
            parts
                .get(idx)
                .map(|s| s.parse::<u64>().map_err(|e| e.to_string()))
                .unwrap_or(Ok(0))
        };
        Ok(Self {
            major: parse_num(0)?,
            minor: parse_num(1)?,
            patch: parse_num(2)?,
            prerelease,
            build_metadata,
        })
    }
}

impl Ord for SemVer {
    fn cmp(&self, other: &Self) -> Ordering {
        self.major
            .cmp(&other.major)
            .then_with(|| self.minor.cmp(&other.minor))
            .then_with(|| self.patch.cmp(&other.patch))
            .then_with(|| match (&self.prerelease, &other.prerelease) {
                (None, None) => Ordering::Equal,
                (None, Some(_)) => Ordering::Greater,
                (Some(_), None) => Ordering::Less,
                (Some(a), Some(b)) => a.cmp(b),
            })
    }
}

impl PartialOrd for SemVer {
    fn partial_cmp(&self, other: &Self) -> Option<Ordering> {
        Some(self.cmp(other))
    }
}

#[derive(Debug, Clone, Copy, Eq, PartialEq)]
pub enum ChangelogMode {
    Auto,
    MarkdownOnly,
    ReleaseNotesOnly,
}

#[derive(Debug, Clone)]
pub struct ReleaseAsset {
    pub version: String,
    pub tag: String,
    pub download_url: String,
    pub page_url: String,
    pub size_bytes: u64,
    pub sha256: Option<String>,
    pub notes: String,
    pub prerelease: bool,
    pub published_at: String,
}

#[derive(Debug, Clone)]
pub enum UpdateCheckResult {
    Available(ReleaseAsset),
    UpToDate,
}

/// Unrestricted extension trait: implement any hooks, sources, or custom logic.
pub trait UpdoraExtension: Send + Sync {
    fn id(&self) -> &str;
    fn name(&self) -> &str;
    fn on_load(&self, _extensions_dir: Option<&Path>) {}
    fn on_update_found(&self, release: ReleaseAsset) -> Option<ReleaseAsset> {
        Some(release)
    }
    fn on_install_completed(&self, _version: &str) {}
}

/// Discovers file-based extensions in a user-selected directory and manages runtime extensions.
pub struct ExtensionHost {
    directory: Option<PathBuf>,
    runtime: Vec<Box<dyn UpdoraExtension>>,
    discovered_files: Vec<PathBuf>,
    metadata: HashMap<String, String>,
}

impl ExtensionHost {
    pub fn new(directory: Option<PathBuf>) -> Self {
        let mut host = Self {
            directory,
            runtime: Vec::new(),
            discovered_files: Vec::new(),
            metadata: HashMap::new(),
        };
        host.reload();
        host
    }

    pub fn register(&mut self, ext: Box<dyn UpdoraExtension>) {
        ext.on_load(self.directory.as_deref());
        self.runtime.push(ext);
    }

    pub fn reload(&mut self) {
        self.discovered_files.clear();
        if let Some(dir) = &self.directory {
            if let Ok(entries) = fs::read_dir(dir) {
                for entry in entries.flatten() {
                    let path = entry.path();
                    if path.is_file() {
                        self.discovered_files.push(path);
                    }
                }
            }
        }
        for ext in &self.runtime {
            ext.on_load(self.directory.as_deref());
        }
    }

    pub fn discovered_files(&self) -> &[PathBuf] {
        &self.discovered_files
    }

    pub fn set_metadata(&mut self, key: impl Into<String>, value: impl Into<String>) {
        self.metadata.insert(key.into(), value.into());
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn semver_ordering_works() {
        let v1 = SemVer::parse("1.0.0-alpha.1").unwrap();
        let v2 = SemVer::parse("v1.0.0").unwrap();
        let v3 = SemVer::parse("1.2.0").unwrap();
        assert!(v1 < v2);
        assert!(v2 < v3);
    }
}
