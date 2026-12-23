#pragma once

#include <algorithm>
#include <cctype>
#include <filesystem>
#include <fstream>
#include <regex>
#include <sstream>
#include <string>
#include <vector>

namespace updora {

enum class ChangelogMode { Auto, MarkdownOnly, ReleaseNotesOnly };

enum class SectionKind {
    Features = 0,
    Fixes = 1,
    Security = 2,
    Breaking = 3,
    Performance = 4,
    Improvements = 5,
    Other = 6
};

struct DesktopTokens {
    const char* background;
    const char* surface;
    const char* surface_elevated;
    const char* outline;
    const char* on_background;
    const char* on_surface_variant;
    const char* accent;
    const char* on_accent;

    static constexpr DesktopTokens dark() {
        return {"#080808", "#111113", "#18181B", "#27272A", "#FAFAFA", "#A1A1AA", "#FFFFFF", "#080808"};
    }
    static constexpr DesktopTokens light() {
        return {"#F8F9FA", "#FFFFFF", "#F1F3F5", "#E2E8F0", "#0A0A0B", "#64748B", "#0A0A0B", "#FFFFFF"};
    }
};

struct SemVer {
    int major = 0;
    int minor = 0;
    int patch = 0;
    std::vector<std::string> prerelease;

    bool is_prerelease() const { return !prerelease.empty(); }

    std::string normalized() const {
        std::string s = std::to_string(major) + "." + std::to_string(minor) + "." + std::to_string(patch);
        if (!prerelease.empty()) {
            s += "-";
            for (size_t i = 0; i < prerelease.size(); ++i) {
                if (i > 0) s += ".";
                s += prerelease[i];
            }
        }
        return s;
    }

    static SemVer parse(std::string raw) {
        while (!raw.empty() && std::isspace(static_cast<unsigned char>(raw.front()))) raw.erase(raw.begin());
        while (!raw.empty() && std::isspace(static_cast<unsigned char>(raw.back()))) raw.pop_back();
        if (!raw.empty() && (raw.front() == 'v' || raw.front() == 'V')) raw.erase(raw.begin());
        if (auto plus = raw.find('+'); plus != std::string::npos) raw.resize(plus);
        std::string core = raw;
        std::string pre_str;
        if (auto dash = raw.find('-'); dash != std::string::npos) {
            core = raw.substr(0, dash);
            pre_str = raw.substr(dash + 1);
        }
        SemVer out;
        std::stringstream ss(core);
        std::string seg;
        int idx = 0;
        while (std::getline(ss, seg, '.')) {
            int val = 0;
            try { val = std::stoi(seg); } catch (...) { val = 0; }
            if (idx == 0) out.major = val;
            else if (idx == 1) out.minor = val;
            else if (idx == 2) out.patch = val;
            ++idx;
        }
        if (!pre_str.empty()) {
            std::stringstream pss(pre_str);
            while (std::getline(pss, seg, '.')) {
                if (!seg.empty()) out.prerelease.push_back(seg);
            }
        }
        return out;
    }

    static int compare(const SemVer& a, const SemVer& b) {
        if (a.major != b.major) return a.major < b.major ? -1 : 1;
        if (a.minor != b.minor) return a.minor < b.minor ? -1 : 1;
        if (a.patch != b.patch) return a.patch < b.patch ? -1 : 1;
        if (a.is_prerelease() != b.is_prerelease()) return a.is_prerelease() ? -1 : 1;
        const size_t n = std::max(a.prerelease.size(), b.prerelease.size());
        for (size_t i = 0; i < n; ++i) {
            if (i >= a.prerelease.size()) return -1;
            if (i >= b.prerelease.size()) return 1;
            const auto& sa = a.prerelease[i];
            const auto& sb = b.prerelease[i];
            if (sa == sb) continue;
            auto is_num = [](const std::string& x) {
                return !x.empty() && std::all_of(x.begin(), x.end(), [](unsigned char c) { return std::isdigit(c); });
            };
            bool na = is_num(sa), nb = is_num(sb);
            if (na && nb) {
                long long ia = std::stoll(sa), ib = std::stoll(sb);
                return ia < ib ? -1 : 1;
            }
            if (na != nb) return na ? -1 : 1;
            return sa < sb ? -1 : 1;
        }
        return 0;
    }

    static bool is_newer(const std::string& candidate, const std::string& current) {
        return compare(parse(candidate), parse(current)) > 0;
    }
};

inline SectionKind classify_section(std::string category) {
    std::transform(category.begin(), category.end(), category.begin(),
                   [](unsigned char c) { return static_cast<char>(std::tolower(c)); });
    if (category.find("break") != std::string::npos || category.find("remov") != std::string::npos ||
        category.find("deprecat") != std::string::npos) return SectionKind::Breaking;
    if (category.find("secur") != std::string::npos || category.find("cve") != std::string::npos ||
        category.find("vuln") != std::string::npos || category.find("privac") != std::string::npos) return SectionKind::Security;
    if (category.find("feat") != std::string::npos || category.find("new") != std::string::npos ||
        category.find("added") != std::string::npos) return SectionKind::Features;
    if (category.find("fix") != std::string::npos || category.find("bug") != std::string::npos) return SectionKind::Fixes;
    if (category.find("perf") != std::string::npos || category.find("speed") != std::string::npos) return SectionKind::Performance;
    if (category.find("improv") != std::string::npos || category.find("change") != std::string::npos ||
        category.find("refactor") != std::string::npos || category.find("ui") != std::string::npos) return SectionKind::Improvements;
    return SectionKind::Other;
}

class ExtensionHost {
public:
    explicit ExtensionHost(std::filesystem::path dir) : dir_(std::move(dir)) {}

    void reload() {
        discovered_.clear();
        if (dir_.empty()) return;
        std::filesystem::create_directories(dir_);
        for (const auto& entry : std::filesystem::directory_iterator(dir_)) {
            if (!entry.is_regular_file()) continue;
            auto name = entry.path().filename().string();
            if (name.ends_with(".updora.json") || name.ends_with(".json") ||
                name.ends_with(".so") || name.ends_with(".dll") || name.ends_with(".dylib")) {
                discovered_.push_back(entry.path());
            }
        }
        std::sort(discovered_.begin(), discovered_.end());
    }

    const std::vector<std::filesystem::path>& discovered_files() const { return discovered_; }

private:
    std::filesystem::path dir_;
    std::vector<std::filesystem::path> discovered_;
};

} // namespace updora
