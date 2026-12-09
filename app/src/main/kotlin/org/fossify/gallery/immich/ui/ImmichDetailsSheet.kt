package org.fossify.gallery.immich.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.fossify.commons.extensions.formatSize
import org.fossify.commons.extensions.getFormattedDuration
import org.fossify.gallery.R
import org.fossify.gallery.immich.ImmichAsset
import org.fossify.gallery.immich.ImmichExifInfo
import org.fossify.gallery.ui.connectedSegmentedShape
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private const val DECIMAL_ZERO_EPSILON = 0.005
private const val EXPOSURE_SEPARATOR = " · "
private const val LOCATION_SEPARATOR = ", "

private data class DetailsRowItem(
    val icon: ImageVector,
    val labelRes: Int,
    val value: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ImmichDetailsSheet(
    asset: ImmichAsset,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val locale = Locale.getDefault()
    val rows = remember(asset, locale) { buildDetailsRows(asset, locale) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.immich_details_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                rows.forEachIndexed { index, row ->
                    ImmichDetailsRow(
                        item = row,
                        index = index,
                        count = rows.size,
                    )
                }
            }
        }
    }
}

@Composable
private fun ImmichDetailsRow(
    item: DetailsRowItem,
    index: Int,
    count: Int,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = connectedSegmentedShape(index, count),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(item.labelRes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun buildDetailsRows(asset: ImmichAsset, locale: Locale): List<DetailsRowItem> {
    val exif = asset.exifInfo
    val rows = mutableListOf<DetailsRowItem>()

    asset.originalFileName.takeIf { it.isNotBlank() }?.let { fileName ->
        rows.add(DetailsRowItem(Icons.Rounded.Description, R.string.immich_details_filename, fileName))
    }

    asset.displayTimestampMillis.takeIf { it > 0L }?.let { timestamp ->
        val formattedDate = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
            .format(Date(timestamp))
        rows.add(DetailsRowItem(Icons.Rounded.Schedule, R.string.immich_details_taken, formattedDate))
    }

    formatResolution(exif)?.let { resolution ->
        rows.add(DetailsRowItem(Icons.Rounded.AspectRatio, R.string.immich_details_resolution, resolution))
    }

    exif?.fileSizeInByte?.takeIf { it > 0L }?.let { size ->
        rows.add(DetailsRowItem(Icons.Rounded.Storage, R.string.immich_details_size, size.formatSize()))
    }

    asset.durationSeconds.takeIf { it > 0 }?.let { duration ->
        rows.add(DetailsRowItem(Icons.Rounded.Timer, R.string.immich_details_duration, duration.getFormattedDuration()))
    }

    formatCamera(exif)?.let { camera ->
        rows.add(DetailsRowItem(Icons.Rounded.PhotoCamera, R.string.immich_details_camera, camera))
    }

    exif?.lensModel?.trim()?.takeIf { it.isNotEmpty() }?.let { lens ->
        rows.add(DetailsRowItem(Icons.Rounded.CameraAlt, R.string.immich_details_lens, lens))
    }

    formatExposureSummary(exif, locale)?.let { exposure ->
        rows.add(DetailsRowItem(Icons.Rounded.Tune, R.string.immich_details_exposure, exposure))
    }

    formatLocation(exif, locale)?.let { location ->
        rows.add(DetailsRowItem(Icons.Rounded.LocationOn, R.string.immich_details_location, location))
    }

    return rows
}

private fun formatResolution(exif: ImmichExifInfo?): String? {
    val width = exif?.exifImageWidth ?: return null
    val height = exif.exifImageHeight ?: return null
    return if (width > 0 && height > 0) "$width × $height" else null
}

private fun formatCamera(exif: ImmichExifInfo?): String? {
    val make = exif?.make?.trim().orEmpty()
    val model = exif?.model?.trim().orEmpty()
    return when {
        make.isEmpty() && model.isEmpty() -> null
        make.isEmpty() -> model
        model.isEmpty() -> make
        model.startsWith(make, ignoreCase = true) -> model
        else -> "$make $model"
    }
}

private fun formatExposureSummary(exif: ImmichExifInfo?, locale: Locale): String? {
    if (exif == null) return null
    val parts = buildList {
        exif.fNumber?.takeIf { it > 0.0 && it.isFinite() }?.let { fNumber ->
            add("f/${formatCompactDecimal(fNumber, locale)}")
        }
        exif.exposureTime?.trim()?.takeIf { it.isNotEmpty() }?.let { exposure ->
            add(if (exposure.endsWith("s", ignoreCase = true)) exposure else "${exposure}s")
        }
        exif.iso?.takeIf { it > 0 }?.let { iso ->
            add("ISO $iso")
        }
        exif.focalLength?.takeIf { it > 0.0 && it.isFinite() }?.let { focal ->
            add("${formatCompactDecimal(focal, locale)}mm")
        }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(EXPOSURE_SEPARATOR)
}

private fun formatLocation(exif: ImmichExifInfo?, locale: Locale): String? {
    if (exif == null) return null
    val place = listOfNotNull(
        exif.city?.trim()?.takeIf { it.isNotEmpty() },
        exif.state?.trim()?.takeIf { it.isNotEmpty() },
        exif.country?.trim()?.takeIf { it.isNotEmpty() },
    ).distinct().joinToString(LOCATION_SEPARATOR)
    if (place.isNotEmpty()) return place

    val lat = exif.latitude ?: return null
    val lon = exif.longitude ?: return null
    if (!lat.isFinite() || !lon.isFinite()) return null
    return String.format(locale, "%.5f, %.5f", lat, lon)
}

private fun formatCompactDecimal(value: Double, locale: Locale): String {
    val roundedInt = value.toInt()
    return if (abs(value - roundedInt) < DECIMAL_ZERO_EPSILON) {
        roundedInt.toString()
    } else {
        String.format(locale, "%.1f", value)
    }
}
