package com.mexxz.enhancer.ai

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import com.mexxz.enhancer.app.DiagnosticsExporter
import com.mexxz.enhancer.model.AiMasteringResult
import com.mexxz.enhancer.model.AiPresetCard
import com.mexxz.enhancer.model.EnhancementSliders
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

/**
 * Google AI Studio (Gemini API) integration for AI Enhanced video mastering.
 * Never logs the user's API key.
 */
object AiStudioClient {

    private const val PREFS_NAME = "mexxz_ai_studio_prefs"
    private const val KEY_API = "api_key"
    private const val KEY_MODEL = "model_id"
    private const val KEY_ENABLED = "ai_enhanced_enabled"
    private const val KEY_PROMPT = "ai_prompt"
    private const val KEY_PRESETS = "ai_saved_presets_json"

    val AVAILABLE_MODELS = listOf(
        "gemini-3.5-flash-lite",
        "gemini-3.5-flash",
        "gemini-3.5-pro",
        "gemini-2.5-pro"
    )

    private val DEPRECATED_MODELS = setOf("gemini-2.5-flash", "gemini-2.0-flash")

    data class Config(
        val apiKey: String = "",
        val modelId: String = "gemini-3.5-flash-lite",
        val enabled: Boolean = false,
        val prompt: String = "Cinema crisp mastering: remove compression blocks, recover natural detail, balanced color"
    ) {
        val hasKey: Boolean get() = apiKey.trim().isNotEmpty()
    }

    fun loadConfig(context: Context): Config {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawModel = (p.getString(KEY_MODEL, "gemini-3.5-flash-lite") ?: "gemini-3.5-flash-lite").trim()
        val migratedModel = if (rawModel in DEPRECATED_MODELS || rawModel.isEmpty()) "gemini-3.5-flash-lite" else rawModel
        if (migratedModel != rawModel) {
            p.edit().putString(KEY_MODEL, migratedModel).apply()
        }
        return Config(
            apiKey = p.getString(KEY_API, "") ?: "",
            modelId = migratedModel,
            enabled = p.getBoolean(KEY_ENABLED, false),
            prompt = p.getString(KEY_PROMPT, Config().prompt) ?: Config().prompt
        )
    }

    fun saveConfig(context: Context, cfg: Config) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_API, cfg.apiKey.trim())
            .putString(KEY_MODEL, cfg.modelId.trim().ifEmpty { "gemini-3.5-flash-lite" })
            .putBoolean(KEY_ENABLED, cfg.enabled)
            .putString(KEY_PROMPT, cfg.prompt)
            .apply()
    }

    fun fetchAvailableModels(apiKey: String): List<String> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) return AVAILABLE_MODELS
        return try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models?key=$cleanKey")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return AVAILABLE_MODELS
            }
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            val arr = JSONObject(text).optJSONArray("models") ?: return AVAILABLE_MODELS
            val discovered = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                val id = m.optString("name", "").removePrefix("models/")
                val methods = m.optJSONArray("supportedGenerationMethods")
                val supportsGen = (0 until (methods?.length() ?: 0)).any { methods?.optString(it) == "generateContent" }
                if (supportsGen && id.startsWith("gemini-") && !id.contains("embedding") && !id.contains("aqa") && id !in DEPRECATED_MODELS) {
                    discovered += id
                }
            }
            val prioritized = discovered.sortedWith(
                compareByDescending<String> { it.contains("3.5") }
                    .thenByDescending { it.contains("flash-lite") }
                    .thenByDescending { it.contains("flash") }
            )
            prioritized.take(6).ifEmpty { AVAILABLE_MODELS }
        } catch (_: Throwable) {
            AVAILABLE_MODELS
        }
    }

    data class VerifyResult(
        val ok: Boolean,
        val message: String,
        val activeModelId: String,
        val models: List<String> = AVAILABLE_MODELS
    )

    fun verifyKeyAndDiscover(apiKey: String, requestedModelId: String): VerifyResult {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) return VerifyResult(false, "Enter a Google AI Studio API key first.", requestedModelId)
        val liveModels = fetchAvailableModels(cleanKey)
        val candidates = listOf(requestedModelId.trim(), "gemini-3.5-flash-lite", liveModels.firstOrNull() ?: "gemini-3.5-flash")
            .filter { it.isNotEmpty() }
            .distinct()

        var lastErr = "Verification failed"
        for (candidate in candidates) {
            val (ok, msg) = verifyKeySingle(cleanKey, candidate)
            if (ok) {
                DiagnosticsExporter.log("ai_studio", "API key verified for $candidate")
                return VerifyResult(true, "Connected ($candidate)", candidate, liveModels)
            }
            lastErr = msg
            if (!msg.contains("no longer available", ignoreCase = true) && !msg.contains("not found", ignoreCase = true)) {
                return VerifyResult(false, msg, requestedModelId, liveModels)
            }
        }
        return VerifyResult(false, lastErr, requestedModelId, liveModels)
    }

    fun verifyKey(apiKey: String, modelId: String): Pair<Boolean, String> {
        val res = verifyKeyAndDiscover(apiKey, modelId)
        return res.ok to res.message
    }

    private fun verifyKeySingle(cleanKey: String, modelId: String): Pair<Boolean, String> {
        return try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=$cleanKey")
            val body = JSONObject().apply {
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", "Reply with OK"))
                        )
                    )
                )
            }
            val (code, resp) = postJson(url, body.toString())
            if (code in 200..299) {
                true to "Connected ($modelId)"
            } else {
                val errMsg = parseErrorMessage(resp) ?: "HTTP $code"
                false to "API error: $errMsg"
            }
        } catch (t: Throwable) {
            false to (t.message ?: "Network error")
        }
    }

    fun savePresetCard(context: Context, card: AiPresetCard): List<AiPresetCard> {
        val current = loadPresetCards(context).filterNot { it.id == card.id }.toMutableList()
        current.add(0, card)
        val trimmed = current.take(12)
        val arr = JSONArray()
        trimmed.forEach { c ->
            arr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("recoverDetails", c.sliders.recoverDetails)
                    put("revertCompression", c.sliders.revertCompression)
                    put("sharpen", c.sliders.sharpen)
                    put("reduceNoise", c.sliders.reduceNoise)
                    put("deblur", c.sliders.deblur)
                    put("dehalo", c.sliders.dehalo)
                    put("recoverOriginal", c.sliders.recoverOriginal)
                    put("contrast", c.contrast.toDouble())
                    put("saturation", c.saturation.toDouble())
                    put("hdr", c.hdr)
                    put("critique", c.critique)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PRESETS, arr.toString())
            .apply()
        return trimmed
    }

    fun deletePresetCard(context: Context, id: String): List<AiPresetCard> {
        val remaining = loadPresetCards(context).filterNot { it.id == id }
        val arr = JSONArray()
        remaining.forEach { c ->
            arr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("recoverDetails", c.sliders.recoverDetails)
                    put("revertCompression", c.sliders.revertCompression)
                    put("sharpen", c.sliders.sharpen)
                    put("reduceNoise", c.sliders.reduceNoise)
                    put("deblur", c.sliders.deblur)
                    put("dehalo", c.sliders.dehalo)
                    put("recoverOriginal", c.sliders.recoverOriginal)
                    put("contrast", c.contrast.toDouble())
                    put("saturation", c.saturation.toDouble())
                    put("hdr", c.hdr)
                    put("critique", c.critique)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PRESETS, arr.toString())
            .apply()
        return remaining
    }

    fun loadPresetCards(context: Context): List<AiPresetCard> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PRESETS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        AiPresetCard(
                            id = o.optString("id"),
                            name = o.optString("name", "AI Preset"),
                            sliders = EnhancementSliders(
                                recoverDetails = o.optInt("recoverDetails", 50),
                                revertCompression = o.optInt("revertCompression", 50),
                                sharpen = o.optInt("sharpen", 50),
                                reduceNoise = o.optInt("reduceNoise", 30),
                                deblur = o.optInt("deblur", 20),
                                dehalo = o.optInt("dehalo", 5),
                                recoverOriginal = o.optInt("recoverOriginal", 0)
                            ),
                            contrast = o.optDouble("contrast", 1.0).toFloat(),
                            saturation = o.optDouble("saturation", 1.0).toFloat(),
                            hdr = o.optBoolean("hdr", false),
                            critique = o.optString("critique", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun analyzeVideoWithAi(
        context: Context,
        uri: Uri,
        durationMs: Long,
        apiKey: String,
        modelId: String,
        userPrompt: String,
        trimStartMs: Long = 0L,
        trimEndMs: Long = durationMs,
        multiFrame: Boolean = true
    ): AiMasteringResult {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return AiMasteringResult(
                ok = false,
                critique = "",
                sliders = EnhancementSliders.AUTO_PRESET,
                error = "Missing Google AI Studio API key"
            )
        }

        val startMs = trimStartMs.coerceAtLeast(0L)
        val endMs = trimEndMs.coerceAtLeast(startMs + 200L)
        val spanMs = (endMs - startMs).coerceAtLeast(200L)
        val timestampsUs = if (multiFrame) {
            listOf(
                (startMs + (spanMs * 0.15)).toLong() * 1000L,
                (startMs + (spanMs * 0.50)).toLong() * 1000L,
                (startMs + (spanMs * 0.82)).toLong() * 1000L
            )
        } else {
            listOf((startMs + (spanMs * 0.35)).toLong() * 1000L)
        }

        val frames = extractFramesJpegBase64(context, uri, timestampsUs)
        if (frames.isEmpty()) {
            return AiMasteringResult(
                ok = false,
                critique = "",
                sliders = EnhancementSliders.AUTO_PRESET,
                error = "Could not extract video keyframes for AI inspection"
            )
        }

        return try {
            val frameDesc = if (frames.size > 1) "${frames.size} sampled keyframes (start/mid/late)" else "this video frame"
            val instruction = """
You are Mexxz Enhancer's video mastering vision AI. Inspect $frameDesc and the user's enhancement goal: "${userPrompt.ifBlank { "Balanced crisp 4K video restoration" }}".
Return ONLY a JSON object with exact keys:
{
  "critique": "concise 1-sentence diagnosis of blur, noise, compression, lighting across scenes",
  "presetName": "short 2-3 word profile name",
  "recoverDetails": <int 0..100>,
  "revertCompression": <int 0..100>,
  "sharpen": <int 0..100>,
  "reduceNoise": <int 0..100>,
  "deblur": <int 0..100>,
  "dehalo": <int 0..100>,
  "recoverOriginal": <int 0..100>,
  "contrast": <float 0.85..1.25>,
  "saturation": <float 0.85..1.30>,
  "recommendHdr": <boolean>
}
            """.trimIndent()
            val parts = JSONArray().put(JSONObject().put("text", instruction))
            frames.forEach { b64 ->
                parts.put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", "image/jpeg")
                            .put("data", b64)
                    )
                )
            }

            val payload = JSONObject()
                .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("responseMimeType", "application/json")
                        .put("temperature", 0.2)
                )
                .toString()

            val tryModels = listOf(modelId.trim(), "gemini-3.5-flash-lite", "gemini-3.5-flash")
                .filter { it.isNotEmpty() }
                .distinct()

            var lastErr = "AI Studio error"
            for (candidate in tryModels) {
                val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$candidate:generateContent?key=$cleanKey")
                val (code, resp) = postJson(url, payload)
                if (code in 200..299) {
                    return parseMasteringResponse(resp)
                }
                val errMsg = parseErrorMessage(resp) ?: "HTTP $code"
                lastErr = "AI Studio error: $errMsg"
                if (!errMsg.contains("no longer available", ignoreCase = true) &&
                    !errMsg.contains("not found", ignoreCase = true)
                ) {
                    break
                }
            }
            AiMasteringResult(
                ok = false,
                critique = "",
                sliders = EnhancementSliders.AUTO_PRESET,
                error = lastErr
            )
        } catch (t: Throwable) {
            AiMasteringResult(
                ok = false,
                critique = "",
                sliders = EnhancementSliders.AUTO_PRESET,
                error = t.message ?: "AI Studio request failed"
            )
        }
    }

    /**
     * Exposed internally for unit tests.
     */
    internal fun parseMasteringResponse(rawBody: String): AiMasteringResult {
        val root = JSONObject(rawBody)
        val candidates = root.optJSONArray("candidates")
        val text = candidates
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?.optJSONObject(0)
            ?.optString("text")
            ?.trim()
            .orEmpty()

        if (text.isEmpty()) {
            return AiMasteringResult(
                ok = false,
                critique = "",
                sliders = EnhancementSliders.AUTO_PRESET,
                error = "Empty AI Studio response"
            )
        }

        val cleaned = text
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val obj = JSONObject(cleaned)

        val sliders = EnhancementSliders(
            recoverDetails = obj.optInt("recoverDetails", 55).coerceIn(0, 100),
            revertCompression = obj.optInt("revertCompression", 50).coerceIn(0, 100),
            sharpen = obj.optInt("sharpen", 52).coerceIn(0, 100),
            reduceNoise = obj.optInt("reduceNoise", 30).coerceIn(0, 100),
            deblur = obj.optInt("deblur", 24).coerceIn(0, 100),
            dehalo = obj.optInt("dehalo", 8).coerceIn(0, 100),
            recoverOriginal = obj.optInt("recoverOriginal", 5).coerceIn(0, 100)
        )

        return AiMasteringResult(
            ok = true,
            critique = obj.optString("critique", "AI mastering profile applied."),
            sliders = sliders,
            contrast = obj.optDouble("contrast", 1.04).toFloat().coerceIn(0.80f, 1.30f),
            saturation = obj.optDouble("saturation", 1.05).toFloat().coerceIn(0.80f, 1.35f),
            recommendHdr = obj.optBoolean("recommendHdr", false),
            presetName = obj.optString("presetName", "AI Mastered")
        )
    }

    private fun extractFramesJpegBase64(
        context: Context,
        uri: Uri,
        timestampsUs: List<Long>
    ): List<String> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val targetW = 576
            timestampsUs.mapNotNull { tUs ->
                val bmp = retriever.getFrameAtTime(tUs.coerceAtLeast(0L), MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: return@mapNotNull null
                val scaled = if (bmp.width > targetW) {
                    val targetH = (bmp.height * (targetW.toFloat() / bmp.width.toFloat())).roundToInt().coerceAtLeast(2)
                    Bitmap.createScaledBitmap(bmp, targetW, targetH, true).also { bmp.recycle() }
                } else {
                    bmp
                }
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 78, baos)
                scaled.recycle()
                Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            }
        } catch (_: Throwable) {
            emptyList()
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun postJson(url: URL, jsonBody: String): Pair<Int, String> {
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        return try {
            conn.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            code to text
        } finally {
            conn.disconnect()
        }
    }

    private fun parseErrorMessage(raw: String): String? {
        return runCatching {
            JSONObject(raw).optJSONObject("error")?.optString("message")
        }.getOrNull()
    }
}
