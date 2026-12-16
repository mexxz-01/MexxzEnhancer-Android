package com.mexxz.enhancer.app

import android.content.Context
import android.os.Build
import com.mexxz.enhancer.BuildConfig
import com.mexxz.enhancer.model.GpuCapabilities
import com.mexxz.enhancer.model.JobProgress
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object DiagnosticsExporter {
    private val logs = CopyOnWriteArrayList<String>()

    fun log(tag: String, msg: String) {
        val ts = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        logs.add("$ts [$tag] $msg")
        if (logs.size > 1200) {
            while (logs.size > 1000) logs.removeAt(0)
        }
    }

    fun exportZip(context: Context, gpu: GpuCapabilities?, lastJob: JobProgress?): File {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val outDir = File(context.cacheDir, "diagnostics").apply { mkdirs() }
        val outFile = File(outDir, "mexxz-diagnostics-$stamp.zip")

        val systemJson = JSONObject().apply {
            put("appVersion", BuildConfig.VERSION_NAME)
            put("manufacturer", Build.MANUFACTURER)
            put("model", Build.MODEL)
            put("device", Build.DEVICE)
            put("androidSdk", Build.VERSION.SDK_INT)
            put("abis", JSONArray(Build.SUPPORTED_ABIS.toList()))
        }

        val gpuJson = JSONObject().apply {
            if (gpu != null) {
                put("socModel", gpu.socModel)
                put("glRenderer", gpu.glRenderer)
                put("glVendor", gpu.glVendor)
                put("totalRamMb", gpu.totalRamBytes / (1024 * 1024))
                put("availRamMb", gpu.availRamBytes / (1024 * 1024))
                put("recommendedRuntime", gpu.recommendedRuntime)
                put("supportsHevc10Bit", gpu.supportsHevc10Bit)
                put("supportsAv1", gpu.supportsAv1)
                put("ortProviders", JSONArray(gpu.ortProviders))
                put("hardwareEncoders", JSONArray(gpu.hardwareEncoders))
            }
        }

        val jobJson = JSONObject().apply {
            if (lastJob != null) {
                put("phase", lastJob.phase)
                put("framesDone", lastJob.framesDone)
                put("framesTotal", lastJob.framesTotal)
                put("fps", lastJob.fps.toDouble())
                put("error", lastJob.error)
                put("cancelled", lastJob.cancelled)
                put("bottleneck", lastJob.stageTimes.bottleneck)
            }
        }

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun writeEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            writeEntry("system.json", systemJson.toString(2))
            writeEntry("gpu.json", gpuJson.toString(2))
            writeEntry("job.json", jobJson.toString(2))
            writeEntry("app.log", logs.joinToString("\n"))
        }

        log("diagnostics", "Exported ${outFile.name}")
        return outFile
    }
}
