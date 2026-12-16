package com.mexxz.enhancer

import com.mexxz.enhancer.core.billing.BillingEntitlementLogic
import com.mexxz.enhancer.core.billing.EntitlementState
import com.mexxz.enhancer.core.billing.EntitlementStore
import com.mexxz.enhancer.core.billing.SubscriptionPlanId
import com.mexxz.enhancer.core.data.UndoRedoManager
import com.mexxz.enhancer.core.gl.LutCubeParser
import com.mexxz.enhancer.core.network.ZipBundleValidator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class StudioCoreTests {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun lutCubeParser_parsesSmallCubeInto512x512Texture() {
        val sb = StringBuilder()
        sb.appendLine("# Test 2x2x2 LUT")
        sb.appendLine("TITLE \"Identity Test\"")
        sb.appendLine("LUT_3D_SIZE 2")
        for (b in 0..1) {
            for (g in 0..1) {
                for (r in 0..1) {
                    sb.appendLine("$r.0 $g.0 $b.0")
                }
            }
        }
        val parsed = LutCubeParser.parse(sb.toString())
        assertEquals("Identity Test", parsed.title)
        assertEquals(2, parsed.size)
        assertEquals(512, parsed.textureWidth)
        assertEquals(512, parsed.textureHeight)
        assertEquals(512 * 512, parsed.pixelsArgb.size)
        // Top-left pixel (0,0,0) should be black (0xFF000000)
        assertEquals(0xFF000000.toInt(), parsed.pixelsArgb[0])
        // Last blue tile last pixel (1,1,1) should be white (0xFFFFFFFF)
        val tileX = (63 % 8) * 64 + 63
        val tileY = (63 / 8) * 64 + 63
        assertEquals(0xFFFFFFFF.toInt(), parsed.pixelsArgb[tileY * 512 + tileX])
    }

    @Test
    fun zipBundleValidator_verifiesSha256AndBlocksZipSlip() {
        val zipFile = tempFolder.newFile("bundle.zip")
        ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write("{\"id\":\"test_lut\"}".toByteArray())
            zos.closeEntry()
        }
        val sha = ZipBundleValidator.sha256Hex(zipFile)
        assertTrue(ZipBundleValidator.verifyChecksum(zipFile, sha))
        assertFalse(ZipBundleValidator.verifyChecksum(zipFile, "0000deadbeef"))

        val outDir = tempFolder.newFolder("extracted")
        val extracted = ZipBundleValidator.extractSafeZip(zipFile, outDir)
        assertEquals(1, extracted.size)
        assertTrue(File(outDir, "manifest.json").exists())

        // Zip-slip traversal attempt must throw SecurityException
        val evilZip = tempFolder.newFile("evil.zip")
        ZipOutputStream(FileOutputStream(evilZip)).use { zos ->
            zos.putNextEntry(ZipEntry("../../evil.txt"))
            zos.write("pwn".toByteArray())
            zos.closeEntry()
        }
        var blocked = false
        try {
            ZipBundleValidator.extractSafeZip(evilZip, tempFolder.newFolder("safe"))
        } catch (_: SecurityException) {
            blocked = true
        }
        assertTrue(blocked)
    }

    @Test
    fun undoRedoManager_tracksAndRevertsSnapshots() {
        val mgr = UndoRedoManager("s0", maxHistory = 3)
        mgr.push("s1")
        mgr.push("s2")
        mgr.push("s3")
        assertTrue(mgr.canUndo)
        assertFalse(mgr.canRedo)
        assertEquals("s2", mgr.undo())
        assertEquals("s1", mgr.undo())
        assertTrue(mgr.canRedo)
        assertEquals("s2", mgr.redo())
        mgr.push("s4")
        assertFalse(mgr.canRedo)
        assertEquals("s4", mgr.current)
    }

    @Test
    fun billingEntitlement_grantsAndRevokesProState() = runTest {
        val memStore = object : EntitlementStore {
            private var st = EntitlementState()
            override fun load(): EntitlementState = st
            override fun save(state: EntitlementState) { st = state }
            override fun clear() { st = EntitlementState() }
        }
        val logic = BillingEntitlementLogic(memStore)
        assertFalse(logic.readState().isPro)

        val active = logic.grantVerifiedPurchase(SubscriptionPlanId.YEARLY.productId, "tok_abc_123")
        assertTrue(active.isPro)
        assertEquals(SubscriptionPlanId.YEARLY.productId, active.activeProductId)
        assertNotNull(logic.readState().purchaseToken)

        val revoked = logic.revokeIfNoPurchasesFound()
        assertFalse(revoked.isPro)
    }
}
