#include "scene_cut.hpp"
#include <algorithm>
#include <cmath>

namespace mexxz {

bool is_scene_cut_rgba(
    const uint8_t* prev_rgba,
    const uint8_t* curr_rgba,
    int width,
    int height,
    float threshold
) {
    if (!prev_rgba || !curr_rgba || width <= 0 || height <= 0) {
        return false;
    }

    const int step = std::max(1, 8);
    double sum_diff = 0.0;
    long count = 0;

    for (int y = 0; y < height; y += step) {
        const size_t row_off = static_cast<size_t>(y) * static_cast<size_t>(width) * 4u;
        for (int x = 0; x < width; x += step) {
            const size_t i = row_off + static_cast<size_t>(x) * 4u;
            const float l1 = (0.299f * prev_rgba[i] + 0.587f * prev_rgba[i + 1] + 0.114f * prev_rgba[i + 2]) * (1.0f / 255.0f);
            const float l2 = (0.299f * curr_rgba[i] + 0.587f * curr_rgba[i + 1] + 0.114f * curr_rgba[i + 2]) * (1.0f / 255.0f);
            sum_diff += std::abs(l2 - l1);
            ++count;
        }
    }

    if (count == 0) return false;
    const float mad = static_cast<float>(sum_diff / static_cast<double>(count));
    return mad >= threshold;
}

} // namespace mexxz
