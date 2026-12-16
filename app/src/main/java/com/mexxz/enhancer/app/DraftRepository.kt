package com.mexxz.enhancer.app

import android.content.Context
import com.mexxz.enhancer.model.EnhancementSliders
import com.mexxz.enhancer.model.InterpMultiplier
import com.mexxz.enhancer.model.ProjectDraft
import com.mexxz.enhancer.model.ScaleAspectMode
import com.mexxz.enhancer.model.UpscaleTarget
import org.json.JSONArray
import org.json.JSONObject

object DraftRepository {
    private const val PREFS = "mexxz_drafts_prefs"
    private const val KEY_DRAFTS = "drafts_json"

    fun loadDrafts(context: Context): List<ProjectDraft> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_DRAFTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val target = UpscaleTarget.entries.firstOrNull { it.name == o.optString("upscaleTarget") }
                        ?: UpscaleTarget.X1
                    val aspect = ScaleAspectMode.entries.firstOrNull { it.name == o.optString("aspectMode") }
                        ?: ScaleAspectMode.SOURCE
                    val mult = InterpMultiplier.entries.firstOrNull { it.name == o.optString("interpMultiplier") }
                        ?: InterpMultiplier.X2
                    add(
                        ProjectDraft(
                            id = o.optString("id"),
                            title = o.optString("title", "Untitled Clip"),
                            uriString = o.optString("uriString"),
                            width = o.optInt("width", 1920),
                            height = o.optInt("height", 1080),
                            fps = o.optDouble("fps", 30.0).toFloat(),
                            durationMs = o.optLong("durationMs", 1000L),
                            trimStartMs = o.optLong("trimStartMs", 0L),
                            trimEndMs = o.optLong("trimEndMs", o.optLong("durationMs", 1000L)),
                            thumbnailPath = o.optString("thumbnailPath").ifBlank { null },
                            upscaleTarget = target,
                            aspectMode = aspect,
                            interpEnabled = o.optBoolean("interpEnabled", false),
                            interpMultiplier = mult,
                            enhancementsEnabled = o.optBoolean("enhancementsEnabled", true),
                            sliders = EnhancementSliders(
                                recoverDetails = o.optInt("s0", 50),
                                revertCompression = o.optInt("s1", 50),
                                sharpen = o.optInt("s2", 50),
                                reduceNoise = o.optInt("s3", 30),
                                deblur = o.optInt("s4", 20),
                                dehalo = o.optInt("s5", 5),
                                recoverOriginal = o.optInt("s6", 0)
                            ),
                            contrast = o.optDouble("contrast", 1.0).toFloat(),
                            saturation = o.optDouble("saturation", 1.0).toFloat(),
                            sdrToHdr = o.optBoolean("sdrToHdr", false),
                            aiPresetBadge = o.optString("aiPresetBadge", ""),
                            updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun upsertDraft(context: Context, draft: ProjectDraft): List<ProjectDraft> {
        val list = loadDrafts(context).filterNot { it.uriString == draft.uriString || it.id == draft.id }.toMutableList()
        list.add(0, draft)
        val trimmed = list.take(20)
        persist(context, trimmed)
        return trimmed
    }

    fun deleteDraft(context: Context, id: String): List<ProjectDraft> {
        val trimmed = loadDrafts(context).filterNot { it.id == id }
        persist(context, trimmed)
        return trimmed
    }

    private fun persist(context: Context, drafts: List<ProjectDraft>) {
        val arr = JSONArray()
        drafts.forEach { d ->
            arr.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("title", d.title)
                    put("uriString", d.uriString)
                    put("width", d.width)
                    put("height", d.height)
                    put("fps", d.fps.toDouble())
                    put("durationMs", d.durationMs)
                    put("trimStartMs", d.trimStartMs)
                    put("trimEndMs", d.trimEndMs)
                    put("thumbnailPath", d.thumbnailPath ?: "")
                    put("upscaleTarget", d.upscaleTarget.name)
                    put("aspectMode", d.aspectMode.name)
                    put("interpEnabled", d.interpEnabled)
                    put("interpMultiplier", d.interpMultiplier.name)
                    put("enhancementsEnabled", d.enhancementsEnabled)
                    put("s0", d.sliders.recoverDetails)
                    put("s1", d.sliders.revertCompression)
                    put("s2", d.sliders.sharpen)
                    put("s3", d.sliders.reduceNoise)
                    put("s4", d.sliders.deblur)
                    put("s5", d.sliders.dehalo)
                    put("s6", d.sliders.recoverOriginal)
                    put("contrast", d.contrast.toDouble())
                    put("saturation", d.saturation.toDouble())
                    put("sdrToHdr", d.sdrToHdr)
                    put("aiPresetBadge", d.aiPresetBadge)
                    put("updatedAtMs", d.updatedAtMs)
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DRAFTS, arr.toString())
            .apply()
    }
}
