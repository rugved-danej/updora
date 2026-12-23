#include "updora.h"
#include "updora.hpp"

extern "C" {

int updora_compare_semver(const char* a, const char* b) {
    if (!a || !b) return 0;
    return updora::SemVer::compare(updora::SemVer::parse(a), updora::SemVer::parse(b));
}

int updora_is_newer(const char* candidate, const char* current) {
    if (!candidate || !current) return 0;
    return updora::SemVer::is_newer(candidate, current) ? 1 : 0;
}

int updora_classify_section(const char* category) {
    if (!category) return static_cast<int>(updora::SectionKind::Other);
    return static_cast<int>(updora::classify_section(category));
}

}
