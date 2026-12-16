#include "frame_interpolator.hpp"
#include <algorithm>
#include <cmath>
#include <cstring>

namespace mexxz {

namespace {

inline uint8_t sample_bilinear(const uint8_t* img, int w, int h, float fx, float fy, int c) {
    fx = std::clamp(fx, 0.0f, static_cast<float>(w - 1));
    fy = std::clamp(fy, 0.0f, static_cast<float>(h - 1));
    const int x0 = static_cast<int>(std::floor(fx));
    const int y0 = static_cast<int>(std::floor(fy));
    const int x1 = std::min(x0 + 1, w - 1);
    const int y1 = std::min(y0 + 1, h - 1);
    const float tx = fx - x0;
    const float ty = fy - y0;

    const float p00 = img[(static_cast<size_t>(y0) * w + x0) * 4u + c];
    const float p10 = img[(static_cast<size_t>(y0) * w + x1) * 4u + c];
    const float p01 = img[(static_cast<size_t>(y1) * w + x0) * 4u + c];
    const float p11 = img[(static_cast<size_t>(y1) * w + x1) * 4u + c];

    const float top = p00 + (p10 - p00) * tx;
    const float bot = p01 + (p11 - p01) * tx;
    return static_cast<uint8_t>(std::clamp(std::lround(top + (bot - top) * ty), 0L, 255L));
}

} // namespace

std::vector<float> interpolation_alphas(int factor) {
    const int f = std::clamp(factor, 2, 8);
    std::vector<float> out;
    out.reserve(static_cast<size_t>(f - 1));
    for (int i = 1; i < f; ++i) {
        out.push_back(static_cast<float>(i) / static_cast<float>(f));
    }
    return out;
}

void interpolate_frame_rgba(
    const uint8_t* frame_a,
    const uint8_t* frame_b,
    int width,
    int height,
    float alpha,
    bool is_scene_cut,
    uint8_t* out_rgba
) {
    if (!frame_a || !frame_b || !out_rgba || width <= 0 || height <= 0) return;

    const size_t bytes = static_cast<size_t>(width) * static_cast<size_t>(height) * 4u;
    if (is_scene_cut) {
        std::memcpy(out_rgba, (alpha < 0.5f) ? frame_a : frame_b, bytes);
        return;
    }

    const int blk = 16;
    const int search = 6;
    const int gw = std::max(1, (width + blk - 1) / blk);
    const int gh = std::max(1, (height + blk - 1) / blk);
    std::vector<int8_t> mvx(static_cast<size_t>(gw) * gh, 0);
    std::vector<int8_t> mvy(static_cast<size_t>(gw) * gh, 0);

    for (int by = 0; by < gh; ++by) {
        const int y0 = by * blk;
        const int y1 = std::min(y0 + blk, height);
        for (int bx = 0; bx < gw; ++bx) {
            const int x0 = bx * blk;
            const int x1 = std::min(x0 + blk, width);

            int best_dx = 0, best_dy = 0;
            int best_sad = 1e9;
            for (int dy = -search; dy <= search; dy += 2) {
                for (int dx = -search; dx <= search; dx += 2) {
                    int sad = 0;
                    for (int y = y0; y < y1; y += 2) {
                        const int ry = std::clamp(y + dy, 0, height - 1);
                        for (int x = x0; x < x1; x += 2) {
                            const int rx = std::clamp(x + dx, 0, width - 1);
                            const size_t ia = (static_cast<size_t>(y) * width + x) * 4u;
                            const size_t ib = (static_cast<size_t>(ry) * width + rx) * 4u;
                            sad += std::abs(static_cast<int>(frame_a[ia]) - static_cast<int>(frame_b[ib])) +
                                   std::abs(static_cast<int>(frame_a[ia + 1]) - static_cast<int>(frame_b[ib + 1])) +
                                   std::abs(static_cast<int>(frame_a[ia + 2]) - static_cast<int>(frame_b[ib + 2]));
                        }
                    }
                    if (sad < best_sad) {
                        best_sad = sad;
                        best_dx = dx;
                        best_dy = dy;
                    }
                }
            }
            const size_t gi = static_cast<size_t>(by) * gw + bx;
            mvx[gi] = static_cast<int8_t>(best_dx);
            mvy[gi] = static_cast<int8_t>(best_dy);
        }
    }

    const float w_a = 1.0f - alpha;
    const float w_b = alpha;

    for (int y = 0; y < height; ++y) {
        const int by = std::min(y / blk, gh - 1);
        for (int x = 0; x < width; ++x) {
            const int bx = std::min(x / blk, gw - 1);
            const size_t gi = static_cast<size_t>(by) * gw + bx;
            const float dx = static_cast<float>(mvx[gi]);
            const float dy = static_cast<float>(mvy[gi]);

            const float ax = static_cast<float>(x) - dx * alpha;
            const float ay = static_cast<float>(y) - dy * alpha;
            const float bx_p = static_cast<float>(x) + dx * (1.0f - alpha);
            const float by_p = static_cast<float>(y) + dy * (1.0f - alpha);

            const size_t oi = (static_cast<size_t>(y) * width + x) * 4u;
            for (int c = 0; c < 3; ++c) {
                const float va = sample_bilinear(frame_a, width, height, ax, ay, c);
                const float vb = sample_bilinear(frame_b, width, height, bx_p, by_p, c);
                out_rgba[oi + c] = static_cast<uint8_t>(std::clamp(std::lround(va * w_a + vb * w_b), 0L, 255L));
            }
            out_rgba[oi + 3] = 255;
        }
    }
}

} // namespace mexxz
