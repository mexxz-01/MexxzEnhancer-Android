# Mexxz Enhancer (Android)

Native C++20 NDK + GLES 3.0 + ONNX Runtime + Google AI Studio (Gemini) mobile video enhancer engineered with a CapCut-inspired full-viewport dark editor UI.

## Features
- **CapCut-Style Mobile Timeline**: OLED viewport with true aspect-ratio live GLES3 preview, draggable split-compare slider, filmstrip scrub bar, in/out trim brackets, audio waveform strip, and haptic snap ticks.
- **Native C++20 Restoration & Motion Engine**: Tiled overlap-blended bicubic/post-processing (`Recover Details`, `Revert Compression`, `Sharpen`, `Reduce Noise`, `Deblur`, `Dehalo`, `Recover Original`), MAD (`0.12`) scene-cut detection, and `2x`/`3x`/`4x` motion-compensated frame generation.
- **Accurate Aspect-Preserving Scaling**: Rotation-aware probing and output sizing (`720p`, `1080p`, `1440p`, `4K`, `2x`, `4x`) preserving original orientation and display aspect ratio.
- **Google AI Studio Mastering**: Bring-your-own Gemini API key (`gemini-2.5-flash`, `gemini-2.5-pro`, `gemini-2.0-flash`) with 3-keyframe smart scan and saved custom AI filter preset cards.
- **ONNX Runtime + Hardware MediaCodec**: Import custom `.onnx` super-resolution models running on NNAPI / XNNPACK plus hardware H.264 / H.265 / HEVC 10-bit HDR10 encoding.
- **GitHub Releases Auto-Updater**: Automatic update check, in-app APK progress downloader, and one-tap installer powered by GitHub Releases.

## Build
```bash
./gradlew testDebugUnitTest assembleRelease
```
