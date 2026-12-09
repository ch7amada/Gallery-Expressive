package org.fossify.gallery.immich

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeParseException

private const val SECONDS_PER_MINUTE = 60.0
private const val SECONDS_PER_HOUR = 3600.0
private const val DURATION_PARTS_MINUTES_SECONDS = 2
private const val DURATION_PARTS_HOURS_MINUTES_SECONDS = 3
private const val SCHEME_SEPARATOR = "://"
private const val HTTP_SCHEME = "http"
private const val HTTPS_SCHEME = "https"
private const val API_PATH_SEGMENT = "api"
internal const val IMMICH_VISIBILITY_TIMELINE = "timeline"

data class ImmichAccount(
    val serverUrl: String,
    val accessToken: String,
    val userId: String,
    val userEmail: String,
    val userName: String,
)

sealed interface ImmichConnectionState {
    data object Disconnected : ImmichConnectionState
    data class Connected(val account: ImmichAccount) : ImmichConnectionState
}

enum class ImmichImageSize {
    THUMBNAIL,
    PREVIEW,
    ORIGINAL,
}

data class ImmichImageRequest(
    val assetId: String,
    val size: ImmichImageSize,
    val cacheSignature: String = "",
)

enum class ImmichMediaType {
    IMAGE,
    VIDEO,
    OTHER,
}

data class ImmichExifInfo(
    val make: String? = null,
    val model: String? = null,
    val lensModel: String? = null,
    val fNumber: Double? = null,
    val exposureTime: String? = null,
    val iso: Int? = null,
    val focalLength: Double? = null,
    val exifImageWidth: Int? = null,
    val exifImageHeight: Int? = null,
    val fileSizeInByte: Long? = null,
    val city: String? = null,
    val state: String? = null,
    val country: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val dateTimeOriginal: String? = null,
)

data class ImmichAsset(
    val id: String,
    val type: ImmichMediaType,
    val originalFileName: String,
    val fileCreatedAt: String? = null,
    val fileModifiedAt: String? = null,
    val localDateTime: String? = null,
    val isFavorite: Boolean = false,
    val durationSeconds: Int = 0,
    val exifInfo: ImmichExifInfo? = null,
    val livePhotoVideoId: String? = null,
) {
    val isVideo: Boolean
        get() = type == ImmichMediaType.VIDEO

    val isImage: Boolean
        get() = type == ImmichMediaType.IMAGE

    val displayTimestampMillis: Long by lazy(LazyThreadSafetyMode.PUBLICATION) {
        listOf(localDateTime, exifInfo?.dateTimeOriginal, fileCreatedAt, fileModifiedAt)
            .firstNotNullOfOrNull { raw -> parseImmichIsoMillis(raw).takeIf { it > 0L } }
            ?: 0L
    }

    val cacheSignature: String
        get() = "$id-${fileModifiedAt.orEmpty()}-${exifInfo?.fileSizeInByte ?: 0L}"
}

data class ImmichAssetPageResult(
    val items: List<ImmichAsset>,
    val nextPage: Int?,
    val total: Int?,
)

sealed interface ImmichGridEntry {
    val stableKey: String

    data class DateHeader(
        override val stableKey: String,
        val dayStartMillis: Long,
    ) : ImmichGridEntry

    data class AssetItem(val asset: ImmichAsset) : ImmichGridEntry {
        override val stableKey: String = "asset_${asset.id}"
    }
}

data class ImmichUserResponse(
    @SerializedName("id") val id: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("name") val name: String? = null,
)

fun normalizeImmichServerUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null

    val hasHttpScheme = trimmed.startsWith("$HTTP_SCHEME$SCHEME_SEPARATOR", ignoreCase = true) ||
        trimmed.startsWith("$HTTPS_SCHEME$SCHEME_SEPARATOR", ignoreCase = true)
    if (!hasHttpScheme && trimmed.contains(SCHEME_SEPARATOR)) {
        return null
    }

    val candidate = if (hasHttpScheme) trimmed else "$HTTPS_SCHEME$SCHEME_SEPARATOR$trimmed"
    val parsedUrl = candidate.toHttpUrlOrNull() ?: return null
    if ((parsedUrl.scheme != HTTP_SCHEME && parsedUrl.scheme != HTTPS_SCHEME) || parsedUrl.host.isBlank()) {
        return null
    }

    val segments = parsedUrl.pathSegments.toMutableList()
    while (segments.isNotEmpty() && segments.last().isEmpty()) {
        segments.removeAt(segments.lastIndex)
    }
    if (segments.isNotEmpty() && segments.last().equals(API_PATH_SEGMENT, ignoreCase = true)) {
        segments.removeAt(segments.lastIndex)
    }

    val normalizedBuilder = parsedUrl.newBuilder()
        .encodedPath("/")
        .query(null)
        .fragment(null)
    segments.forEach { segment ->
        normalizedBuilder.addPathSegment(segment)
    }
    return normalizedBuilder.build().toString().trimEnd('/')
}

fun parseImmichDurationSeconds(raw: String?): Int {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return 0

    val totalSeconds = if (':' in trimmed) {
        val parts = trimmed.split(':')
        val parsed = parts.mapNotNull { part ->
            part.trim().toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
        }
        if (parsed.size != parts.size) {
            null
        } else {
            when (parsed.size) {
                DURATION_PARTS_HOURS_MINUTES_SECONDS -> {
                    parsed[0] * SECONDS_PER_HOUR + parsed[1] * SECONDS_PER_MINUTE + parsed[2]
                }
                DURATION_PARTS_MINUTES_SECONDS -> {
                    parsed[0] * SECONDS_PER_MINUTE + parsed[1]
                }
                else -> null
            }
        }
    } else {
        trimmed.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
    }

    return totalSeconds?.toInt()?.coerceAtLeast(0) ?: 0
}

fun parseImmichIsoMillis(raw: String?): Long {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return 0L

    return parseIsoOrNull { Instant.parse(trimmed).toEpochMilli() }
        ?: parseIsoOrNull { OffsetDateTime.parse(trimmed).toInstant().toEpochMilli() }
        ?: parseIsoOrNull { LocalDateTime.parse(trimmed).toInstant(ZoneOffset.UTC).toEpochMilli() }
        ?: parseIsoOrNull { LocalDate.parse(trimmed).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
        ?: 0L
}

private inline fun parseIsoOrNull(parser: () -> Long): Long? = try {
    parser()
} catch (_: DateTimeParseException) {
    null
} catch (_: ArithmeticException) {
    null
}

fun groupImmichAssetsByDay(
    assets: List<ImmichAsset>,
    zoneId: ZoneId = ZoneId.systemDefault(),
): List<ImmichGridEntry> {
    if (assets.isEmpty()) return emptyList()

    val entries = ArrayList<ImmichGridEntry>(assets.size)
    val usedHeaderKeys = HashSet<String>()
    var lastDayStart: Long? = null

    assets.forEachIndexed { index, asset ->
        val timestamp = asset.displayTimestampMillis
        val dayStart = if (timestamp == 0L) {
            0L
        } else {
            Instant.ofEpochMilli(timestamp)
                .atZone(zoneId)
                .toLocalDate()
                .atStartOfDay(zoneId)
                .toInstant()
                .toEpochMilli()
        }

        if (dayStart != lastDayStart) {
            val baseKey = if (dayStart == 0L) "header_unknown" else "header_$dayStart"
            val headerKey = if (usedHeaderKeys.add(baseKey)) baseKey else "${baseKey}_$index"
            entries.add(ImmichGridEntry.DateHeader(stableKey = headerKey, dayStartMillis = dayStart))
            lastDayStart = dayStart
        }
        entries.add(ImmichGridEntry.AssetItem(asset))
    }

    return entries
}

internal data class ImmichLoginRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
)

internal data class ImmichLoginResponse(
    @SerializedName("accessToken") val accessToken: String? = null,
    @SerializedName("userId") val userId: String? = null,
    @SerializedName("userEmail") val userEmail: String? = null,
    @SerializedName("name") val name: String? = null,
)

internal data class ImmichSearchMetadataRequest(
    @SerializedName("page") val page: Int,
    @SerializedName("size") val size: Int,
    @SerializedName("order") val order: String = "desc",
    @SerializedName("visibility") val visibility: String? = null,
    @SerializedName("isArchived") val isArchived: Boolean? = null,
    @SerializedName("withExif") val withExif: Boolean = true,
    @SerializedName("originalFileName") val originalFileName: String? = null,
)

internal data class ImmichSearchAssetsBucket(
    @SerializedName("items") val items: List<ImmichAssetDto>? = null,
    @SerializedName("total") val total: Int? = null,
    @SerializedName("count") val count: Int? = null,
    @SerializedName("nextPage") val nextPage: JsonElement? = null,
)

internal data class ImmichSearchMetadataResponse(
    @SerializedName("assets") val assets: ImmichSearchAssetsBucket? = null,
    @SerializedName("nextPage") val nextPage: JsonElement? = null,
) {
    fun resolveNextPage(): Int? =
        parseJsonPageNumber(assets?.nextPage) ?: parseJsonPageNumber(nextPage)
}

internal data class ImmichExifInfoDto(
    @SerializedName("make") val make: String? = null,
    @SerializedName("model") val model: String? = null,
    @SerializedName("lensModel") val lensModel: String? = null,
    @SerializedName("fNumber") val fNumber: Double? = null,
    @SerializedName("exposureTime") val exposureTime: String? = null,
    @SerializedName("iso") val iso: Int? = null,
    @SerializedName("focalLength") val focalLength: Double? = null,
    @SerializedName("exifImageWidth") val exifImageWidth: Int? = null,
    @SerializedName("exifImageHeight") val exifImageHeight: Int? = null,
    @SerializedName("fileSizeInByte") val fileSizeInByte: Long? = null,
    @SerializedName("city") val city: String? = null,
    @SerializedName("state") val state: String? = null,
    @SerializedName("country") val country: String? = null,
    @SerializedName("latitude") val latitude: Double? = null,
    @SerializedName("longitude") val longitude: Double? = null,
    @SerializedName("dateTimeOriginal") val dateTimeOriginal: String? = null,
) {
    fun toDomain(): ImmichExifInfo = ImmichExifInfo(
        make = make,
        model = model,
        lensModel = lensModel,
        fNumber = fNumber,
        exposureTime = exposureTime,
        iso = iso,
        focalLength = focalLength,
        exifImageWidth = exifImageWidth,
        exifImageHeight = exifImageHeight,
        fileSizeInByte = fileSizeInByte,
        city = city,
        state = state,
        country = country,
        latitude = latitude,
        longitude = longitude,
        dateTimeOriginal = dateTimeOriginal,
    )
}

internal data class ImmichAssetDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("originalFileName") val originalFileName: String? = null,
    @SerializedName("fileCreatedAt") val fileCreatedAt: String? = null,
    @SerializedName("fileModifiedAt") val fileModifiedAt: String? = null,
    @SerializedName("localDateTime") val localDateTime: String? = null,
    @SerializedName("isFavorite") val isFavorite: Boolean? = null,
    @SerializedName("isVisible") val isVisible: Boolean? = null,
    @SerializedName("isArchived") val isArchived: Boolean? = null,
    @SerializedName("isTrashed") val isTrashed: Boolean? = null,
    @SerializedName("visibility") val visibility: String? = null,
    @SerializedName("livePhotoVideoId") val livePhotoVideoId: String? = null,
    @SerializedName("duration") val duration: JsonElement? = null,
    @SerializedName("exifInfo") val exifInfo: ImmichExifInfoDto? = null,
) {
    fun isTimelineVisible(): Boolean {
        if (isTrashed == true || isArchived == true || isVisible == false) return false
        val normalizedVisibility = visibility?.trim()?.lowercase()
        return normalizedVisibility == null || normalizedVisibility == IMMICH_VISIBILITY_TIMELINE
    }

    fun toDomain(): ImmichAsset {
        val mediaType = when (type?.uppercase()) {
            "IMAGE" -> ImmichMediaType.IMAGE
            "VIDEO" -> ImmichMediaType.VIDEO
            else -> ImmichMediaType.OTHER
        }
        return ImmichAsset(
            id = id.orEmpty(),
            type = mediaType,
            originalFileName = originalFileName.orEmpty(),
            fileCreatedAt = fileCreatedAt,
            fileModifiedAt = fileModifiedAt,
            localDateTime = localDateTime,
            isFavorite = isFavorite == true,
            durationSeconds = parseDurationElement(duration),
            exifInfo = exifInfo?.toDomain(),
            livePhotoVideoId = livePhotoVideoId?.takeIf { it.isNotBlank() },
        )
    }
}

private fun parseJsonPageNumber(element: JsonElement?): Int? {
    if (element == null || element.isJsonNull || !element.isJsonPrimitive) return null
    val primitive = element.asJsonPrimitive
    return when {
        primitive.isNumber -> primitive.asString.toIntOrNull()
        primitive.isString -> primitive.asString.trim().toIntOrNull()
        else -> null
    }
}

private fun parseDurationElement(element: JsonElement?): Int {
    if (element == null || element.isJsonNull || !element.isJsonPrimitive) return 0
    val primitive = element.asJsonPrimitive
    return when {
        primitive.isString -> parseImmichDurationSeconds(primitive.asString)
        primitive.isNumber -> {
            val number = primitive.asDouble
            if (number.isFinite() && number >= 0.0) number.toInt() else 0
        }
        else -> 0
    }
}
