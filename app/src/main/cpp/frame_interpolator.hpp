#pragma once
#include <cstdint>
#include <vector>

namespace mexxz {

std::vector<float> interpolation_alphas(int factor);

void interpolate_frame_rgba(
    const uint8_t* frame_a,
    const uint8_t* frame_b,
    int width,
    int height,
    float alpha,
    bool is_scene_cut,
    uint8_t* out_rgba
);

} // namespace mexxz
