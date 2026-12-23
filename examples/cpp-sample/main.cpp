#include "updora.h"
#include "updora.hpp"
#include <iostream>

int main() {
    bool has_update = updora::SemVer::is_newer("v1.2.0", "1.0.0");
    auto tokens = updora::DesktopTokens::dark();
    std::cout << "Updora C++ Example | Update: " << (has_update ? "true" : "false")
              << " | C ABI: " << updora_is_newer("1.2.0", "1.0.0")
              << " | Theme bg: " << tokens.background << "\n";
    return 0;
}
