#include "nomiturbo_index.hpp"

#include <cassert>
#include <cstdio>
#include <iostream>
#include <string>
#include <vector>

int main() {
    const std::string path = "test_nomiturbo_index.nmti";
    std::vector<std::string> corpus = {
        "GregTech Electric Blast Furnace Tier MV 120 EU/t",
        "GregTech Chemical Reactor Polytetrafluoroethylene PTFE",
        "EnderIO Vibrant Capacitor Bank 25000000 RF",
        "Applied Energistics 2 ME Interface Terminal",
        "Thermal Expansion Resonant Pulverizer",
        "Deep Mob Learning Glitch Infused Ingot"
    };

    assert(nomiturbo::build_index_file(path, corpus));

    nomiturbo::MappedIndex idx;
    assert(idx.open(path));
    assert(idx.entry_count() == corpus.size());

    auto r1 = idx.query("blast furnace");
    assert(r1.size() == 1 && r1[0] == 0);

    auto r2 = idx.query("gregtech ptfe");
    assert(r2.size() == 1 && r2[0] == 1);

    auto r3 = idx.query("me");
    assert(r3.size() == 1 && r3[0] == 3);

    auto r4 = idx.query("draconic_nonexistent_xyz");
    assert(r4.empty());

    assert(nomiturbo::hash_file_fnv1a(path) != 0);

    idx.close();
    std::remove(path.c_str());

    std::cout << "[PASS] NomiTurbo C++17 NMTI index tests passed!\n";
    return 0;
}
