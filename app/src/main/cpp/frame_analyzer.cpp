#include "frame_analyzer.hpp"
#include <algorithm>
#include <cmath>
#include <vector>

namespace mexxz {

namespace {

int clamp_slider(float v, int dead_zone = 4) {
    int iv = static_cast<int>(std::lround(std::clamp(v, 0.0f, 100.0f)));
    return (iv <= dead_zone) ? 0 : iv;
}

} // namespace

AnalyzedSliders analyze_frame_quality_rgba(const uint8_t* rgba, int width, int height) {
    AnalyzedSliders out{50, 50, 50, 30, 20, 5, 0};
    if (!rgba || width < 16 || height < 16) return out;

    const int stride_px = std::max(1, width / 640);
    const int sw = width / stride_px;
    const int sh = height / stride_px;
    if (sw < 16 || sh < 16) return out;

    std::vector<float> luma(static_cast<size_t>(sw) * static_cast<size_t>(sh));
    for (int y = 0; y < sh; ++y) {
        const int sy = y * stride_px;
        for (int x = 0; x < sw; ++x) {
            const int sx = x * stride_px;
            const size_t i = (static_cast<size_t>(sy) * width + sx) * 4u;
            luma[static_cast<size_t>(y) * sw + x] =
                (0.2126f * rgba[i] + 0.7152f * rgba[i + 1] + 0.0722f * rgba[i + 2]) * (1.0f / 255.0f);
        }
    }

    double lap_abs_sum = 0.0;
    double high_freq_sum = 0.0;
    double block_diff_sum = 0.0;
    double non_block_diff_sum = 0.0;
    long lap_count = 0;
    long block_count = 0;
    long non_block_count = 0;
    long halo_hits = 0;

    for (int y = 1; y < sh - 1; ++y) {
        const int row = y * sw;
        for (int x = 1; x < sw - 1; ++x) {
            const float c = luma[row + x];
            const float l = luma[row + x - 1];
            const float r = luma[row + x + 1];
            const float u = luma[(y - 1) * sw + x];
            const float d = luma[(y + 1) * sw + x];

            const float lap = std::abs(4.0f * c - l - r - u - d);
            lap_abs_sum += lap;
            ++lap_count;

            const float local_avg = 0.25f * (l + r + u + d);
            const float res = std::abs(c - local_avg);
            high_freq_sum += res;

            const float min_nb = std::min({l, r, u, d});
            const float max_nb = std::max({l, r, u, d});
            if (c > max_nb + 0.08f || c < min_nb - 0.08f) {
                ++halo_hits;
            }

            const float dx = std::abs(r - c);
            if (((x * stride_px) % 8) == 0) {
                block_diff_sum += dx;
                ++block_count;
            } else {
                non_block_diff_sum += dx;
                ++non_block_count;
            }
        }
    }

    if (lap_count == 0) return out;

    const float mean_lap = static_cast<float>(lap_abs_sum / lap_count);
    const float mean_hf = static_cast<float>(high_freq_sum / lap_count);
    const float block_ratio = (block_count > 0 && non_block_count > 0)
        ? static_cast<float>((block_diff_sum / block_count) / std::max(1e-5, non_block_diff_sum / non_block_count))
        : 1.0f;
    const float halo_frac = static_cast<float>(halo_hits) / static_cast<float>(lap_count);

    const float noise_score = std::clamp((mean_hf - 0.004f) / 0.055f, 0.0f, 1.0f) * 100.0f;
    const float blur_score = std::clamp(1.0f - (mean_lap / 0.09f), 0.0f, 1.0f) * 100.0f;
    const float block_score = std::clamp((block_ratio - 1.02f) / 0.43f, 0.0f, 1.0f) * 100.0f;
    const float halo_score = std::clamp(halo_frac / 0.06f, 0.0f, 1.0f) * 100.0f;

    out.reduce_noise = clamp_slider(noise_score * 0.85f);
    out.revert_compression = clamp_slider(block_score * 0.90f + 12.0f);
    out.deblur = clamp_slider(blur_score * 0.65f);
    out.sharpen = clamp_slider(25.0f + blur_score * 0.45f - halo_score * 0.25f);
    out.recover_details = clamp_slider(35.0f + blur_score * 0.35f + block_score * 0.20f);
    out.dehalo = clamp_slider(halo_score * 0.80f);
    out.recover_original = clamp_slider(noise_score * 0.15f);

    return out;
}

} // namespace mexxz
