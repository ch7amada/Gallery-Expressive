package org.fossify.gallery.immich

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class ImmichModelsTest {

    @Test
    fun normalizeUrlTrimsWhitespaceAndPrependsHttps() {
        assertEquals(
            "https://photos.example.com",
            normalizeImmichServerUrl("  photos.example.com  "),
        )
        assertEquals(
            "https://photos.example.com/immich",
            normalizeImmichServerUrl("  photos.example.com/immich  "),
        )
    }

    @Test
    fun normalizeUrlPreservesExplicitHttpAndPort() {
        assertEquals(
            "http://192.168.1.50:2283",
            normalizeImmichServerUrl("http://192.168.1.50:2283"),
        )
        assertEquals(
            "http://192.168.1.50:2283",
            normalizeImmichServerUrl("  HTTP://192.168.1.50:2283/  "),
        )
    }

    @Test
    fun normalizeUrlStripsTrailingSlashAndApiSegment() {
        assertEquals(
            "https://photos.example.com",
            normalizeImmichServerUrl("https://photos.example.com/"),
        )
        assertEquals(
            "https://photos.example.com",
            normalizeImmichServerUrl("https://photos.example.com/api"),
        )
        assertEquals(
            "https://photos.example.com",
            normalizeImmichServerUrl("https://photos.example.com/api/"),
        )
        assertEquals(
            "https://photos.example.com/subpath",
            normalizeImmichServerUrl("https://photos.example.com/subpath/API/"),
        )
    }

    @Test
    fun normalizeUrlRejectsBlankUnsupportedSchemesAndInvalidHosts() {
        assertNull(normalizeImmichServerUrl(""))
        assertNull(normalizeImmichServerUrl("    "))
        assertNull(normalizeImmichServerUrl("ftp://photos.example.com"))
        assertNull(normalizeImmichServerUrl("javascript:alert(1)"))
        assertNull(normalizeImmichServerUrl("http://"))
        assertNull(normalizeImmichServerUrl("https://invalid host name"))
        assertNull(normalizeImmichServerUrl("://missing-scheme"))
    }

    @Test
    fun parseDurationSecondsHandlesColonFormatsAndNumericStrings() {
        assertEquals(12, parseImmichDurationSeconds("0:00:12.345"))
        assertEquals(3723, parseImmichDurationSeconds("01:02:03.9"))
        assertEquals(0, parseImmichDurationSeconds("0:00:00.00000"))
        assertEquals(125, parseImmichDurationSeconds("02:05.8"))
        assertEquals(45, parseImmichDurationSeconds("45.7"))
    }

    @Test
    fun parseDurationSecondsReturnsZeroForNullBlankOrGarbage() {
        assertEquals(0, parseImmichDurationSeconds(null))
        assertEquals(0, parseImmichDurationSeconds(""))
        assertEquals(0, parseImmichDurationSeconds("   "))
        assertEquals(0, parseImmichDurationSeconds("not-a-duration"))
        assertEquals(0, parseImmichDurationSeconds("-12"))
        assertEquals(0, parseImmichDurationSeconds("1:2:3:4"))
    }

    @Test
    fun parseIsoMillisHandlesUtcOffsetLocalAndInvalidValues() {
        val expectedUtc = Instant.parse("2024-06-15T10:30:00Z").toEpochMilli()
        assertEquals(expectedUtc, parseImmichIsoMillis("2024-06-15T10:30:00Z"))
        assertEquals(expectedUtc, parseImmichIsoMillis("2024-06-15T12:30:00+02:00"))

        val expectedLocal = LocalDateTime.of(2024, 6, 15, 10, 30, 0)
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()
        assertEquals(expectedLocal, parseImmichIsoMillis("2024-06-15T10:30:00"))

        val expectedDateOnly = LocalDate.of(2024, 6, 15)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        assertEquals(expectedDateOnly, parseImmichIsoMillis("2024-06-15"))

        assertEquals(0L, parseImmichIsoMillis(null))
        assertEquals(0L, parseImmichIsoMillis(""))
        assertEquals(0L, parseImmichIsoMillis("not-a-timestamp"))
    }

    @Test
    fun groupAssetsByDayGroupsSameDayAndSplitsAcrossDays() {
        val dayOneMorning = assetWithDate(id = "a1", iso = "2024-06-15T09:00:00Z")
        val dayOneEvening = assetWithDate(id = "a2", iso = "2024-06-15T21:45:00Z")
        val dayTwo = assetWithDate(id = "a3", iso = "2024-06-14T12:00:00Z")

        val entries = groupImmichAssetsByDay(
            assets = listOf(dayOneMorning, dayOneEvening, dayTwo),
            zoneId = ZoneOffset.UTC,
        )

        val expectedDayOneStart = LocalDate.of(2024, 6, 15)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val expectedDayTwoStart = LocalDate.of(2024, 6, 14)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        assertEquals(5, entries.size)
        val firstHeader = entries[0] as ImmichGridEntry.DateHeader
        assertEquals(expectedDayOneStart, firstHeader.dayStartMillis)
        assertEquals("a1", (entries[1] as ImmichGridEntry.AssetItem).asset.id)
        assertEquals("a2", (entries[2] as ImmichGridEntry.AssetItem).asset.id)

        val secondHeader = entries[3] as ImmichGridEntry.DateHeader
        assertEquals(expectedDayTwoStart, secondHeader.dayStartMillis)
        assertEquals("a3", (entries[4] as ImmichGridEntry.AssetItem).asset.id)
    }

    @Test
    fun groupAssetsByDayHandlesUnknownTimestampAndUniqueStableKeys() {
        val dayAFirst = assetWithDate(id = "a1", iso = "2024-06-15T10:00:00Z")
        val unknownFirst = assetWithDate(id = "u1", iso = null)
        val dayASecond = assetWithDate(id = "a2", iso = "2024-06-15T15:00:00Z")
        val unknownSecond = assetWithDate(id = "u2", iso = "invalid-date")

        val entries = groupImmichAssetsByDay(
            assets = listOf(dayAFirst, unknownFirst, dayASecond, unknownSecond),
            zoneId = ZoneOffset.UTC,
        )

        val headers = entries.filterIsInstance<ImmichGridEntry.DateHeader>()
        assertEquals(4, headers.size)
        assertEquals(0L, headers[1].dayStartMillis)
        assertEquals("header_unknown", headers[1].stableKey)
        assertEquals(0L, headers[3].dayStartMillis)
        assertTrue(headers[3].stableKey.startsWith("header_unknown_"))

        val allKeys = entries.map { it.stableKey }
        assertEquals(allKeys.size, allKeys.toSet().size)
    }

    private fun assetWithDate(id: String, iso: String?): ImmichAsset = ImmichAsset(
        id = id,
        type = ImmichMediaType.IMAGE,
        originalFileName = "$id.jpg",
        localDateTime = iso,
    )
}
