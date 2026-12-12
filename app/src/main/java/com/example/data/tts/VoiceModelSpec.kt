package com.example.data.tts

enum class VoiceModelId(
    val id: String,
    val displayName: String,
    val languageLabel: String,
    val languageCode: String,
    val onnxUrl: String,
    val jsonUrl: String,
    val onnxFileName: String,
    val jsonFileName: String,
    val expectedDictFile: String,
    val defaultNoiseScale: Float,
    val defaultNoiseW: Float,
    val defaultLengthScale: Float,
    val approxSizeLabel: String
) {
    RU_IRINA(
        id = "ru_RU-irina-medium",
        displayName = "Irina (Medium)",
        languageLabel = "Русский",
        languageCode = "ru",
        onnxUrl = "https://huggingface.co/rhasspy/piper-voices/resolve/main/ru/ru_RU/irina/medium/ru_RU-irina-medium.onnx",
        jsonUrl = "https://huggingface.co/rhasspy/piper-voices/resolve/main/ru/ru_RU/irina/medium/ru_RU-irina-medium.onnx.json",
        onnxFileName = "ru_RU-irina-medium.onnx",
        jsonFileName = "ru_RU-irina-medium.onnx.json",
        expectedDictFile = "ru_dict",
        defaultNoiseScale = 0.5f,
        defaultNoiseW = 0.333f,
        defaultLengthScale = 1.0f,
        approxSizeLabel = "~64 MB"
    ),
    EN_LESSAC(
        id = "en_US-lessac-medium",
        displayName = "Lessac (Medium)",
        languageLabel = "English (US)",
        languageCode = "en-us",
        onnxUrl = "https://huggingface.co/rhasspy/piper-voices/resolve/main/en/en_US/lessac/medium/en_US-lessac-medium.onnx",
        jsonUrl = "https://huggingface.co/rhasspy/piper-voices/resolve/main/en/en_US/lessac/medium/en_US-lessac-medium.onnx.json",
        onnxFileName = "en_US-lessac-medium.onnx",
        jsonFileName = "en_US-lessac-medium.onnx.json",
        expectedDictFile = "en_dict",
        defaultNoiseScale = 0.667f,
        defaultNoiseW = 0.8f,
        defaultLengthScale = 1.0f,
        approxSizeLabel = "~63 MB"
    );

    companion object {
        const val ESPEAK_DATA_URL =
            "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/espeak-ng-data.tar.bz2"

        fun fromId(id: String): VoiceModelId? = entries.firstOrNull { it.id == id }
    }
}

enum class VoiceModelStatus {
    NOT_DOWNLOADED,
    DOWNLOADING,
    INSTALLED,
    ERROR
}

data class VoiceModelState(
    val spec: VoiceModelId,
    val status: VoiceModelStatus = VoiceModelStatus.NOT_DOWNLOADED,
    val progressPercent: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val statusDetail: String? = null,
    val errorMessage: String? = null
)
