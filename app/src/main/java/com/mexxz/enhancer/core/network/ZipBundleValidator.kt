package com.mexxz.enhancer.core.network

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * SHA-256 verification, zip-slip safe extraction, and LRU disk cache cleanup
 * for dynamically delivered effect bundles (<effect_id>.zip).
 */
object ZipBundleValidator {

    fun sha256Hex(file: File): String {
        FileInputStream(file).use { fis -> return sha256Hex(fis) }
    }

    fun sha256Hex(input: InputStream): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(16 * 1024)
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            md.update(buf, 0, read)
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun verifyChecksum(file: File, expectedSha256Hex: String): Boolean {
        val expected = expectedSha256Hex.trim().lowercase()
        if (expected.isEmpty()) return false
        return sha256Hex(file).lowercase() == expected
    }

    /**
     * Extracts a zip bundle strictly inside [destDir], rejecting any zip-slip traversal paths.
     */
    fun extractSafeZip(zipFile: File, destDir: File): List<File> {
        destDir.mkdirs()
        val destCanonical = destDir.canonicalFile
        val extracted = mutableListOf<File>()

        ZipInputStream(FileInputStream(zipFile).buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val outFile = File(destDir, entry.name)
                val outCanonical = outFile.canonicalFile
                val basePath = destCanonical.path + File.separator
                if (!outCanonical.path.startsWith(basePath) && outCanonical.path != destCanonical.path) {
                    throw SecurityException("Blocked zip-slip entry: ${entry.name}")
                }
                if (entry.isDirectory) {
                    outCanonical.mkdirs()
                } else {
                    outCanonical.parentFile?.mkdirs()
                    FileOutputStream(outCanonical).use { fos ->
                        zis.copyTo(fos, 8192)
                    }
                    extracted += outCanonical
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return extracted
    }

    /**
     * Enforces [maxBytes] across bundle subdirectories in [cacheRoot] by evicting oldest-modified first.
     */
    fun enforceDiskLimit(cacheRoot: File, maxBytes: Long): Long {
        if (!cacheRoot.exists()) return 0L
        val dirs = cacheRoot.listFiles()?.filter { it.isDirectory }?.toMutableList() ?: return 0L
        fun dirSize(d: File): Long = d.walkTopDown().filter { it.isFile }.sumOf { it.length() }

        var total = dirs.sumOf { dirSize(it) }
        if (total <= maxBytes) return total

        dirs.sortBy { it.lastModified() }
        for (dir in dirs) {
            if (total <= maxBytes) break
            val sz = dirSize(dir)
            dir.deleteRecursively()
            total -= sz
        }
        return total.coerceAtLeast(0L)
    }
}
