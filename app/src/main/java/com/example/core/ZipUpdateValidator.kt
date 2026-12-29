package com.example.core

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.ZipUpdateValidation
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Safe ZIP update inspector.
 * Strictly prohibits arbitrary code execution, ZIP Slip path traversal,
 * and decompression bombs. Validates manifest structure only.
 */
object ZipUpdateValidator {

    private const val MAX_ENTRIES = 250
    private const val MAX_MANIFEST_BYTES = 128 * 1024 // 128 KB
    private const val MAX_TOTAL_BYTES = 120L * 1024L * 1024L // 120 MB inspection cap
    private val DANGEROUS_EXTENSIONS = listOf(".dex", ".so", ".jar", ".sh", ".bat", ".exe", ".js")

    fun validate(context: Context, uri: Uri): ZipUpdateValidation {
        val fileName = resolveFileName(context, uri) ?: "pacote.zip"
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                validateStream(fileName, stream)
            } ?: ZipUpdateValidation(
                fileName = fileName,
                isValid = false,
                message = "Não foi possível abrir o arquivo selecionado."
            )
        } catch (e: Exception) {
            ZipUpdateValidation(
                fileName = fileName,
                isValid = false,
                message = "Falha ao ler arquivo ZIP: ${e.localizedMessage ?: "formato inválido"}."
            )
        }
    }

    fun validateStream(fileName: String, inputStream: InputStream): ZipUpdateValidation {
        var entryCount = 0
        var totalBytes = 0L
        var manifestJson: String? = null
        var containsApk = false
        val flagged = mutableListOf<String>()
        var hasTraversal = false

        ZipInputStream(inputStream.buffered()).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                entryCount++
                if (entryCount > MAX_ENTRIES) {
                    return ZipUpdateValidation(
                        fileName = fileName,
                        isValid = false,
                        entryCount = entryCount,
                        message = "Pacote rejeitado: excede o limite de segurança de $MAX_ENTRIES arquivos."
                    )
                }

                val name = entry.name.replace('\\', '/')
                if (name.startsWith("/") || name.contains("../") || name == "..") {
                    hasTraversal = true
                    flagged.add("$name (caminho inseguro)")
                }

                val lower = name.lowercase()
                if (lower.endsWith(".apk")) {
                    containsApk = true
                }
                if (DANGEROUS_EXTENSIONS.any { lower.endsWith(it) }) {
                    flagged.add("$name (código executável/script ignorado)")
                }

                val isManifest = !entry.isDirectory && (
                    lower == "manifest.json" ||
                        lower == "kitsune_manifest.json" ||
                        lower.endsWith("/kitsune_manifest.json") ||
                        lower.endsWith("/manifest.json")
                    )

                if (isManifest && manifestJson == null) {
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(2048)
                    var readTotal = 0
                    while (true) {
                        val read = zis.read(buf)
                        if (read <= 0) break
                        readTotal += read
                        if (readTotal > MAX_MANIFEST_BYTES) {
                            return ZipUpdateValidation(
                                fileName = fileName,
                                isValid = false,
                                message = "Manifesto muito grande (> 128 KB). Pacote rejeitado."
                            )
                        }
                        out.write(buf, 0, read)
                    }
                    manifestJson = out.toString(Charsets.UTF_8.name())
                    totalBytes += readTotal
                } else {
                    if (entry.size > 0) {
                        totalBytes += entry.size
                    }
                }

                if (totalBytes > MAX_TOTAL_BYTES) {
                    return ZipUpdateValidation(
                        fileName = fileName,
                        isValid = false,
                        entryCount = entryCount,
                        totalUncompressedBytes = totalBytes,
                        message = "Pacote rejeitado: tamanho descompactado acima do limite de segurança."
                    )
                }
                zis.closeEntry()
            }
        }

        if (entryCount == 0) {
            return ZipUpdateValidation(
                fileName = fileName,
                isValid = false,
                message = "Arquivo ZIP vazio ou corrompido."
            )
        }

        if (hasTraversal) {
            return ZipUpdateValidation(
                fileName = fileName,
                isValid = false,
                entryCount = entryCount,
                flaggedEntries = flagged,
                message = "Pacote rejeitado: contém caminhos de diretório inválidos (ZIP Slip)."
            )
        }

        if (manifestJson == null) {
            return ZipUpdateValidation(
                fileName = fileName,
                isValid = false,
                entryCount = entryCount,
                totalUncompressedBytes = totalBytes,
                flaggedEntries = flagged,
                containsApk = containsApk,
                message = "Manifesto não encontrado (esperado manifest.json ou kitsune_manifest.json). Nenhum arquivo foi aplicado."
            )
        }

        return try {
            val json = JSONObject(manifestJson!!)
            val versionName = json.optString("versionName").ifBlank { json.optString("version") }
            val versionCode = json.optInt("versionCode", -1).takeIf { it > 0 }
            val notes = json.optString("releaseNotes").ifBlank { json.optString("notes") }
            val appId = json.optString("appId").ifBlank { json.optString("packageName") }

            if (versionName.isBlank()) {
                return ZipUpdateValidation(
                    fileName = fileName,
                    isValid = false,
                    entryCount = entryCount,
                    flaggedEntries = flagged,
                    message = "Manifesto inválido: campo versionName ausente."
                )
            }

            if (appId.isNotBlank() && !appId.contains("kitsune", ignoreCase = true)) {
                return ZipUpdateValidation(
                    fileName = fileName,
                    isValid = false,
                    versionName = versionName,
                    versionCode = versionCode,
                    entryCount = entryCount,
                    flaggedEntries = flagged,
                    message = "Manifesto rejeitado: pacote destino ($appId) não corresponde ao Kitsune XR."
                )
            }

            val warningSuffix = buildString {
                if (flagged.isNotEmpty()) {
                    append(" Aviso: ${flagged.size} arquivo(s) executável(is) bloqueado(s) e não executado(s).")
                }
                if (containsApk) {
                    append(" Este pacote contém APK: utilize o instalador oficial do Android manualmente com sua confirmação.")
                }
            }

            ZipUpdateValidation(
                fileName = fileName,
                isValid = flagged.isEmpty(),
                versionName = versionName,
                versionCode = versionCode,
                releaseNotes = notes.ifBlank { "Sem notas de versão informadas." },
                entryCount = entryCount,
                totalUncompressedBytes = totalBytes,
                flaggedEntries = flagged,
                containsApk = containsApk,
                message = if (flagged.isEmpty()) {
                    "Manifesto validado com segurança.$warningSuffix"
                } else {
                    "Validação concluída com alertas de segurança.$warningSuffix"
                }
            )
        } catch (e: Exception) {
            ZipUpdateValidation(
                fileName = fileName,
                isValid = false,
                entryCount = entryCount,
                flaggedEntries = flagged,
                message = "Erro ao interpretar manifest.json: JSON inválido."
            )
        }
    }

    private fun resolveFileName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }
}
