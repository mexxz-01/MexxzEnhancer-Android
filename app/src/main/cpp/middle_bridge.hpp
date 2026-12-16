#pragma once

#include <cstdint>
#include <vector>
#include "tiled_enhancer.hpp"

namespace mexxz {

struct SessionConfig {
    int src_w = 0;
    int src_h = 0;
    int out_w = 0;
    int out_h = 0;
    float scene_cut_threshold = 0.12f;
    bool enhancements_enabled = true;
};

struct SessionStats {
    int frames_processed = 0;
    int scene_cuts = 0;
};

/**
 * Stateful C++20 native Middle-Bridge timeline session.
 * Maintains reusable scratch buffers and parameter state across a clip render.
 */
class TimelineSession {
public:
    void configure(const SessionConfig& cfg);
    void update_params(const EnhancementParams& params, bool enhancements_enabled);

    /**
     * Evaluates scene cut, resizes frame cleanly, and applies C++ enhancement pass.
     * Returns true if a scene cut was detected against the previous source frame.
     */
    bool process_frame_rgba(
        const uint8_t* curr_src_rgba,
        const uint8_t* prev_src_rgba,
        uint8_t* out_rgba
    );

    SessionStats stats() const { return stats_; }

private:
    SessionConfig cfg_{};
    EnhancementParams params_{};
    SessionStats stats_{};
    std::vector<uint8_t> resized_orig_scratch_;
};

} // namespace mexxz
