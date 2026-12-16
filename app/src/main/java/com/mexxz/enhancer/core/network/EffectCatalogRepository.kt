package com.mexxz.enhancer.core.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.mexxz.enhancer.BuildConfig
import com.mexxz.enhancer.core.gl.LutCubeParser
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

sealed interface BundleDownloadState {
    data object Idle : BundleDownloadState
    data class Downloading(val progress: Float) : BundleDownloadState
    data object Cached : BundleDownloadState
    data class Error(val message: String) : BundleDownloadState
}

@Singleton
class EffectCatalogRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: RemoteCatalogApi,
    private val httpClient: OkHttpClient,
    private val json: Json
) {
    private val effectsDir: File
        get() = File(context.filesDir, "effects").apply { mkdirs() }

    private val _catalog = MutableStateFlow<List<RemoteEffectDto>>(emptyList())
    val catalog: StateFlow<List<RemoteEffectDto>> = _catalog.asStateFlow()

    private val _downloadStates = MutableStateFlow<Map<String, BundleDownloadState>>(emptyMap())
    val downloadStates: StateFlow<Map<String, BundleDownloadState>> = _downloadStates.asStateFlow()

    suspend fun loadCatalog(remoteUrl: String = ""): List<RemoteEffectDto> = withContext(Dispatchers.IO) {
        val local = loadBundledFallback()
        val remote = if (remoteUrl.isNotBlank()) {
            runCatching { api.fetchCatalog(remoteUrl).effects }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val merged = (local + remote)
            .filter { it.minAppVersion <= BuildConfig.VERSION_CODE }
            .distinctBy { it.id }

        _catalog.value = merged
        refreshCachedStates(merged)
        merged
    }

    private fun loadBundledFallback(): List<RemoteEffectDto> {
        return runCatching {
            context.assets.open("effects_catalog.json").bufferedReader(Charsets.UTF_8).use { r ->
                json.decodeFromString<RemoteCatalogDto>(r.readText()).effects
            }
        }.getOrDefault(emptyList())
    }

    private fun refreshCachedStates(items: List<RemoteEffectDto>) {
        val map = HashMap<String, BundleDownloadState>(items.size)
        items.forEach { item ->
            map[item.id] = if (item.assetPath.isNotBlank() || File(effectsDir, item.id).exists()) {
                BundleDownloadState.Cached
            } else {
                BundleDownloadState.Idle
            }
        }
        _downloadStates.value = map
    }

    fun loadLutBitmap(effect: RemoteEffectDto): Bitmap? {
        // Check cached extracted bundle first
        val cachedDir = File(effectsDir, effect.id)
        val cachedPng = File(cachedDir, "lut.png")
        if (cachedPng.isFile) {
            return BitmapFactory.decodeFile(cachedPng.absolutePath)
        }
        val cachedCube = File(cachedDir, "lut.cube")
        if (cachedCube.isFile) {
            return runCatching { LutCubeParser.parse(cachedCube.readText()).toBitmap() }.getOrNull()
        }
        if (effect.assetPath.isNotBlank()) {
            return runCatching {
                context.assets.open(effect.assetPath).use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
        }
        return null
    }

    suspend fun downloadEffectBundle(
        effect: RemoteEffectDto,
        diskLimitBytes: Long = 250L * 1024L * 1024L
    ): Result<File> = withContext(Dispatchers.IO) {
        val url = effect.downloadUrl.trim()
        if (url.isEmpty()) {
            val dir = File(effectsDir, effect.id).apply { mkdirs() }
            return@withContext Result.success(dir)
        }

        _downloadStates.update { it + (effect.id to BundleDownloadState.Downloading(0f)) }
        val tmpZip = File(context.cacheDir, "effect_${effect.id}.zip")
        return@withContext try {
            val req = Request.Builder().url(url).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body ?: error("Empty bundle body")
                val total = body.contentLength()
                var done = 0L
                val buf = ByteArray(16 * 1024)
                FileOutputStream(tmpZip).use { out ->
                    body.byteStream().use { inp ->
                        while (true) {
                            val r = inp.read(buf)
                            if (r <= 0) break
                            out.write(buf, 0, r)
                            done += r
                            val p = if (total > 0L) (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0.5f
                            _downloadStates.update { it + (effect.id to BundleDownloadState.Downloading(p)) }
                        }
                    }
                }
            }

            if (effect.sha256.isNotBlank() && !ZipBundleValidator.verifyChecksum(tmpZip, effect.sha256)) {
                tmpZip.delete()
                error("SHA-256 checksum mismatch for ${effect.id}")
            }

            val targetDir = File(effectsDir, effect.id)
            if (targetDir.exists()) targetDir.deleteRecursively()
            ZipBundleValidator.extractSafeZip(tmpZip, targetDir)
            tmpZip.delete()
            ZipBundleValidator.enforceDiskLimit(effectsDir, diskLimitBytes)

            _downloadStates.update { it + (effect.id to BundleDownloadState.Cached) }
            Result.success(targetDir)
        } catch (t: Throwable) {
            tmpZip.delete()
            _downloadStates.update { it + (effect.id to BundleDownloadState.Error(t.message ?: "Download failed")) }
            Result.failure(t)
        }
    }

    fun cacheSizeBytes(): Long =
        effectsDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun clearDownloadedCache(): Long {
        effectsDir.listFiles()?.forEach { it.deleteRecursively() }
        refreshCachedStates(_catalog.value)
        return cacheSizeBytes()
    }
}
