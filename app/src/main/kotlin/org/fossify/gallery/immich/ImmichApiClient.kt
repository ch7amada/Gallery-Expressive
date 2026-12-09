@file:Suppress("TooManyFunctions")

package org.fossify.gallery.immich

import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

private const val HTTP_BAD_REQUEST = 400
private const val HTTP_UNAUTHORIZED = 401
private const val HTTP_FORBIDDEN = 403
private const val HTTP_NOT_FOUND = 404
private const val HTTP_SERVER_ERROR_START = 500
private const val HTTP_SERVER_ERROR_END = 599
private const val CONNECT_TIMEOUT_SECONDS = 15L
private const val READ_TIMEOUT_SECONDS = 30L
private const val WRITE_TIMEOUT_SECONDS = 30L
private const val HEADER_AUTHORIZATION = "Authorization"
private const val HEADER_ACCEPT = "Accept"
private const val BEARER_PREFIX = "Bearer "
private const val JSON_MIME_TYPE = "application/json; charset=utf-8"
private const val EMPTY_JSON_OBJECT = "{}"
private const val ORDER_DESC = "desc"

class ImmichApiException(
    val httpCode: Int? = null,
    override val message: String,
    val isUnauthorized: Boolean = httpCode == HTTP_UNAUTHORIZED,
    cause: Throwable? = null,
) : Exception(message, cause)

class ImmichApiClient(
    private val accountProvider: () -> ImmichAccount?,
    private val baseClient: OkHttpClient = defaultOkHttpClient(),
) {
    private val gson = Gson()
    private val jsonMediaType = JSON_MIME_TYPE.toMediaType()

    @Volatile
    private var useLegacyArchivedFilter: Boolean = false

    private val authInterceptor = Interceptor { chain ->
        val original = chain.request()
        if (original.header(HEADER_AUTHORIZATION) != null) {
            return@Interceptor chain.proceed(original)
        }

        val account = accountProvider() ?: return@Interceptor chain.proceed(original)
        val serverUrl = account.serverUrl.toHttpUrlOrNull() ?: return@Interceptor chain.proceed(original)
        val isMatchingServer = original.url.scheme == serverUrl.scheme &&
            original.url.host.equals(serverUrl.host, ignoreCase = true) &&
            original.url.port == serverUrl.port

        val request = if (isMatchingServer) {
            original.newBuilder()
                .header(HEADER_AUTHORIZATION, "$BEARER_PREFIX${account.accessToken}")
                .build()
        } else {
            original
        }
        chain.proceed(request)
    }

    val authenticatedHttpClient: OkHttpClient = baseClient.newBuilder()
        .addInterceptor(authInterceptor)
        .build()

    suspend fun login(
        rawServerUrl: String,
        email: String,
        password: String,
    ): Result<ImmichAccount> = withContext(Dispatchers.IO) {
        val serverUrl = normalizeImmichServerUrl(rawServerUrl)
            ?: return@withContext Result.failure(
                ImmichApiException(message = "Invalid server URL. Enter a valid http(s) address."),
            )
        val trimmedEmail = email.trim()
        if (trimmedEmail.isEmpty() || password.isEmpty()) {
            return@withContext Result.failure(
                ImmichApiException(message = "Email and password are required."),
            )
        }

        val payload = gson.toJson(ImmichLoginRequest(email = trimmedEmail, password = password))
        val request = Request.Builder()
            .url("$serverUrl/api/auth/login")
            .header(HEADER_ACCEPT, JSON_MIME_TYPE)
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        executeRequest(baseClient, request) { code, body ->
            if (code !in HTTP_SUCCESS_RANGE) {
                throw buildHttpException(code = code, body = body, isLogin = true)
            }
            val parsed = gson.fromJson(body, ImmichLoginResponse::class.java)
            val token = parsed?.accessToken?.takeIf { it.isNotBlank() }
                ?: throw ImmichApiException(message = "Immich did not return an access token.")
            ImmichAccount(
                serverUrl = serverUrl,
                accessToken = token,
                userId = parsed.userId.orEmpty(),
                userEmail = parsed.userEmail?.takeIf { it.isNotBlank() } ?: trimmedEmail,
                userName = parsed.name.orEmpty(),
            )
        }
    }

    suspend fun validateSession(account: ImmichAccount): Result<ImmichUserResponse> =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("${account.serverUrl}/api/users/me")
                .header(HEADER_ACCEPT, JSON_MIME_TYPE)
                .header(HEADER_AUTHORIZATION, "$BEARER_PREFIX${account.accessToken}")
                .get()
                .build()

            executeRequest(baseClient, request) { code, body ->
                if (code !in HTTP_SUCCESS_RANGE) {
                    throw buildHttpException(code = code, body = body)
                }
                gson.fromJson(body, ImmichUserResponse::class.java)
                    ?: throw ImmichApiException(message = "Empty user response from Immich.")
            }
        }

    suspend fun logout(account: ImmichAccount): Result<Unit> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${account.serverUrl}/api/auth/logout")
            .header(HEADER_ACCEPT, JSON_MIME_TYPE)
            .header(HEADER_AUTHORIZATION, "$BEARER_PREFIX${account.accessToken}")
            .post(EMPTY_JSON_OBJECT.toRequestBody(jsonMediaType))
            .build()

        executeRequest(baseClient, request) { code, body ->
            if (code !in HTTP_SUCCESS_RANGE) {
                throw buildHttpException(code = code, body = body)
            }
        }
    }

    suspend fun fetchAssetsPage(
        page: Int,
        pageSize: Int = DEFAULT_PAGE_SIZE,
        query: String? = null,
    ): Result<ImmichAssetPageResult> = withContext(Dispatchers.IO) {
        val account = accountProvider()
            ?: return@withContext Result.failure(
                ImmichApiException(
                    httpCode = HTTP_UNAUTHORIZED,
                    message = "Not signed in to Immich.",
                ),
            )

        val normalizedQuery = query?.trim()?.takeIf { it.isNotEmpty() }
        val firstAttempt = executeSearchMetadata(
            serverUrl = account.serverUrl,
            page = page,
            pageSize = pageSize,
            query = normalizedQuery,
            legacyArchivedFilter = useLegacyArchivedFilter,
        )
        val firstError = firstAttempt.exceptionOrNull() as? ImmichApiException
        if (!useLegacyArchivedFilter && firstError?.httpCode == HTTP_BAD_REQUEST) {
            useLegacyArchivedFilter = true
            executeSearchMetadata(
                serverUrl = account.serverUrl,
                page = page,
                pageSize = pageSize,
                query = normalizedQuery,
                legacyArchivedFilter = true,
            )
        } else {
            firstAttempt
        }
    }

    private fun executeSearchMetadata(
        serverUrl: String,
        page: Int,
        pageSize: Int,
        query: String?,
        legacyArchivedFilter: Boolean,
    ): Result<ImmichAssetPageResult> {
        val requestPayload = if (legacyArchivedFilter) {
            ImmichSearchMetadataRequest(
                page = page,
                size = pageSize,
                order = ORDER_DESC,
                isArchived = false,
                withExif = true,
                originalFileName = query,
            )
        } else {
            ImmichSearchMetadataRequest(
                page = page,
                size = pageSize,
                order = ORDER_DESC,
                visibility = IMMICH_VISIBILITY_TIMELINE,
                withExif = true,
                originalFileName = query,
            )
        }
        val request = Request.Builder()
            .url("$serverUrl/api/search/metadata")
            .header(HEADER_ACCEPT, JSON_MIME_TYPE)
            .post(gson.toJson(requestPayload).toRequestBody(jsonMediaType))
            .build()

        return executeRequest(authenticatedHttpClient, request) { code, body ->
            if (code !in HTTP_SUCCESS_RANGE) {
                throw buildHttpException(code = code, body = body)
            }
            val parsed = gson.fromJson(body, ImmichSearchMetadataResponse::class.java)
            val visibleAssets = parsed?.assets?.items.orEmpty()
                .filter { it.isTimelineVisible() }
                .map { it.toDomain() }
                .filter { it.id.isNotBlank() && it.type != ImmichMediaType.OTHER }
            val livePhotoVideoIds = visibleAssets.mapNotNullTo(HashSet()) { it.livePhotoVideoId }
            val assets = if (livePhotoVideoIds.isEmpty()) {
                visibleAssets
            } else {
                visibleAssets.filterNot { it.isVideo && it.id in livePhotoVideoIds }
            }
            ImmichAssetPageResult(
                items = assets,
                nextPage = parsed?.resolveNextPage(),
                total = parsed?.assets?.total,
            )
        }
    }

    suspend fun downloadOriginalToFile(
        assetId: String,
        targetFile: File,
    ): Result<File> = withContext(Dispatchers.IO) {
        val account = accountProvider()
            ?: return@withContext Result.failure(
                ImmichApiException(
                    httpCode = HTTP_UNAUTHORIZED,
                    message = "Not signed in to Immich.",
                ),
            )

        val request = Request.Builder()
            .url("${account.serverUrl}/api/assets/$assetId/original")
            .get()
            .build()

        try {
            authenticatedHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw buildHttpException(code = response.code, body = response.body.string())
                }
                targetFile.parentFile?.mkdirs()
                response.body.byteStream().use { input ->
                    targetFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                Result.success(targetFile)
            }
        } catch (exception: ImmichApiException) {
            Result.failure(exception)
        } catch (exception: IOException) {
            if (targetFile.exists()) {
                targetFile.delete()
            }
            Result.failure(mapNetworkException(exception))
        }
    }

    fun imageUrl(account: ImmichAccount, request: ImmichImageRequest): String =
        when (request.size) {
            ImmichImageSize.THUMBNAIL -> {
                "${account.serverUrl}/api/assets/${request.assetId}/thumbnail?size=thumbnail"
            }
            ImmichImageSize.PREVIEW -> {
                "${account.serverUrl}/api/assets/${request.assetId}/thumbnail?size=preview"
            }
            ImmichImageSize.ORIGINAL -> {
                "${account.serverUrl}/api/assets/${request.assetId}/original"
            }
        }

    fun videoPlaybackUrl(account: ImmichAccount, assetId: String): String =
        "${account.serverUrl}/api/assets/$assetId/video/playback"

    private fun <T> executeRequest(
        client: OkHttpClient,
        request: Request,
        parser: (Int, String) -> T,
    ): Result<T> = try {
        client.newCall(request).execute().use { response ->
            val body = response.body.string()
            Result.success(parser(response.code, body))
        }
    } catch (exception: ImmichApiException) {
        Result.failure(exception)
    } catch (exception: JsonParseException) {
        Result.failure(
            ImmichApiException(
                message = "Unexpected response from Immich server.",
                cause = exception,
            ),
        )
    } catch (exception: IOException) {
        Result.failure(mapNetworkException(exception))
    }

    companion object {
        const val DEFAULT_PAGE_SIZE = 100
        private const val HTTP_OK_START = 200
        private const val HTTP_OK_END = 299
        private val HTTP_SUCCESS_RANGE = HTTP_OK_START..HTTP_OK_END

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }
}

private fun buildHttpException(
    code: Int,
    body: String,
    isLogin: Boolean = false,
): ImmichApiException {
    val serverMessage = extractServerErrorMessage(body)
    val fallback = if (isLogin) "Login failed (HTTP $code)." else "Immich request failed (HTTP $code)."
    val message = when (code) {
        HTTP_UNAUTHORIZED -> {
            if (isLogin) "Invalid email or password." else "Your Immich session has expired. Please sign in again."
        }
        HTTP_BAD_REQUEST -> serverMessage ?: if (isLogin) "Invalid login request." else fallback
        HTTP_FORBIDDEN -> "Access denied by Immich server."
        HTTP_NOT_FOUND -> {
            if (isLogin) {
                "Immich login endpoint not found. Check your server URL."
            } else {
                "Requested resource was not found on Immich."
            }
        }
        in HTTP_SERVER_ERROR_START..HTTP_SERVER_ERROR_END -> "Immich server error (HTTP $code)."
        else -> serverMessage ?: fallback
    }
    return ImmichApiException(httpCode = code, message = message)
}

private fun extractServerErrorMessage(body: String): String? {
    val trimmed = body.trim()
    if (trimmed.isEmpty()) return null
    return try {
        val root = JsonParser.parseString(trimmed)
        val messageElement = if (root.isJsonObject) root.asJsonObject.get("message") else null
        when {
            messageElement == null -> null
            messageElement.isJsonPrimitive -> {
                messageElement.asString.trim().takeIf { it.isNotEmpty() }
            }
            messageElement.isJsonArray && messageElement.asJsonArray.size() > 0 -> {
                val first = messageElement.asJsonArray[0]
                if (first.isJsonPrimitive) first.asString.trim().takeIf { it.isNotEmpty() } else null
            }
            else -> null
        }
    } catch (_: JsonParseException) {
        null
    } catch (_: IllegalStateException) {
        null
    }
}

private fun mapNetworkException(exception: IOException): ImmichApiException {
    val message = when (exception) {
        is UnknownHostException -> "Could not reach Immich server. Check the URL and connection."
        is SocketTimeoutException -> "Connection to Immich server timed out."
        is ConnectException -> "Could not connect to Immich server."
        is SSLException -> "Secure connection (TLS/SSL) to Immich server failed."
        else -> "Network error while contacting Immich server."
    }
    return ImmichApiException(message = message, cause = exception)
}
