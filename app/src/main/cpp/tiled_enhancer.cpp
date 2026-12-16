#include "tiled_enhancer.hpp"
#include <algorithm>
#include <cmath>
#include <cstring>

namespace mexxz {

namespace {

inline float cubic_weight(float t) {
    const float a = -0.5f;
    t = std::abs(t);
    if (t <= 1.0f) {
        return (a + 2.0f) * t * t * t - (a + 3.0f) * t * t + 1.0f;
    }
    if (t < 2.0f) {
        return a * t * t * t - 5.0f * a * t * t + 8.0f * a * t - 4.0f * a;
    }
    return 0.0f;
}

inline uint8_t clamp_u8(float v) {
    return static_cast<uint8_t>(std::clamp(std::lround(v), 0L, 255L));
}

} // namespace

std::vector<int> compute_tile_grid(int total_len, int tile_size, int overlap) {
    std::vector<int> origins;
    if (total_len <= tile_size) {
        origins.push_back(0);
        return origins;
    }
    const int step = std::max(1, tile_size - overlap);
    for (int pos = 0; pos + tile_size < total_len; pos += step) {
        origins.push_back(pos);
    }
    const int last = total_len - tile_size;
    if (origins.empty() || origins.back() != last) {
        origins.push_back(last);
    }
    return origins;
}

std::vector<float> compute_ramp_1d(int len, int up, int dn) {
    std::vector<float> r(static_cast<size_t>(len), 1.0f);
    if (up > 0) {
        const int u = std::min(up, len);
        for (int i = 0; i < u; ++i) {
            r[i] = static_cast<float>(i + 1) / static_cast<float>(u + 1);
        }
    }
    if (dn > 0) {
        const int d = std::min(dn, len);
        for (int i = 0; i < d; ++i) {
            const float w = static_cast<float>(i + 1) / static_cast<float>(d + 1);
            r[len - 1 - i] = std::min(r[len - 1 - i], w);
        }
    }
    return r;
}

void bicubic_resize_rgba(
    const uint8_t* src, int src_w, int src_h,
    uint8_t* dst, int dst_w, int dst_h
) {
    if (!src || !dst || src_w <= 0 || src_h <= 0 || dst_w <= 0 || dst_h <= 0) return;
    if (src_w == dst_w && src_h == dst_h) {
        std::memcpy(dst, src, static_cast<size_t>(src_w) * src_h * 4u);
        return;
    }

    const float scale_x = static_cast<float>(src_w) / static_cast<float>(dst_w);
    const float scale_y = static_cast<float>(src_h) / static_cast<float>(dst_h);

    for (int dy = 0; dy < dst_h; ++dy) {
        const float fy = (dy + 0.5f) * scale_y - 0.5f;
        const int iy = static_cast<int>(std::floor(fy));
        const float wy[4] = {
            cubic_weight(fy - (iy - 1)),
            cubic_weight(fy - iy),
            cubic_weight(fy - (iy + 1)),
            cubic_weight(fy - (iy + 2))
        };

        for (int dx = 0; dx < dst_w; ++dx) {
            const float fx = (dx + 0.5f) * scale_x - 0.5f;
            const int ix = static_cast<int>(std::floor(fx));
            const float wx[4] = {
                cubic_weight(fx - (ix - 1)),
                cubic_weight(fx - ix),
                cubic_weight(fx - (ix + 1)),
                cubic_weight(fx - (ix + 2))
            };

            float r = 0.0f, g = 0.0f, b = 0.0f, wsum = 0.0f;
            for (int ky = 0; ky < 4; ++ky) {
                const int sy = std::clamp(iy - 1 + ky, 0, src_h - 1);
                const float w_y = wy[ky];
                for (int kx = 0; kx < 4; ++kx) {
                    const int sx = std::clamp(ix - 1 + kx, 0, src_w - 1);
                    const float w = w_y * wx[kx];
                    const size_t si = (static_cast<size_t>(sy) * src_w + sx) * 4u;
                    r += src[si] * w;
                    g += src[si + 1] * w;
                    b += src[si + 2] * w;
                    wsum += w;
                }
            }

            const float inv = (wsum > 1e-6f) ? (1.0f / wsum) : 1.0f;
            const size_t di = (static_cast<size_t>(dy) * dst_w + dx) * 4u;
            dst[di] = clamp_u8(r * inv);
            dst[di + 1] = clamp_u8(g * inv);
            dst[di + 2] = clamp_u8(b * inv);
            dst[di + 3] = 255;
        }
    }
}

void pack_tile_nchw(
    const uint8_t* curr_rgba,
    const uint8_t* prev_rgba,
    int frame_w,
    int frame_h,
    int x0,
    int y0,
    int tw,
    int th,
    int channels,
    const EnhancementParams& params,
    float* out_nchw
) {
    const size_t plane = static_cast<size_t>(tw) * static_cast<size_t>(th);
    const float inv255 = 1.0f / 255.0f;
    const uint8_t* prev = prev_rgba ? prev_rgba : curr_rgba;

    for (int y = 0; y < th; ++y) {
        const int sy = std::clamp(y0 + y, 0, frame_h - 1);
        for (int x = 0; x < tw; ++x) {
            const int sx = std::clamp(x0 + x, 0, frame_w - 1);
            const size_t src_i = (static_cast<size_t>(sy) * frame_w + sx) * 4u;
            const size_t dst_i = static_cast<size_t>(y) * tw + x;

            out_nchw[dst_i] = curr_rgba[src_i] * inv255;
            out_nchw[plane + dst_i] = curr_rgba[src_i + 1] * inv255;
            out_nchw[2 * plane + dst_i] = curr_rgba[src_i + 2] * inv255;

            if (channels == 6 || channels == 12) {
                out_nchw[3 * plane + dst_i] = prev[src_i] * inv255;
                out_nchw[4 * plane + dst_i] = prev[src_i + 1] * inv255;
                out_nchw[5 * plane + dst_i] = prev[src_i + 2] * inv255;
            }
        }
    }

    if (channels == 9 || channels == 12) {
        const int base_c = (channels == 12) ? 6 : 3;
        const float cond[6] = {
            params.recover_details,
            params.revert_compression,
            params.sharpen,
            params.reduce_noise,
            params.deblur,
            params.dehalo
        };
        for (int c = 0; c < 6; ++c) {
            std::fill_n(out_nchw + static_cast<size_t>(base_c + c) * plane, plane, cond[c]);
        }
    }
}

void blend_tile_nchw(
    const float* tile_nchw,
    int out_tw,
    int out_th,
    int dst_x0,
    int dst_y0,
    int dst_w,
    int dst_h,
    int overlap_out,
    float* accum_rgb,
    float* accum_w
) {
    const int up_x = (dst_x0 > 0) ? overlap_out : 0;
    const int dn_x = (dst_x0 + out_tw < dst_w) ? overlap_out : 0;
    const int up_y = (dst_y0 > 0) ? overlap_out : 0;
    const int dn_y = (dst_y0 + out_th < dst_h) ? overlap_out : 0;

    const auto rx = compute_ramp_1d(out_tw, up_x, dn_x);
    const auto ry = compute_ramp_1d(out_th, up_y, dn_y);
    const size_t plane = static_cast<size_t>(out_tw) * static_cast<size_t>(out_th);

    const int valid_w = std::min(out_tw, dst_w - dst_x0);
    const int valid_h = std::min(out_th, dst_h - dst_y0);

    for (int y = 0; y < valid_h; ++y) {
        const float wy = ry[y];
        const int dy = dst_y0 + y;
        for (int x = 0; x < valid_w; ++x) {
            const float w = wy * rx[x];
            const size_t ti = static_cast<size_t>(y) * out_tw + x;
            const size_t di = static_cast<size_t>(dy) * dst_w + (dst_x0 + x);
            float r = tile_nchw[ti];
            float g = tile_nchw[plane + ti];
            float b = tile_nchw[2 * plane + ti];
            if (!std::isfinite(r)) r = 0.0f;
            if (!std::isfinite(g)) g = 0.0f;
            if (!std::isfinite(b)) b = 0.0f;

            accum_rgb[di * 3 + 0] += std::clamp(r, 0.0f, 1.0f) * w;
            accum_rgb[di * 3 + 1] += std::clamp(g, 0.0f, 1.0f) * w;
            accum_rgb[di * 3 + 2] += std::clamp(b, 0.0f, 1.0f) * w;
            accum_w[di] += w;
        }
    }
}

void finalize_accum_rgba(
    const float* accum_rgb,
    const float* accum_w,
    int dst_w,
    int dst_h,
    uint8_t* out_rgba
) {
    const size_t total = static_cast<size_t>(dst_w) * static_cast<size_t>(dst_h);
    for (size_t i = 0; i < total; ++i) {
        const float inv = (accum_w[i] > 1e-6f) ? (255.0f / accum_w[i]) : 0.0f;
        out_rgba[i * 4 + 0] = clamp_u8(accum_rgb[i * 3 + 0] * inv);
        out_rgba[i * 4 + 1] = clamp_u8(accum_rgb[i * 3 + 1] * inv);
        out_rgba[i * 4 + 2] = clamp_u8(accum_rgb[i * 3 + 2] * inv);
        out_rgba[i * 4 + 3] = 255;
    }
}

void apply_enhancement_post_rgba(
    const uint8_t* orig_resized_rgba,
    uint8_t* target_rgba,
    int width,
    int height,
    const EnhancementParams& params
) {
    if (!target_rgba || width < 3 || height < 3) return;

    const float sharpen_amt = params.sharpen * 0.65f + params.deblur * 0.45f;
    const float detail_amt = params.recover_details * 0.45f;
    const float smooth_amt = std::clamp(params.reduce_noise * 0.45f + params.revert_compression * 0.35f, 0.0f, 0.75f);
    const float dehalo_amt = params.dehalo;
    const float rec_orig = std::clamp(params.recover_original, 0.0f, 0.85f);
    const bool has_grade = std::abs(params.contrast - 1.0f) > 1e-3f || std::abs(params.saturation - 1.0f) > 1e-3f;

    if (sharpen_amt < 1e-3f && detail_amt < 1e-3f && smooth_amt < 1e-3f &&
        dehalo_amt < 1e-3f && rec_orig < 1e-3f && !params.sdr_to_hdr && !has_grade) {
        return;
    }

    std::vector<uint8_t> src(target_rgba, target_rgba + static_cast<size_t>(width) * height * 4u);

    for (int y = 1; y < height - 1; ++y) {
        for (int x = 1; x < width - 1; ++x) {
            const size_t i = (static_cast<size_t>(y) * width + x) * 4u;
            const size_t il = i - 4u;
            const size_t ir = i + 4u;
            const size_t iu = i - static_cast<size_t>(width) * 4u;
            const size_t id = i + static_cast<size_t>(width) * 4u;

            float rgb[3];
            for (int c = 0; c < 3; ++c) {
                const float center = static_cast<float>(src[i + c]);
                const float left = static_cast<float>(src[il + c]);
                const float right = static_cast<float>(src[ir + c]);
                const float up = static_cast<float>(src[iu + c]);
                const float down = static_cast<float>(src[id + c]);

                const float blur = 0.25f * (left + right + up + down);
                float val = center;

                if (smooth_amt > 1e-3f) {
                    const float edge = std::abs(center - blur);
                    const float flat_w = std::clamp(1.0f - edge / 22.0f, 0.0f, 1.0f);
                    val = val * (1.0f - smooth_amt * flat_w) + blur * (smooth_amt * flat_w);
                }

                const float high = val - blur;
                val += high * (sharpen_amt + detail_amt);

                if (dehalo_amt > 1e-3f) {
                    const float mn = std::min({left, right, up, down});
                    const float mx = std::max({left, right, up, down});
                    const float clamped = std::clamp(val, mn, mx);
                    val = val * (1.0f - dehalo_amt) + clamped * dehalo_amt;
                }

                if (orig_resized_rgba && rec_orig > 1e-3f) {
                    val = val * (1.0f - rec_orig) + static_cast<float>(orig_resized_rgba[i + c]) * rec_orig;
                }

                if (params.sdr_to_hdr) {
                    float norm = std::clamp(val * (1.0f / 255.0f), 0.0f, 1.0f);
                    norm = std::pow(norm, 0.90f);
                    val = norm * 255.0f;
                }

                rgb[c] = val;
            }

            if (has_grade) {
                const float luma = 0.2126f * rgb[0] + 0.7152f * rgb[1] + 0.0722f * rgb[2];
                for (int c = 0; c < 3; ++c) {
                    float v = luma + (rgb[c] - luma) * params.saturation;
                    v = (v - 127.5f) * params.contrast + 127.5f;
                    rgb[c] = v;
                }
            }

            target_rgba[i + 0] = clamp_u8(rgb[0]);
            target_rgba[i + 1] = clamp_u8(rgb[1]);
            target_rgba[i + 2] = clamp_u8(rgb[2]);
        }
    }
}

} // namespace mexxz
