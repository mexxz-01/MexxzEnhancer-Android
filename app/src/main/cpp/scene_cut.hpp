#pragma once
#include <cstdint>

namespace mexxz {

constexpr float kSceneCutThreshold = 0.12f;

bool is_scene_cut_rgba(
    const uint8_t* prev_rgba,
    const uint8_t* curr_rgba,
    int width,
    int height,
    float threshold = kSceneCutThreshold
);

} // namespace mexxz
