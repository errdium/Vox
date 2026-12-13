package com.example.data.tts

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest

data class PiperConfigMetadata(
    val sampleRate: Int,
    val numSpeakers: Int,
    val languageEnglish: String,
    val espeakVoice: String,
    val noiseScale: Float,
    val lengthScale: Float,
    val noiseW: Float
)

/**
 * Prepares official rhasspy/piper-voices files for Sherpa-ONNX OfflineTts:
 * 1. Validates JSON & extracts phoneme_id_map into tokens.txt
 * 2. Ensures required Sherpa-ONNX metadata_props exist in the .onnx protobuf
 * 3. Extracts espeak-ng-data.tar.bz2 safely (with Tar Slip validation)
 * 4. Verifies integrity and computes SHA-256 checksum
 */
object PiperModelPreparer {

    private val json = Json { ignoreUnknownKeys = true }

    fun parseAndWriteTokens(jsonFile: File, tokensOutFile: File): PiperConfigMetadata {
        val raw = jsonFile.readText(Charsets.UTF_8)
        val root = json.parseToJsonElement(raw).jsonObject

        val phonemeMap = root["phoneme_id_map"]?.jsonObject
            ?: throw IllegalStateException("Invalid Piper config: missing phoneme_id_map")

        if (phonemeMap.isEmpty()) {
            throw IllegalStateException("Invalid Piper config: phoneme_id_map is empty")
        }

        val sb = StringBuilder()
        for ((symbol, idElement) in phonemeMap) {
            if (symbol.isEmpty() || symbol.contains('\n') || symbol.contains('\r')) {
                continue
            }
            val id = idElement.jsonArray.firstOrNull()?.jsonPrimitive?.intOrNull
                ?: throw IllegalStateException("Invalid phoneme id entry for symbol '$symbol'")
            sb.append(symbol).append(' ').append(id).append('\n')
        }
        tokensOutFile.writeText(sb.toString(), Charsets.UTF_8)

        val audioObj = root["audio"]?.jsonObject
        val rawSampleRate = audioObj?.get("sample_rate")?.jsonPrimitive?.intOrNull ?: 22050
        val sampleRate = if (rawSampleRate in 8000..192000) rawSampleRate else 22050
        val numSpeakers = (root["num_speakers"]?.jsonPrimitive?.intOrNull ?: 1).coerceAtLeast(1)
        val languageEnglish = root["language"]?.jsonObject
            ?.get("name_english")?.jsonPrimitive?.content ?: "English"
        val espeakVoice = root["espeak"]?.jsonObject
            ?.get("voice")?.jsonPrimitive?.content ?: "en-us"
        val infObj = root["inference"]?.jsonObject
        val noiseScale = infObj?.get("noise_scale")?.jsonPrimitive?.floatOrNull ?: 0.667f
        val lengthScale = infObj?.get("length_scale")?.jsonPrimitive?.floatOrNull ?: 1.0f
        val noiseW = infObj?.get("noise_w")?.jsonPrimitive?.floatOrNull ?: 0.8f

        return PiperConfigMetadata(
            sampleRate = sampleRate,
            numSpeakers = numSpeakers,
            languageEnglish = languageEnglish,
            espeakVoice = espeakVoice,
            noiseScale = noiseScale,
            lengthScale = lengthScale,
            noiseW = noiseW
        )
    }

    /**
     * Checks if the ONNX file already has Sherpa-ONNX Piper metadata_props.
     * If absent (standard rhasspy/piper-voices checkpoint), appends valid Protobuf field 14
     * (ModelProto.metadata_props) entries without touching any tensor weights or graph nodes.
     */
    fun ensureSherpaPiperMetadata(onnxFile: File, meta: PiperConfigMetadata) {
        if (!onnxFile.exists() || onnxFile.length() < 1024L) {
            throw IllegalStateException("ONNX model file is missing or corrupted.")
        }
        if (hasCommentPiperMetadata(onnxFile)) {
            return
        }

        val props = listOf(
            "model_type" to "vits",
            "comment" to "piper",
            "language" to meta.languageEnglish,
            "voice" to meta.espeakVoice,
            "has_espeak" to "1",
            "n_speakers" to meta.numSpeakers.toString(),
            "sample_rate" to meta.sampleRate.toString()
        )

        val encodedBytes = encodeMetadataProps(props)
        FileOutputStream(onnxFile, true).use { fos ->
            fos.write(encodedBytes)
            fos.flush()
        }
    }

    private fun hasCommentPiperMetadata(onnxFile: File): Boolean {
        val tailSize = minOf(onnxFile.length(), 16_384L).toInt()
        val buf = ByteArray(tailSize)
        java.io.RandomAccessFile(onnxFile, "r").use { raf ->
            raf.seek(onnxFile.length() - tailSize)
            raf.readFully(buf)
        }
        val tailText = String(buf, Charsets.ISO_8859_1)
        return tailText.contains("model_type") &&
            tailText.contains("comment") &&
            tailText.contains("piper") &&
            tailText.contains("has_espeak") &&
            tailText.contains("sample_rate")
    }

    private fun encodeMetadataProps(entries: List<Pair<String, String>>): ByteArray {
        val out = ByteArrayOutputStream()
        for ((key, value) in entries) {
            val entryBytes = ByteArrayOutputStream().apply {
                val keyBytes = key.toByteArray(Charsets.UTF_8)
                write(0x0A) // field 1, length-delimited
                writeVarint(this, keyBytes.size)
                write(keyBytes)

                val valBytes = value.toByteArray(Charsets.UTF_8)
                write(0x12) // field 2, length-delimited
                writeVarint(this, valBytes.size)
                write(valBytes)
            }.toByteArray()

            out.write(0x72) // field 14 (metadata_props), length-delimited: (14 << 3) | 2 = 114 = 0x72
            writeVarint(out, entryBytes.size)
            out.write(entryBytes)
        }
        return out.toByteArray()
    }

    private fun writeVarint(out: ByteArrayOutputStream, value: Int) {
        var v = value
        while (v and 0x7F.inv() != 0) {
            out.write((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        out.write(v and 0x7F)
    }

    fun extractTarBz2Safely(archiveFile: File, targetParentDir: File) {
        if (!targetParentDir.exists()) {
            targetParentDir.mkdirs()
        }
        val canonicalRoot = targetParentDir.canonicalPath + File.separator
        BufferedInputStream(FileInputStream(archiveFile)).use { fi ->
            BZip2CompressorInputStream(fi).use { bi ->
                TarArchiveInputStream(bi).use { tarIn ->
                    var entry = tarIn.nextEntry
                    val buffer = ByteArray(8192)
                    while (entry != null) {
                        val outFile = File(targetParentDir, entry.name)
                        val canonicalOut = outFile.canonicalPath
                        if (!canonicalOut.startsWith(canonicalRoot) && canonicalOut != targetParentDir.canonicalPath) {
                            throw SecurityException("Blocked unsafe tar entry path: ${entry.name}")
                        }
                        if (entry.isDirectory) {
                            if (!outFile.exists()) outFile.mkdirs()
                        } else {
                            outFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
                            FileOutputStream(outFile).use { fos ->
                                while (true) {
                                    val read = tarIn.read(buffer)
                                    if (read == -1) break
                                    fos.write(buffer, 0, read)
                                }
                            }
                        }
                        entry = tarIn.nextEntry
                    }
                }
            }
        }
    }

    fun isEspeakDataValid(espeakDir: File, expectedDictFile: String? = null): Boolean {
        if (!espeakDir.exists() || !espeakDir.isDirectory) return false
        val requiredCore = listOf("phontab", "phonindex", "phondata", "intonations")
        if (requiredCore.any { !File(espeakDir, it).exists() }) return false
        if (expectedDictFile != null && !File(espeakDir, expectedDictFile).exists()) return false
        return true
    }

    fun computeCombinedSha256(vararg files: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16_384)
        for (file in files) {
            FileInputStream(file).use { fis ->
                while (true) {
                    val read = fis.read(buffer)
                    if (read == -1) break
                    digest.update(buffer, 0, read)
                }
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
