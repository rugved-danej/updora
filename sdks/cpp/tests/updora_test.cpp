#include "updora.h"
#include "updora.hpp"
#include <cassert>
#include <filesystem>
#include <fstream>
#include <iostream>

int main() {
    using namespace updora;

    assert(SemVer::is_newer("v1.2.0", "1.0.0"));
    assert(SemVer::is_newer("1.0.0", "1.0.0-alpha.1"));
    assert(SemVer::parse("v2.3.4+meta").normalized() == "2.3.4");
    assert(updora_is_newer("1.2.0", "1.0.0") == 1);
    assert(updora_compare_semver("1.0.0-beta.1", "1.0.0") < 0);

    assert(classify_section("Security") == SectionKind::Security);
    assert(classify_section("Breaking Changes") == SectionKind::Breaking);
    assert(updora_classify_section("Security") == static_cast<int>(SectionKind::Security));

    assert(std::string(DesktopTokens::dark().background) == "#080808");
    assert(std::string(DesktopTokens::light().background) == "#F8F9FA");

    auto tmp = std::filesystem::temp_directory_path() / "updora_cpp_ext_test";
    std::filesystem::remove_all(tmp);
    std::filesystem::create_directories(tmp);
    {
        std::ofstream f(tmp / "plugin.updora.json");
        f << R"({"id":"cpp-ext"})";
    }
    ExtensionHost host(tmp);
    host.reload();
    assert(host.discovered_files().size() == 1);
    std::filesystem::remove_all(tmp);

    std::cout << "All C++20 & C ABI tests passed.\n";
    return 0;
}
