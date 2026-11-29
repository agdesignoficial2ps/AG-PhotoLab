package com.agdesign.agphotolab

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * Provider routing for AG-PhotoLab's hybrid AI.
 *
 * The Android app never stores vendor API keys. Cloud requests go to an AG-controlled
 * HTTPS backend, which owns provider credentials, billing, moderation and model routing.
 */
internal enum class AiProviderMode { LOCAL_FIRST, CLOUD_ONLY }

internal data class AiProviderAvailability(
    val localPersonSegmentation: Boolean,
    val cloudBackendConfigured: Boolean
)

internal object AiEngineRouter {
    private val localEffects = setOf("Remover fundo", "Desfoque de fundo", "Trocar fundo", "Redução de ruído", "Nitidez inteligente", "Color grade inteligente", "Luz de estúdio")

    fun availability(): AiProviderAvailability = AiProviderAvailability(
        localPersonSegmentation = true,
        cloudBackendConfigured = BuildConfig.AI_BACKEND_URL.isNotBlank()
    )

    suspend fun processPhoto(
        context: Context,
        source: Bitmap,
        effectName: String,
        strength: Float,
        mode: AiProviderMode = AiProviderMode.LOCAL_FIRST
    ): Bitmap {
        val canRunLocal = effectName in localEffects
        val cloudUrl = BuildConfig.AI_BACKEND_URL.trim()

        if (mode == AiProviderMode.LOCAL_FIRST && canRunLocal) {
            return applyLocalAiPhotoEffect(context, source, effectName, strength)
        }

        if (cloudUrl.isNotBlank()) {
            return HttpAiCloudGateway(cloudUrl).processPhoto(source, effectName, strength)
        }

        if (canRunLocal) {
            return applyLocalAiPhotoEffect(context, source, effectName, strength)
        }

        throw IllegalStateException(
            "Este efeito precisa da IA online. O servidor de IA ainda não foi conectado."
        )
    }
}

/**
 * Contract for the AG-PhotoLab cloud gateway.
 * POST {AG_AI_BACKEND_URL}/v1/edits as multipart/form-data:
 * - image: JPEG
 * - effect: effect identifier/name
 * - strength: decimal 0..1
 * The gateway returns the processed image bytes with an image MIME content type.
 *
 * The gateway is intentionally a separate service: provider API keys must never ship
 * inside an APK, Windows executable or iOS app.
 */
private class HttpAiCloudGateway(private val baseUrl: String) {
    suspend fun processPhoto(source: Bitmap, effectName: String, strength: Float): Bitmap =
        withContext(Dispatchers.IO) {
            require(baseUrl.startsWith("https://", ignoreCase = true)) {
                "O servidor de IA precisa usar HTTPS."
            }
            val boundary = "AGPhotoLab-${UUID.randomUUID()}"
            val jpeg = ByteArrayOutputStream().use { stream ->
                check(source.compress(Bitmap.CompressFormat.JPEG, 94, stream)) {
                    "Não foi possível preparar a foto para a IA online."
                }
                stream.toByteArray()
            }
            val connection = (URL(baseUrl.trimEnd('/') + "/v1/edits").openConnection() as HttpURLConnection)
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 20_000
                connection.readTimeout = 180_000
                connection.doOutput = true
                connection.setRequestProperty("Accept", "image/*")
                connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                connection.outputStream.use { out ->
                    fun field(name: String, value: String) {
                        out.write("--$boundary\r\n".toByteArray())
                        out.write("Content-Disposition: form-data; name=\"$name\"\r\n\r\n".toByteArray())
                        out.write(value.toByteArray(Charsets.UTF_8))
                        out.write("\r\n".toByteArray())
                    }
                    field("effect", effectName)
                    field("strength", strength.coerceIn(0f, 1f).toString())
                    out.write("--$boundary\r\n".toByteArray())
                    out.write("Content-Disposition: form-data; name=\"image\"; filename=\"photo.jpg\"\r\n".toByteArray())
                    out.write("Content-Type: image/jpeg\r\n\r\n".toByteArray())
                    out.write(jpeg)
                    out.write("\r\n--$boundary--\r\n".toByteArray())
                }
                val status = connection.responseCode
                if (status !in 200..299) {
                    val message = runCatching {
                        connection.errorStream?.bufferedReader()?.use { it.readText() }
                    }.getOrNull().orEmpty().take(300)
                    throw IllegalStateException("Servidor de IA respondeu HTTP $status. $message")
                }
                val contentType = connection.contentType.orEmpty()
                check(contentType.startsWith("image/")) {
                    "O servidor respondeu, mas não retornou uma imagem processada."
                }
                val bytes = connection.inputStream.use { it.readBytes() }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: throw IllegalStateException("A imagem devolvida pela IA não pôde ser aberta.")
            } finally {
                connection.disconnect()
            }
        }
}
