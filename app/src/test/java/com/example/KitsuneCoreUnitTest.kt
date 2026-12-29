package com.example

import com.example.core.ZipUpdateValidator
import com.example.jarvis.JarvisAction
import com.example.jarvis.JarvisRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KitsuneCoreUnitTest {

    private fun buildZipBytes(entries: List<Pair<String, String>>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            for ((name, content) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return out.toByteArray()
    }

    @Test
    fun jarvisMatchesLocalCommandsAccurately() {
        val repo = JarvisRepository()

        val vr = repo.matchLocalCommand("abrir VR box", "RAM 1000/4000 MB", "Bateria 80%")
        assertNotNull(vr)
        assertEquals(JarvisAction.OpenDestination("vr_box"), vr?.action)

        val combat = repo.matchLocalCommand("ativar modo combate", "RAM 1000/4000 MB", "Bateria 80%")
        assertNotNull(combat)
        assertEquals(JarvisAction.OpenDestination("combat"), combat?.action)

        val torchOn = repo.matchLocalCommand("ligar lanterna", "RAM 1000/4000 MB", "Bateria 80%")
        assertEquals(JarvisAction.ToggleTorch(true), torchOn?.action)

        val openApp = repo.matchLocalCommand("abrir YouTube", "RAM 1000/4000 MB", "Bateria 80%")
        assertEquals(JarvisAction.OpenInstalledApp("youtube"), openApp?.action)

        // Open-ended question must return null so Gemini handles it
        val openEnded = repo.matchLocalCommand("Qual a distância da Terra até a Lua?", "RAM 1000/4000 MB", "Bateria 80%")
        assertNull(openEnded)
    }

    @Test
    fun zipValidatorAcceptsValidManifest() {
        val zip = buildZipBytes(
            listOf(
                "manifest.json" to """{"appId":"com.aistudio.kitsunexr.kxr9m2","versionName":"1.1.0","versionCode":2,"releaseNotes":"Otimizações."}"""
            )
        )
        val result = ZipUpdateValidator.validateStream("update.zip", ByteArrayInputStream(zip))
        assertTrue(result.isValid)
        assertEquals("1.1.0", result.versionName)
        assertEquals(2, result.versionCode)
        assertTrue(result.flaggedEntries.isEmpty())
    }

    @Test
    fun zipValidatorRejectsZipSlipTraversal() {
        val zip = buildZipBytes(
            listOf(
                "../evil/manifest.json" to """{"versionName":"9.9.9"}"""
            )
        )
        val result = ZipUpdateValidator.validateStream("bad.zip", ByteArrayInputStream(zip))
        assertFalse(result.isValid)
        assertTrue(result.message.contains("ZIP Slip"))
    }

    @Test
    fun zipValidatorFlagsDangerousScriptsAndRejectsMissingManifest() {
        val zipWithScript = buildZipBytes(
            listOf(
                "manifest.json" to """{"versionName":"1.2.0"}""",
                "payload.sh" to "echo hack"
            )
        )
        val scriptRes = ZipUpdateValidator.validateStream("script.zip", ByteArrayInputStream(zipWithScript))
        assertFalse(scriptRes.isValid)
        assertTrue(scriptRes.flaggedEntries.isNotEmpty())

        val noManifest = buildZipBytes(listOf("readme.txt" to "hello"))
        val missingRes = ZipUpdateValidator.validateStream("nomanifest.zip", ByteArrayInputStream(noManifest))
        assertFalse(missingRes.isValid)
        assertTrue(missingRes.message.contains("Manifesto não encontrado"))
    }
}
