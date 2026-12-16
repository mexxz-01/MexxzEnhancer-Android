#include <jni.h>
#include <android/log.h>
#include <cstdint>
#include <vector>

#include "scene_cut.hpp"
#include "frame_analyzer.hpp"
#include "tiled_enhancer.hpp"
#include "frame_interpolator.hpp"
#include "middle_bridge.hpp"

#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, "MexxzEngine", __VA_ARGS__)

namespace {

mexxz::EnhancementParams unpack_params(
    const jfloat* arr,
    jfloat contrast,
    jfloat saturation,
    jboolean hdr
) {
    mexxz::EnhancementParams p;
    if (arr) {
        p.recover_details = arr[0];
        p.revert_compression = arr[1];
        p.sharpen = arr[2];
        p.reduce_noise = arr[3];
        p.deblur = arr[4];
        p.dehalo = arr[5];
        p.recover_original = arr[6];
    }
    p.contrast = contrast;
    p.saturation = saturation;
    p.sdr_to_hdr = (hdr == JNI_TRUE);
    return p;
}

} // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_mexxz_enhancer_engine_NativeBridge_isSceneCut(
    JNIEnv* env, jobject,
    jobject prev_buf, jobject curr_buf,
    jint width, jint height, jfloat threshold
) {
    auto* prev = static_cast<const uint8_t*>(env->GetDirectBufferAddress(prev_buf));
    auto* curr = static_cast<const uint8_t*>(env->GetDirectBufferAddress(curr_buf));
    return mexxz::is_scene_cut_rgba(prev, curr, width, height, threshold) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jintArray JNICALL
Java_com_mexxz_enhancer_engine_NativeBridge_analyzeFrameQuality(
    JNIEnv* env, jobject,
    jobject rgba_buf, jint width, jint height
) {
    auto* ptr = static_cast<const uint8_t*>(env->GetDirectBufferAddress(rgba_buf));
    const auto s = mexxz::analyze_frame_quality_rgba(ptr, width, height);
    jint vals[7] = {
        s.recover_details,
        s.revert_compression,
        s.sharpen,
        s.reduce_noise,
        s.deblur,
        s.dehalo,
        s.recover_original
    };
    jintArray out = env->NewIntArray(7);
    env->SetIntArrayRegion(out, 0, 7, vals);
    return out;
}

JNIEXPORT jintArray JNICALL
Java_com_mexxz_enhancer_engine_NativeBridge_computeTileGrid(
    JNIEnv* env, jobject,
    jint total_len, jint tile_size, jint overlap
) {
    const auto origins = mexxz::compute_tile_grid(total_len, tile_size, overlap);
    jintArray out = env->NewIntArray(static_cast<jsize>(origins.size()));
    std::vector<jint> tmp(origins.begin(), origins.end());
    env->SetIntArrayRegion(out, 0, static_cast<jsize>(tmp.size()), tmp.data());
    return out;
}

JNIEXPORT void JNICALL
Java_com_mexxz_enhancer_engine_NativeBridge_bicubicResizeRgba(
    JNIEnv* env, jobject,
    jobject src_buf, jint src_w, jint src_h,
    jobject dst_buf, jint dst_w, jint dst_h
) {
    auto* src = static_cast<const uint8_t*>(env->GetDirectBufferAddress(src_buf));
    auto* dst = static_cast<uint8_t*>(env->GetDirectBufferAddress(dst_buf));
    mexxz::bicubic_resize_rgba(src, src_w, src_h, dst, dst_w, dst_h);
}

JNIEXPORT void JNICALL
Java_com_mexxz_enhancer_engine_NativeBridge_packTileNchw(
    JNIEnv* env, jobject,
    jobject curr_buf, jobject prev_buf,
    jint frame_w, jint frame_h,
    jint x0, jint y0, jint tw, jint th,
    jint channels, jfloatArray sliders_arr,
    jfloat contrast, jfloat saturation, jboolean hdr,
    jobject out_float_buf
) {
    auto* curr = static_cast<const uint8_t*>(env->GetDirectBufferAddress(curr_buf));
    auto* prev = prev_buf ? static_cast<const uint8_t*>(env->GetDirectBufferAddress(prev_buf)) : nullptr;
    auto* out = static_cast<float*>(env->GetDirectBufferAddress(out_float_buf));
    jfloat* sliders = sliders_arr ? env->GetFloatArrayElements(sliders_arr, nullptr) : nullptr;
    const auto params = unpack_params(sliders, contrast, saturation, hdr);
    if (sliders) env->ReleaseFloatArrayElements(sliders_arr, sliders, JNI_ABORT);

    mexxz::pack_tile_nchw(curr, prev, frame_w, frame_h, x0, y0, tw, th, channels, params, out);
}

JNIEXPORT void JNICALL
Java_com_mexxz_enhancer_engine_NativeBridge_blendTileNchw(
    JNIEnv* env, jobject,
    jobject tile_float_buf,
    jint out_tw, jint out_th,
    jint dst_x0, jint dst_y0,
    jint dst_w, jint dst_h,
    jint overlap_out,
    jobject accum_rgb_buf,
    jobject accum_w_buf
) {
    auto* tile = static_cast<const float*>(env->GetDirectBufferAddress(tile_float_buf));
    auto* accum_rgb = static_cast<float*>(env->GetDirectBufferAddress(accum_rgb_buf));
    auto* accum_w = static_cast<float*>(env->GetDirectBufferAddress(accum_w_buf));
    mexxz::blend_tile_nchw(tile, out_tw, out_th, dst_x0, dst_y0, dst_w, dst_h, overlap_out, accum_rgb, accum_w);
}

JNIEXPORT void JNICALL
Java_com_mexxz_enhancer_engine_NativeBridge_finalizeAccumRgba(
    JNIEnv* env, jobject,
    jobject accum_rgb_buf,
    jobject accum_w_buf,
    jint dst_w, jint dst_h,
    jobject out_rgba_buf
) {
    auto* accum_rgb = static_cast<const float*>(env->GetDirectBufferAddress(accum_rgb_buf));
    auto* accum_w = static_cast<const float*>(env->GetDirectBufferAddress(accum_w_buf));
    auto* out = static_cast<uint8_t*>(env->GetDirectBufferAddress(out_rgba_buf));
    mexxz::finalize_accum_rgba(accum_rgb, accum_w, dst_w, dst_h, out);
}

JNIEXPORT void JNICALL
Java_com_mexxz_enhancer_engine_NativeBridge_applyEnhancementPost(
    JNIEnv* env, jobject,
    jobject orig_resized_buf,
    jobject target_rgba_buf,
    jint width, jint height,
    jfloatArray sliders_arr,
    jfloat contrast, jfloat saturation, jboolean hdr
) {
    auto* orig = orig_resized_buf ? static_cast<const uint8_t*>(env->GetDirectBufferAddress(orig_resized_buf)) : nullptr;
    auto* target = static_cast<uint8_t*>(env->GetDirectBufferAddress(target_rgba_buf));
    jfloat* sliders = sliders_arr ? env->GetFloatArrayElements(sliders_arr, nullptr) : nullptr;
    const auto params = unpack_params(sliders, contrast, saturation, hdr);
    if (sliders) env->ReleaseFloatArrayElements(sliders_arr, sliders, JNI_ABORT);

    mexxz::apply_enhancement_post_rgba(orig, target, width, height, params);
}

JNIEXPORT void JNICALL
Java_com_mexxz_enhancer_engine_NativeBridge_interpolateFrameRgba(
    JNIEnv* env, jobject,
    jobject frame_a_buf,
    jobject frame_b_buf,
    jint width, jint height,
    jfloat alpha, jboolean is_scene_cut,
    jobject out_rgba_buf
) {
    auto* a = static_cast<const uint8_t*>(env->GetDirectBufferAddress(frame_a_buf));
    auto* b = static_cast<const uint8_t*>(env->GetDirectBufferAddress(frame_b_buf));
    auto* out = static_cast<uint8_t*>(env->GetDirectBufferAddress(out_rgba_buf));
    mexxz::interpolate_frame_rgba(a, b, width, height, alpha, is_scene_cut == JNI_TRUE, out);
}

JNIEXPORT void JNICALL
Java_com_mexxz_enhancer_engine_NativeBridge_yuv420ToRgba(
    JNIEnv* env, jobject,
    jobject y_buf, jint y_row_stride,
    jobject u_buf, jint u_row_stride, jint u_pixel_stride,
    jobject v_buf, jint v_row_stride, jint v_pixel_stride,
    jint width, jint height,
    jobject out_rgba_buf
) {
    const auto* y_ptr = static_cast<const uint8_t*>(env->GetDirectBufferAddress(y_buf));
    const auto* u_ptr = static_cast<const uint8_t*>(env->GetDirectBufferAddress(u_buf));
    const auto* v_ptr = static_cast<const uint8_t*>(env->GetDirectBufferAddress(v_buf));
    auto* rgba = static_cast<uint8_t*>(env->GetDirectBufferAddress(out_rgba_buf));
    if (!y_ptr || !u_ptr || !v_ptr || !rgba) return;

    for (int y = 0; y < height; ++y) {
        const int cy = y >> 1;
        const uint8_t* y_row = y_ptr + y * y_row_stride;
        const uint8_t* u_row = u_ptr + cy * u_row_stride;
        const uint8_t* v_row = v_ptr + cy * v_row_stride;
        uint8_t* dst = rgba + static_cast<size_t>(y) * width * 4u;

        for (int x = 0; x < width; ++x) {
            const int cx = x >> 1;
            const int y_val = static_cast<int>(y_row[x]) - 16;
            const int u_val = static_cast<int>(u_row[cx * u_pixel_stride]) - 128;
            const int v_val = static_cast<int>(v_row[cx * v_pixel_stride]) - 128;

            const int c = y_val < 0 ? 0 : y_val;
            int r = (298 * c + 409 * v_val + 128) >> 8;
            int g = (298 * c - 100 * u_val - 208 * v_val + 128) >> 8;
            int b = (298 * c + 516 * u_val + 128) >> 8;

            dst[0] = static_cast<uint8_t>(r < 0 ? 0 : (r > 255 ? 255 : r));
            dst[1] = static_cast<uint8_t>(g < 0 ? 0 : (g > 255 ? 255 : g));
            dst[2] = static_cast<uint8_t>(b < 0 ? 0 : (b > 255 ? 255 : b));
            dst[3] = 255;
            dst += 4;
        }
    }
}

JNIEXPORT void JNICALL
Java_com_mexxz_enhancer_engine_NativeBridge_rgbaToYuv420(
    JNIEnv* env, jobject,
    jobject rgba_buf, jint width, jint height,
    jobject y_buf, jint y_row_stride,
    jobject u_buf, jint u_row_stride, jint u_pixel_stride,
    jobject v_buf, jint v_row_stride, jint v_pixel_stride
) {
    const auto* rgba = static_cast<const uint8_t*>(env->GetDirectBufferAddress(rgba_buf));
    auto* y_ptr = static_cast<uint8_t*>(env->GetDirectBufferAddress(y_buf));
    auto* u_ptr = static_cast<uint8_t*>(env->GetDirectBufferAddress(u_buf));
    auto* v_ptr = static_cast<uint8_t*>(env->GetDirectBufferAddress(v_buf));
    if (!rgba || !y_ptr || !u_ptr || !v_ptr) return;

    for (int y = 0; y < height; ++y) {
        const uint8_t* src = rgba + static_cast<size_t>(y) * width * 4u;
        uint8_t* y_row = y_ptr + y * y_row_stride;
        const bool write_uv = ((y & 1) == 0);
        uint8_t* u_row = write_uv ? (u_ptr + (y >> 1) * u_row_stride) : nullptr;
        uint8_t* v_row = write_uv ? (v_ptr + (y >> 1) * v_row_stride) : nullptr;

        for (int x = 0; x < width; ++x) {
            const int r = src[0];
            const int g = src[1];
            const int b = src[2];
            src += 4;

            const int yv = ((66 * r + 129 * g + 25 * b + 128) >> 8) + 16;
            y_row[x] = static_cast<uint8_t>(yv < 0 ? 0 : (yv > 255 ? 255 : yv));

            if (write_uv && ((x & 1) == 0)) {
                const int cx = x >> 1;
                const int uv = ((-38 * r - 74 * g + 112 * b + 128) >> 8) + 128;
                const int vv = ((112 * r - 94 * g - 18 * b + 128) >> 8) + 128;
                u_row[cx * u_pixel_stride] = static_cast<uint8_t>(uv < 0 ? 0 : (uv > 255 ? 255 : uv));
                v_row[cx * v_pixel_stride] = static_cast<uint8_t>(vv < 0 ? 0 : (vv > 255 ? 255 : vv));
            }
        }
    }
}

JNIEXPORT void JNICALL
Java_com_mexxz_enhancer_engine_NativeBridge_cropRgba(
    JNIEnv* env, jobject,
    jobject src_buf, jint src_w, jint src_h,
    jint crop_x, jint crop_y, jint crop_w, jint crop_h,
    jobject dst_buf
) {
    const auto* src = static_cast<const uint8_t*>(env->GetDirectBufferAddress(src_buf));
    auto* dst = static_cast<uint8_t*>(env->GetDirectBufferAddress(dst_buf));
    if (!src || !dst || crop_w <= 0 || crop_h <= 0) return;
    const int sx0 = crop_x < 0 ? 0 : (crop_x + crop_w > src_w ? src_w - crop_w : crop_x);
    const int sy0 = crop_y < 0 ? 0 : (crop_y + crop_h > src_h ? src_h - crop_h : crop_y);
    if (sx0 < 0 || sy0 < 0) return;
    const size_t row_bytes = static_cast<size_t>(crop_w) * 4u;
    for (int y = 0; y < crop_h; ++y) {
        const uint8_t* src_row = src + (static_cast<size_t>(sy0 + y) * src_w + sx0) * 4u;
        uint8_t* dst_row = dst + static_cast<size_t>(y) * row_bytes;
        std::memcpy(dst_row, src_row, row_bytes);
    }
}

JNIEXPORT jlong JNICALL
Java_com_mexxz_enhancer_engine_NativeBridge_bridgeCreateSession(JNIEnv*, jobject) {
    return reinterpret_cast<jlong>(new mexxz::TimelineSession());
}

JNIEXPORT void JNICALL
Java_com_mexxz_enhancer_engine_NativeBridge_bridgeConfigureSession(
    JNIEnv*, jobject,
    jlong handle,
    jint src_w, jint src_h, jint out_w, jint out_h,
    jfloat scene_cut_threshold, jboolean enhancements_enabled
) {
    auto* sess = reinterpret_cast<mexxz::TimelineSession*>(handle);
    if (!sess) return;
    mexxz::SessionConfig cfg;
    cfg.src_w = src_w;
    cfg.src_h = src_h;
    cfg.out_w = out_w;
    cfg.out_h = out_h;
    cfg.scene_cut_threshold = scene_cut_threshold;
    cfg.enhancements_enabled = (enhancements_enabled == JNI_TRUE);
    sess->configure(cfg);
}

JNIEXPORT void JNICALL
Java_com_mexxz_enhancer_engine_NativeBridge_bridgeUpdateParams(
    JNIEnv* env, jobject,
    jlong handle,
    jfloatArray sliders_arr,
    jfloat contrast, jfloat saturation, jboolean hdr,
    jboolean enhancements_enabled
) {
    auto* sess = reinterpret_cast<mexxz::TimelineSession*>(handle);
    if (!sess) return;
    jfloat* sliders = sliders_arr ? env->GetFloatArrayElements(sliders_arr, nullptr) : nullptr;
    const auto params = unpack_params(sliders, contrast, saturation, hdr);
    if (sliders) env->ReleaseFloatArrayElements(sliders_arr, sliders, JNI_ABORT);
    sess->update_params(params, enhancements_enabled == JNI_TRUE);
}

JNIEXPORT jboolean JNICALL
Java_com_mexxz_enhancer_engine_NativeBridge_bridgeProcessFrame(
    JNIEnv* env, jobject,
    jlong handle,
    jobject curr_src_buf, jobject prev_src_buf, jobject out_rgba_buf
) {
    auto* sess = reinterpret_cast<mexxz::TimelineSession*>(handle);
    if (!sess) return JNI_FALSE;
    const auto* curr = static_cast<const uint8_t*>(env->GetDirectBufferAddress(curr_src_buf));
    const auto* prev = prev_src_buf ? static_cast<const uint8_t*>(env->GetDirectBufferAddress(prev_src_buf)) : nullptr;
    auto* out = static_cast<uint8_t*>(env->GetDirectBufferAddress(out_rgba_buf));
    return sess->process_frame_rgba(curr, prev, out) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mexxz_enhancer_engine_NativeBridge_bridgeDestroySession(JNIEnv*, jobject, jlong handle) {
    auto* sess = reinterpret_cast<mexxz::TimelineSession*>(handle);
    delete sess;
}

} // extern "C"
