package com.smsnova.messenger.util

import android.content.Context
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import org.json.JSONObject
import com.smsnova.messenger.perf.InAppLog
import java.io.EOFException
import java.util.zip.GZIPInputStream
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.exp
import kotlin.math.sqrt

/** Reader for the compact GLM1/GZIP format emitted by the supplied Trainer. */
internal class LinearSpamModel private constructor(
    private val bias: Float,
    private val keys: Array<String>,
    private val idfs: FloatArray,
    private val weights: FloatArray,
    val threshold: Float,
    val vocabularySize: Int,
    val modelSizeBytes: Long,
    val sha256: String,
) {

    fun score(rawText: String, countAsProduction: Boolean = true): Float {
        val text = SpamTextNormalizer.normalize(rawText).lowercase()
        val features = SpamFeatureExtractor.count(text)
        var wordSquares = 0.0
        var charSquares = 0.0
        for ((key, count) in features) {
            val index = keys.binarySearch(key)
            if (index < 0) continue
            val value = count * idfs[index].toDouble()
            val isWord = key.startsWith("w:")
            if (isWord) wordSquares += value * value else charSquares += value * value
        }
        val wordNorm = sqrt(wordSquares)
        val charNorm = sqrt(charSquares)
        var logit = bias.toDouble()
        // Revisit feature keys to retain the exact IDF and corresponding learned weight.
        for ((key, count) in features) {
            val index = keys.binarySearch(key)
            if (index < 0) continue
            val rawValue = count * idfs[index].toDouble()
            val norm = if (key.startsWith("w:")) wordNorm else charNorm
            if (norm > 0.0) logit += (rawValue / norm) * weights[index].toDouble()
        }
        val probability = if (logit >= 0) 1.0 / (1.0 + exp(-logit)) else exp(logit) / (1.0 + exp(logit))
        val result = probability.toFloat().coerceIn(0f, 1f)
        SpamModelProvider.recordEvaluation(result, countAsProduction)
        return result
    }

    companion object {
        private const val MAGIC = 0x314D4C47
        private const val MAX_TERMS = 1_000_000
        @Volatile var lastLoadError: String? = null
            private set

        fun load(context: Context): LinearSpamModel? = try {
            val manifestBytes = context.assets.open("manifest-linear.json").use { it.readBytes() }
            val manifest = JSONObject(manifestBytes.toString(Charsets.UTF_8))
            require(manifest.optInt("normalizer", -1) == SpamTextNormalizer.VERSION) { "Spam normalizer version mismatch" }
            require(manifest.optInt("features", -1) == SpamFeatureExtractor.VERSION) { "Spam feature version mismatch" }
            require(manifest.optString("model") == "spam.lin") { "Unexpected spam model asset" }
            val modelBytes = context.assets.open("spam.lin").use { it.readBytes() }
            require(manifest.optLong("size", -1L) == modelBytes.size.toLong()) { "Spam model size mismatch" }
            val expectedSha = manifest.optString("sha256").lowercase()
            val actualSha = MessageDigest.getInstance("SHA-256").digest(modelBytes)
                .joinToString("") { "%02x".format(it.toInt() and 0xff) }
            require(expectedSha.isNotBlank() && expectedSha == actualSha) { "Spam model checksum mismatch" }
            val threshold = manifest.optJSONObject("metrics")?.optDouble("threshold", 0.85)?.toFloat() ?: 0.85f
            require(threshold in 0.5f..0.99f) { "Invalid spam threshold" }
            DataInputStream(BufferedInputStream(GZIPInputStream(ByteArrayInputStream(modelBytes)))).use { input ->
                val magic = input.readLittleInt()
                require(magic == MAGIC) { "Unsupported spam model format" }
                val featureVersion = input.readLittleInt()
                require(featureVersion == SpamFeatureExtractor.VERSION) { "Spam feature version mismatch" }
                val bias = input.readLittleFloat()
                val count = input.readLittleInt()
                require(count in 1..MAX_TERMS) { "Invalid spam vocabulary size" }
                val keys = Array(count) { "" }
                val idfs = FloatArray(count)
                val weights = FloatArray(count)
                repeat(count) { index ->
                    keys[index] = input.readDotNetString()
                    idfs[index] = input.readLittleFloat()
                    weights[index] = input.readLittleFloat()
                    if (index > 0) require(keys[index - 1] < keys[index]) { "Unsorted or duplicate spam vocabulary" }
                }
                lastLoadError = null
                LinearSpamModel(bias, keys, idfs, weights, threshold, count, modelBytes.size.toLong(), actualSha)
            }
        } catch (e: Exception) {
            lastLoadError = (e.message ?: e.javaClass.simpleName).take(240)
            InAppLog.log("Spam model unavailable; using rule-based fallback: ${e.message}")
            null // A missing/incompatible asset leaves the existing rule-based filter operational.
        }

        private fun DataInputStream.readLittleInt(): Int = Integer.reverseBytes(readInt())
        private fun DataInputStream.readLittleFloat(): Float = Float.fromBits(readLittleInt())

        private fun DataInputStream.readDotNetString(): String {
            var length = 0
            var shift = 0
            while (true) {
                if (shift >= 35) throw EOFException("Invalid 7-bit string length")
                val b = readUnsignedByte()
                length = length or ((b and 0x7f) shl shift)
                if ((b and 0x80) == 0) break
                shift += 7
            }
            require(length in 0..1_000_000) { "Invalid model term length" }
            val bytes = ByteArray(length)
            readFully(bytes)
            return bytes.toString(Charsets.UTF_8)
        }
    }
}

/** Runtime status and counters exposed by the in-app diagnostics screen. */
internal data class SpamModelDiagnosticSnapshot(
    val loadAttempted: Boolean,
    val loaded: Boolean,
    val error: String?,
    val threshold: Float?,
    val vocabularySize: Int?,
    val modelSizeBytes: Long?,
    val sha256: String?,
    val productionEvaluations: Long,
    val diagnosticEvaluations: Long,
    val lastScore: Float?,
)

/** Loads the optional model once per app process and tracks real model invocations. */
internal object SpamModelProvider {
    @Volatile private var attempted = false
    @Volatile private var cached: LinearSpamModel? = null
    private val productionEvaluationCount = AtomicLong(0)
    private val diagnosticEvaluationCount = AtomicLong(0)
    private val lastScore = AtomicReference<Float?>(null)

    fun get(context: Context): LinearSpamModel? {
        if (!attempted) synchronized(this) {
            if (!attempted) {
                cached = LinearSpamModel.load(context.applicationContext)
                attempted = true
                DebugLog.d("SpamModel", if (cached != null) "Model loaded successfully" else "Model unavailable; rule fallback active")
            }
        }
        return cached
    }

    fun recordEvaluation(score: Float, countAsProduction: Boolean) {
        if (countAsProduction) productionEvaluationCount.incrementAndGet()
        else diagnosticEvaluationCount.incrementAndGet()
        lastScore.set(score)
    }

    fun diagnostics(context: Context): SpamModelDiagnosticSnapshot {
        val model = get(context)
        return SpamModelDiagnosticSnapshot(
            loadAttempted = attempted,
            loaded = model != null,
            error = if (model == null) LinearSpamModel.lastLoadError ?: "Model asset not loaded" else null,
            threshold = model?.threshold,
            vocabularySize = model?.vocabularySize,
            modelSizeBytes = model?.modelSizeBytes,
            sha256 = model?.sha256,
            productionEvaluations = productionEvaluationCount.get(),
            diagnosticEvaluations = diagnosticEvaluationCount.get(),
            lastScore = lastScore.get(),
        )
    }
}
