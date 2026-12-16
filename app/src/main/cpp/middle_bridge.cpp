#include "middle_bridge.hpp"
#include "scene_cut.hpp"
#include <cstring>

namespace mexxz {

void TimelineSession::configure(const SessionConfig& cfg) {
    cfg_ = cfg;
    stats_ = {};
    const size_t out_bytes = static_cast<size_t>(cfg.out_w) * static_cast<size_t>(cfg.out_h) * 4u;
    if (out_bytes > 0 && resized_orig_scratch_.size() != out_bytes) {
        resized_orig_scratch_.resize(out_bytes);
    }
}

void TimelineSession::update_params(const EnhancementParams& params, bool enhancements_enabled) {
    params_ = params;
    cfg_.enhancements_enabled = enhancements_enabled;
}

bool TimelineSession::process_frame_rgba(
    const uint8_t* curr_src_rgba,
    const uint8_t* prev_src_rgba,
    uint8_t* out_rgba
) {
    if (!curr_src_rgba || !out_rgba || cfg_.src_w <= 0 || cfg_.src_h <= 0 || cfg_.out_w <= 0 || cfg_.out_h <= 0) {
        return false;
    }

    bool cut = false;
    if (prev_src_rgba) {
        cut = is_scene_cut_rgba(prev_src_rgba, curr_src_rgba, cfg_.src_w, cfg_.src_h, cfg_.scene_cut_threshold);
        if (cut) {
            stats_.scene_cuts += 1;
        }
    }

    bicubic_resize_rgba(curr_src_rgba, cfg_.src_w, cfg_.src_h, out_rgba, cfg_.out_w, cfg_.out_h);

    if (cfg_.enhancements_enabled) {
        const uint8_t* orig_ptr = nullptr;
        if (params_.recover_original > 0.001f && !resized_orig_scratch_.empty()) {
            std::memcpy(resized_orig_scratch_.data(), out_rgba, resized_orig_scratch_.size());
            orig_ptr = resized_orig_scratch_.data();
        }
        apply_enhancement_post_rgba(orig_ptr, out_rgba, cfg_.out_w, cfg_.out_h, params_);
    }

    stats_.frames_processed += 1;
    return cut;
}

} // namespace mexxz
