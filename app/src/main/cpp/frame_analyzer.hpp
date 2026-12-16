#pragma once
#include <cstdint>

namespace mexxz {

struct AnalyzedSliders {
    int recover_details;
    int revert_compression;
    int sharpen;
    int reduce_noise;
    int deblur;
    int dehalo;
    int recover_original;
};

AnalyzedSliders analyze_frame_quality_rgba(const uint8_t* rgba, int width, int height);

} // namespace mexxz
