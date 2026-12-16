#pragma once
#include <cstdint>
#include <vector>

namespace mexxz {

struct EnhancementParams {
    float recover_details = 0.5f;
    float revert_compression = 0.5f;
    float sharpen = 0.5f;
    float reduce_noise = 0.3f;
    float deblur = 0.2f;
    float dehalo = 0.05f;
    float recover_original = 0.0f;
    float contrast = 1.0f;    // AI color mastering (0.7..1.4)
    float saturation = 1.0f;  // AI color mastering (0.6..1.5)
    bool sdr_to_hdr = false;
};

std::vector<int> compute_tile_grid(int total_len, int tile_size, int overlap);
std::vector<float> compute_ramp_1d(int len, int up, int dn);

void bicubic_resize_rgba(
    const uint8_t* src, int src_w, int src_h,
    uint8_t* dst, int dst_w, int dst_h
);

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
);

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
);

void finalize_accum_rgba(
    const float* accum_rgb,
    const float* accum_w,
    int dst_w,
    int dst_h,
    uint8_t* out_rgba
);

void apply_enhancement_post_rgba(
    const uint8_t* orig_resized_rgba,
    uint8_t* target_rgba,
    int width,
    int height,
    const EnhancementParams& params
);

} // namespace mexxz
