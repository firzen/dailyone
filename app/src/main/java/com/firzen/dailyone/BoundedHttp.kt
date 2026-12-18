package com.firzen.dailyone

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.*
import java.io.IOException

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
internal suspend fun OkHttpClient.placeResponse(request: Request, failure: String? = null): Response =
    suspendCancellableCoroutine { continuation ->
        val call = newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWith(Result.failure(failure?.let { IOException(it) } ?: e))
            }
            override fun onResponse(call: Call, response: Response) { continuation.resume(response) { response.close() } }
        })
    }

internal fun Response.boundedBytes(limit: Long, empty: String, tooLarge: () -> Exception): ByteArray {
    val content = body ?: throw IOException(empty)
    if (content.contentLength() > limit) throw tooLarge()
    return content.source().use { source ->
        // Also bound chunked responses without a declared length.
        if (source.request(limit + 1)) throw tooLarge()
        source.readByteArray()
    }
}
