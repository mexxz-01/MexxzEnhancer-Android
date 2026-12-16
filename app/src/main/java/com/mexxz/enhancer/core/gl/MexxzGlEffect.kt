package com.mexxz.enhancer.core.gl

import android.content.Context
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram

/**
 * Custom Media3 GlEffect powering BOTH live ExoPlayer preview (`player.setVideoEffects`)
 * and final MP4 Transformer export (`EditedMediaItem.Builder().setEffects(...)`).
 */
@UnstableApi
class MexxzGlEffect(
    private val snapshotProvider: () -> ShaderUniformSnapshot,
    private val isPreview: Boolean
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return MexxzGlShaderProgram(useHdr)
    }

    private inner class MexxzGlShaderProgram(
        useHdr: Boolean
    ) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity= */ 1) {

        private val chain = ShaderChainManager()
        private var width = 1
        private var height = 1

        override fun configure(inputWidth: Int, inputHeight: Int): Size {
            width = inputWidth.coerceAtLeast(1)
            height = inputHeight.coerceAtLeast(1)
            chain.ensureInitialized()
            return Size(width, height)
        }

        override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
            chain.render(
                inputTexId = inputTexId,
                width = width,
                height = height,
                presentationTimeUs = presentationTimeUs,
                snap = snapshotProvider(),
                isPreview = isPreview
            )
        }

        override fun release() {
            chain.release()
            super.release()
        }
    }
}
