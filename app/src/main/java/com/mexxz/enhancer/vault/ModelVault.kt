package com.mexxz.enhancer.vault

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.mexxz.enhancer.model.ModelCatalogEntry
import com.mexxz.enhancer.model.ModelKind
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

object ModelVault {

    const val BUILTIN_GPU_ENHANCER_ID = "builtin/adreno-shader-sr"
    const val BUILTIN_MOTION_INTERP_ID = "builtin/motion-compensated-interp"

    fun modelsDir(context: Context): File =
        File(context.filesDir, "models").apply { mkdirs() }

    fun listModels(context: Context): List<ModelCatalogEntry> {
        val builtins = listOf(
            ModelCatalogEntry(
                id = BUILTIN_GPU_ENHANCER_ID,
                name = "Mexxz Adreno/NEON Core SR",
                family = "native-sr",
                kind = ModelKind.ENHANCE,
                scale = 1,
                tileW = 384,
                tileH = 384,
                precision = "fp16",
                bytes = 0L,
                sha256 = "",
                url = "",
                localPath = "builtin://native-sr",
                isBuiltInFallback = true
            ),
            ModelCatalogEntry(
                id = BUILTIN_MOTION_INTERP_ID,
                name = "Mexxz Motion Frame Gen",
                family = "native-mc-interp",
                kind = ModelKind.INTERP,
                scale = 1,
                tileW = 384,
                tileH = 384,
                precision = "fp16",
                bytes = 0L,
                sha256 = "",
                url = "",
                localPath = "builtin://native-interp",
                isBuiltInFallback = true
            )
        )

        val imported = modelsDir(context)
            .listFiles { f -> f.isFile && f.extension.equals("onnx", ignoreCase = true) }
            .orEmpty()
            .sortedBy { it.name.lowercase() }
            .map { file ->
                val isInterp = file.name.contains("rife", ignoreCase = true) ||
                    file.name.contains("interp", ignoreCase = true)
                val scale = when {
                    file.name.contains("4x", ignoreCase = true) -> 4
                    file.name.contains("2x", ignoreCase = true) -> 2
                    else -> 1
                }
                ModelCatalogEntry(
                    id = "local/${file.nameWithoutExtension}",
                    name = file.nameWithoutExtension,
                    family = if (isInterp) "custom-interp" else "custom-onnx",
                    kind = if (isInterp) ModelKind.INTERP else ModelKind.ENHANCE,
                    scale = scale,
                    tileW = 256,
                    tileH = 256,
                    precision = if (file.name.contains("fp16", ignoreCase = true)) "fp16" else "fp32",
                    bytes = file.length(),
                    sha256 = "",
                    url = "",
                    localPath = file.absolutePath,
                    isBuiltInFallback = false
                )
            }

        return builtins + imported
    }

    fun importOnnxModel(context: Context, uri: Uri): ModelCatalogEntry {
        val resolver = context.contentResolver
        var fileName = "custom_model_${System.currentTimeMillis()}.onnx"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val candidate = c.getString(idx)?.trim().orEmpty()
                    if (candidate.isNotEmpty()) fileName = candidate
                }
            }
        }
        if (!fileName.endsWith(".onnx", ignoreCase = true)) {
            fileName += ".onnx"
        }
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val dest = File(modelsDir(context), safeName)

        resolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output, 64 * 1024)
            }
        } ?: throw IllegalStateException("Cannot read selected ONNX file")

        val hash = sha256Hex(dest)
        val isInterp = safeName.contains("rife", ignoreCase = true) ||
            safeName.contains("interp", ignoreCase = true)
        val scale = when {
            safeName.contains("4x", ignoreCase = true) -> 4
            safeName.contains("2x", ignoreCase = true) -> 2
            else -> 1
        }
        return ModelCatalogEntry(
            id = "local/${dest.nameWithoutExtension}",
            name = dest.nameWithoutExtension,
            family = if (isInterp) "custom-interp" else "custom-onnx",
            kind = if (isInterp) ModelKind.INTERP else ModelKind.ENHANCE,
            scale = scale,
            tileW = 256,
            tileH = 256,
            precision = if (safeName.contains("fp16", ignoreCase = true)) "fp16" else "fp32",
            bytes = dest.length(),
            sha256 = hash,
            url = "",
            localPath = dest.absolutePath
        )
    }

    fun deleteModel(entry: ModelCatalogEntry): Boolean {
        if (entry.isBuiltInFallback || entry.localPath == null) return false
        return File(entry.localPath).delete()
    }

    private fun sha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { ins ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = ins.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
