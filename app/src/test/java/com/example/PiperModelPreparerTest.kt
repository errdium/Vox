package com.example

import com.example.data.tts.PiperModelPreparer
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

class PiperModelPreparerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `parseAndWriteTokens extracts Irina and Lessac config fields and writes tokens_txt`() {
        val jsonFile = tempFolder.newFile("ru_RU-irina-medium.onnx.json")
        jsonFile.writeText(
            """
            {
              "audio": { "sample_rate": 22050, "quality": "medium" },
              "espeak": { "voice": "ru" },
              "inference": { "noise_scale": 0.5, "length_scale": 1.0, "noise_w": 0.333 },
              "phoneme_id_map": {
                "_": [0],
                "^": [1],
                "$": [2],
                " ": [3],
                "а": [19]
              },
              "num_speakers": 1,
              "language": { "code": "ru_RU", "name_english": "Russian" }
            }
            """.trimIndent(),
            Charsets.UTF_8
        )
        val tokensOut = File(tempFolder.root, "tokens.txt")

        val meta = PiperModelPreparer.parseAndWriteTokens(jsonFile, tokensOut)

        assertEquals(22050, meta.sampleRate)
        assertEquals(1, meta.numSpeakers)
        assertEquals("Russian", meta.languageEnglish)
        assertEquals("ru", meta.espeakVoice)
        assertEquals(0.5f, meta.noiseScale, 0.001f)
        assertEquals(1.0f, meta.lengthScale, 0.001f)
        assertEquals(0.333f, meta.noiseW, 0.001f)

        val lines = tokensOut.readLines(Charsets.UTF_8)
        assertTrue(lines.contains("_ 0"))
        assertTrue(lines.contains("  3"))
        assertTrue(lines.contains("а 19"))
    }

    @Test
    fun `ensureSherpaPiperMetadata appends metadata_props once and is idempotent`() {
        val onnxFile = tempFolder.newFile("model.onnx")
        onnxFile.writeBytes(ByteArray(2048) { 0x42 })
        val meta = com.example.data.tts.PiperConfigMetadata(
            sampleRate = 22050,
            numSpeakers = 1,
            languageEnglish = "English",
            espeakVoice = "en-us",
            noiseScale = 0.667f,
            lengthScale = 1.0f,
            noiseW = 0.8f
        )

        PiperModelPreparer.ensureSherpaPiperMetadata(onnxFile, meta)
        val sizeAfterFirst = onnxFile.length()
        assertTrue(sizeAfterFirst > 2048L)
        val content = String(onnxFile.readBytes(), Charsets.ISO_8859_1)
        assertTrue(content.contains("comment"))
        assertTrue(content.contains("piper"))
        assertTrue(content.contains("sample_rate"))
        assertTrue(content.contains("22050"))

        PiperModelPreparer.ensureSherpaPiperMetadata(onnxFile, meta)
        assertEquals(sizeAfterFirst, onnxFile.length())
    }

    @Test
    fun `extractTarBz2Safely extracts valid espeak-ng-data and validates required files`() {
        val archive = tempFolder.newFile("espeak-ng-data.tar.bz2")
        val targetRoot = tempFolder.newFolder("tts_models")

        FileOutputStream(archive).use { fos ->
            BZip2CompressorOutputStream(fos).use { bzos ->
                TarArchiveOutputStream(bzos).use { tos ->
                    val required = listOf(
                        "espeak-ng-data/phontab",
                        "espeak-ng-data/phonindex",
                        "espeak-ng-data/phondata",
                        "espeak-ng-data/intonations",
                        "espeak-ng-data/ru_dict",
                        "espeak-ng-data/en_dict"
                    )
                    for (path in required) {
                        val bytes = "ok".toByteArray()
                        val entry = TarArchiveEntry(path)
                        entry.size = bytes.size.toLong()
                        tos.putArchiveEntry(entry)
                        tos.write(bytes)
                        tos.closeArchiveEntry()
                    }
                }
            }
        }

        PiperModelPreparer.extractTarBz2Safely(archive, targetRoot)
        val espeakDir = File(targetRoot, "espeak-ng-data")
        assertTrue(PiperModelPreparer.isEspeakDataValid(espeakDir, "ru_dict"))
        assertTrue(PiperModelPreparer.isEspeakDataValid(espeakDir, "en_dict"))
        assertFalse(PiperModelPreparer.isEspeakDataValid(espeakDir, "fr_dict"))
    }

    @Test(expected = SecurityException::class)
    fun `extractTarBz2Safely blocks path traversal tar slip entries`() {
        val archive = tempFolder.newFile("evil.tar.bz2")
        val targetRoot = tempFolder.newFolder("extract_safe")

        FileOutputStream(archive).use { fos ->
            BZip2CompressorOutputStream(fos).use { bzos ->
                TarArchiveOutputStream(bzos).use { tos ->
                    val bytes = "evil".toByteArray()
                    val entry = TarArchiveEntry("../../outside_evil.txt")
                    entry.size = bytes.size.toLong()
                    tos.putArchiveEntry(entry)
                    tos.write(bytes)
                    tos.closeArchiveEntry()
                }
            }
        }

        PiperModelPreparer.extractTarBz2Safely(archive, targetRoot)
    }

    @Test
    fun `computeCombinedSha256 is deterministic and detects modifications`() {
        val f1 = tempFolder.newFile("a.bin").apply { writeText("hello") }
        val f2 = tempFolder.newFile("b.bin").apply { writeText("world") }
        val h1 = PiperModelPreparer.computeCombinedSha256(f1, f2)
        val h2 = PiperModelPreparer.computeCombinedSha256(f1, f2)
        assertEquals(64, h1.length)
        assertEquals(h1, h2)

        f2.writeText("world!")
        val h3 = PiperModelPreparer.computeCombinedSha256(f1, f2)
        assertFalse(h1 == h3)
    }
}
