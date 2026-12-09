package org.fossify.gallery.immich

import com.google.gson.JsonParser
import kotlinx.coroutines.test.runTest
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ImmichApiClientTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var server: MockWebServer
    private lateinit var serverUrl: String
    private var activeAccount: ImmichAccount? = null
    private lateinit var apiClient: ImmichApiClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        serverUrl = server.url("/").toString().trimEnd('/')
        activeAccount = ImmichAccount(
            serverUrl = serverUrl,
            accessToken = TEST_TOKEN,
            userId = "user-1",
            userEmail = "alice@example.com",
            userName = "Alice",
        )
        apiClient = ImmichApiClient(accountProvider = { activeAccount })
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun loginSucceedsAndReturnsAccount() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "accessToken": "tok-abc-123",
                      "userId": "u-42",
                      "userEmail": "alice@example.com",
                      "name": "Alice Doe"
                    }
                    """.trimIndent(),
                ),
        )

        val result = apiClient.login(
            rawServerUrl = "$serverUrl/api/",
            email = "  alice@example.com ",
            password = "secret-password",
        )

        assertTrue(result.isSuccess)
        val account = result.getOrThrow()
        assertEquals(serverUrl, account.serverUrl)
        assertEquals("tok-abc-123", account.accessToken)
        assertEquals("u-42", account.userId)
        assertEquals("alice@example.com", account.userEmail)
        assertEquals("Alice Doe", account.userName)

        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/api/auth/login", recorded.path)
        val bodyJson = JsonParser.parseString(recorded.body.readUtf8()).asJsonObject
        assertEquals("alice@example.com", bodyJson.get("email").asString)
        assertEquals("secret-password", bodyJson.get("password").asString)
    }

    @Test
    fun loginUnauthorizedReturnsUnauthorizedApiException() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"message":"Invalid user credentials"}"""),
        )

        val result = apiClient.login(
            rawServerUrl = serverUrl,
            email = "alice@example.com",
            password = "wrong-password",
        )

        assertTrue(result.isFailure)
        val error = result.exceptionOrNull() as? ImmichApiException
        assertNotNull(error)
        assertEquals(401, error?.httpCode)
        assertTrue(error?.isUnauthorized == true)
    }

    @Test
    fun fetchAssetsPageParsesMediaFiltersOtherAndExtractsNextPage() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "assets": {
                        "total": 4,
                        "count": 4,
                        "nextPage": "2",
                        "items": [
                          {
                            "id": "img-1",
                            "type": "IMAGE",
                            "originalFileName": "sunset.jpg",
                            "localDateTime": "2024-06-15T18:00:00Z",
                            "isFavorite": true,
                            "exifInfo": {
                              "make": "Google",
                              "model": "Pixel 9",
                              "exifImageWidth": 4000,
                              "fileSizeInByte": 204800
                            }
                          },
                          {
                            "id": "vid-str",
                            "type": "VIDEO",
                            "originalFileName": "clip1.mp4",
                            "duration": "0:00:15.2",
                            "exifInfo": null
                          },
                          {
                            "id": "vid-num",
                            "type": "VIDEO",
                            "originalFileName": "clip2.mp4",
                            "duration": 42.9
                          },
                          {
                            "id": "aud-1",
                            "type": "AUDIO",
                            "originalFileName": "voice.m4a"
                          },
                          {
                            "id": "oth-1",
                            "type": "OTHER",
                            "originalFileName": "notes.txt"
                          }
                        ]
                      }
                    }
                    """.trimIndent(),
                ),
        )

        val result = apiClient.fetchAssetsPage(page = 1, pageSize = 50)
        assertTrue(result.isSuccess)
        val page = result.getOrThrow()

        assertEquals(2, page.nextPage)
        assertEquals(4, page.total)
        assertEquals(3, page.items.size)

        val image = page.items[0]
        assertEquals("img-1", image.id)
        assertTrue(image.isImage)
        assertTrue(image.isFavorite)
        assertEquals("Google", image.exifInfo?.make)
        assertEquals("Pixel 9", image.exifInfo?.model)
        assertEquals(4000, image.exifInfo?.exifImageWidth)
        assertEquals(204800L, image.exifInfo?.fileSizeInByte)
        assertNull(image.exifInfo?.lensModel)

        val stringVideo = page.items[1]
        assertEquals("vid-str", stringVideo.id)
        assertTrue(stringVideo.isVideo)
        assertEquals(15, stringVideo.durationSeconds)
        assertNull(stringVideo.exifInfo)

        val numericVideo = page.items[2]
        assertEquals("vid-num", numericVideo.id)
        assertTrue(numericVideo.isVideo)
        assertEquals(42, numericVideo.durationSeconds)
        assertNull(numericVideo.exifInfo)

        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/api/search/metadata", recorded.path)
        assertEquals("Bearer $TEST_TOKEN", recorded.getHeader("Authorization"))
        val requestJson = JsonParser.parseString(recorded.body.readUtf8()).asJsonObject
        assertEquals("timeline", requestJson.get("visibility").asString)
    }

    @Test
    fun fetchAssetsPageFiltersHiddenAndLivePhotoCompanionVideos() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "assets": {
                        "total": 6,
                        "count": 6,
                        "nextPage": null,
                        "items": [
                          {
                            "id": "live-photo-img",
                            "type": "IMAGE",
                            "originalFileName": "IMG_0001.HEIC",
                            "visibility": "timeline",
                            "livePhotoVideoId": "live-photo-mov-linked"
                          },
                          {
                            "id": "live-photo-mov-hidden",
                            "type": "VIDEO",
                            "originalFileName": "IMG_0001.MOV",
                            "visibility": "hidden",
                            "duration": "0:00:02.0"
                          },
                          {
                            "id": "live-photo-mov-linked",
                            "type": "VIDEO",
                            "originalFileName": "IMG_0001_linked.MOV",
                            "visibility": "timeline",
                            "duration": "0:00:02.0"
                          },
                          {
                            "id": "legacy-hidden-mov",
                            "type": "VIDEO",
                            "originalFileName": "IMG_0002.MOV",
                            "isVisible": false,
                            "duration": "0:00:03.0"
                          },
                          {
                            "id": "trashed-vid",
                            "type": "VIDEO",
                            "originalFileName": "deleted.mp4",
                            "isTrashed": true,
                            "duration": "0:00:10.0"
                          },
                          {
                            "id": "real-video",
                            "type": "VIDEO",
                            "originalFileName": "vacation.mp4",
                            "visibility": "timeline",
                            "duration": "0:00:18.0"
                          }
                        ]
                      }
                    }
                    """.trimIndent(),
                ),
        )

        val result = apiClient.fetchAssetsPage(page = 1)
        assertTrue(result.isSuccess)
        val items = result.getOrThrow().items
        assertEquals(listOf("live-photo-img", "real-video"), items.map { it.id })
    }

    @Test
    fun fetchAssetsPageFallsBackToLegacyArchivedFilterOnHttp400() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(400)
                .setBody("""{"message":"property visibility should not exist"}"""),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "assets": {
                        "total": 1,
                        "count": 1,
                        "nextPage": null,
                        "items": [
                          {
                            "id": "img-legacy",
                            "type": "IMAGE",
                            "originalFileName": "legacy.jpg",
                            "isVisible": true
                          }
                        ]
                      }
                    }
                    """.trimIndent(),
                ),
        )

        val result = apiClient.fetchAssetsPage(page = 1)
        assertTrue(result.isSuccess)
        assertEquals(listOf("img-legacy"), result.getOrThrow().items.map { it.id })

        val firstRequest = JsonParser.parseString(server.takeRequest().body.readUtf8()).asJsonObject
        assertEquals("timeline", firstRequest.get("visibility").asString)
        val fallbackRequest = JsonParser.parseString(server.takeRequest().body.readUtf8()).asJsonObject
        assertEquals(false, fallbackRequest.get("isArchived").asBoolean)
        assertNull(fallbackRequest.get("visibility"))
    }

    @Test
    fun fetchAssetsPageReturnsNullNextPageOnLastPage() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "assets": {
                        "total": 1,
                        "count": 1,
                        "nextPage": null,
                        "items": [
                          {
                            "id": "img-last",
                            "type": "IMAGE",
                            "originalFileName": "last.jpg"
                          }
                        ]
                      }
                    }
                    """.trimIndent(),
                ),
        )

        val result = apiClient.fetchAssetsPage(page = 3)
        assertTrue(result.isSuccess)
        val page = result.getOrThrow()
        assertNull(page.nextPage)
        assertEquals(1, page.items.size)
    }

    @Test
    fun authenticatedHttpClientScopesBearerHeaderToConfiguredServerOnly() {
        val otherServer = MockWebServer()
        otherServer.start()
        try {
            server.enqueue(MockResponse().setResponseCode(200).setBody("ok"))
            otherServer.enqueue(MockResponse().setResponseCode(200).setBody("ok"))

            val immichRequest = Request.Builder()
                .url("$serverUrl/api/assets/test-id/thumbnail?size=thumbnail")
                .get()
                .build()
            apiClient.authenticatedHttpClient.newCall(immichRequest).execute().use { response ->
                assertTrue(response.isSuccessful)
            }

            val externalRequest = Request.Builder()
                .url(otherServer.url("/public/image.jpg"))
                .get()
                .build()
            apiClient.authenticatedHttpClient.newCall(externalRequest).execute().use { response ->
                assertTrue(response.isSuccessful)
            }

            val immichRecorded = server.takeRequest()
            assertEquals("Bearer $TEST_TOKEN", immichRecorded.getHeader("Authorization"))

            val externalRecorded = otherServer.takeRequest()
            assertNull(externalRecorded.getHeader("Authorization"))
        } finally {
            otherServer.shutdown()
        }
    }

    @Test
    fun imageUrlAndVideoPlaybackUrlMatchExpectedEndpoints() {
        val account = requireNotNull(activeAccount)
        assertEquals(
            "$serverUrl/api/assets/asset-9/thumbnail?size=thumbnail",
            apiClient.imageUrl(account, ImmichImageRequest("asset-9", ImmichImageSize.THUMBNAIL)),
        )
        assertEquals(
            "$serverUrl/api/assets/asset-9/thumbnail?size=preview",
            apiClient.imageUrl(account, ImmichImageRequest("asset-9", ImmichImageSize.PREVIEW)),
        )
        assertEquals(
            "$serverUrl/api/assets/asset-9/original",
            apiClient.imageUrl(account, ImmichImageRequest("asset-9", ImmichImageSize.ORIGINAL)),
        )
        assertEquals(
            "$serverUrl/api/assets/asset-9/video/playback",
            apiClient.videoPlaybackUrl(account, "asset-9"),
        )
    }

    @Test
    fun downloadOriginalToFileWritesExactBytes() = runTest {
        val expectedBytes = byteArrayOf(0x01, 0x02, 0x03, 0x7F, Byte.MIN_VALUE, 0x42)
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(Buffer().write(expectedBytes)),
        )

        val target = tempFolder.newFile("downloaded.bin")
        val result = apiClient.downloadOriginalToFile(assetId = "asset-77", targetFile = target)

        assertTrue(result.isSuccess)
        assertEquals(target, result.getOrThrow())
        assertArrayEquals(expectedBytes, target.readBytes())

        val recorded = server.takeRequest()
        assertEquals("GET", recorded.method)
        assertEquals("/api/assets/asset-77/original", recorded.path)
        assertEquals("Bearer $TEST_TOKEN", recorded.getHeader("Authorization"))
    }

    @Test
    fun downloadOriginalToFileFailsCleanlyOnNotFound() = runTest {
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"message":"Not found"}"""))

        val target = tempFolder.newFile("missing.bin")
        val result = apiClient.downloadOriginalToFile(assetId = "missing-id", targetFile = target)

        assertTrue(result.isFailure)
        val error = result.exceptionOrNull() as? ImmichApiException
        assertNotNull(error)
        assertEquals(404, error?.httpCode)
        assertFalse(error?.isUnauthorized == true)
    }

    companion object {
        private const val TEST_TOKEN = "secret-bearer-token"
    }
}
