package org.fossify.gallery.immich

import com.google.gson.JsonParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ImmichRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var account: ImmichAccount
    private lateinit var connectionState: MutableStateFlow<ImmichConnectionState>
    private lateinit var repository: ImmichRepository
    private var clearAccountCount = 0

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val serverUrl = server.url("/").toString().trimEnd('/')
        account = ImmichAccount(
            serverUrl = serverUrl,
            accessToken = TEST_TOKEN,
            userId = "user-1",
            userEmail = "alice@example.com",
            userName = "Alice",
        )
        connectionState = MutableStateFlow(ImmichConnectionState.Connected(account))
        clearAccountCount = 0
        val apiClient = ImmichApiClient(
            accountProvider = { (connectionState.value as? ImmichConnectionState.Connected)?.account },
        )
        repository = ImmichRepository(
            apiClient = apiClient,
            connectionState = connectionState,
            onSaveAccount = { saved -> connectionState.value = ImmichConnectionState.Connected(saved) },
            onClearAccount = {
                clearAccountCount++
                connectionState.value = ImmichConnectionState.Disconnected
            },
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun ensureLoadedFetchesPageOneOnceAndSkipsSubsequentCalls() = runTest {
        server.enqueue(pageResponse(ids = listOf("a1", "a2"), nextPage = "2", total = 4))

        repository.ensureLoaded()
        repository.ensureLoaded()

        assertEquals(1, server.requestCount)
        val state = repository.feedState.value
        assertEquals(listOf("a1", "a2"), state.items.map { it.id })
        assertTrue(state.hasMore)
        assertFalse(state.isInitialLoading)
        assertNull(state.errorMessage)
    }

    @Test
    fun loadNextPageAppendsDeduplicatesAndStopsAtEnd() = runTest {
        server.enqueue(pageResponse(ids = listOf("a1", "a2"), nextPage = "2", total = 3))
        server.enqueue(pageResponse(ids = listOf("a2", "a3"), nextPage = null, total = 3))

        repository.ensureLoaded()
        assertEquals(listOf("a1", "a2"), repository.feedState.value.items.map { it.id })
        assertTrue(repository.feedState.value.hasMore)

        repository.loadNextPage()
        val stateAfterPageTwo = repository.feedState.value
        assertEquals(listOf("a1", "a2", "a3"), stateAfterPageTwo.items.map { it.id })
        assertFalse(stateAfterPageTwo.hasMore)
        assertFalse(stateAfterPageTwo.isLoadingMore)
        assertEquals(2, server.requestCount)

        repository.loadNextPage()
        assertEquals(2, server.requestCount)
    }

    @Test
    fun refreshReplacesItemsOnSuccess() = runTest {
        server.enqueue(pageResponse(ids = listOf("a1", "a2"), nextPage = "2", total = 2))
        server.enqueue(pageResponse(ids = listOf("fresh-1"), nextPage = null, total = 1))

        repository.ensureLoaded()
        assertEquals(listOf("a1", "a2"), repository.feedState.value.items.map { it.id })

        repository.refresh()
        val state = repository.feedState.value
        assertEquals(listOf("fresh-1"), state.items.map { it.id })
        assertFalse(state.isRefreshing)
        assertFalse(state.hasMore)
        assertNull(state.errorMessage)
    }

    @Test
    fun refreshKeepsExistingItemsAndSetsErrorOnFailure() = runTest {
        server.enqueue(pageResponse(ids = listOf("a1", "a2"), nextPage = null, total = 2))
        server.enqueue(MockResponse().setResponseCode(500).setBody("""{"message":"Server down"}"""))

        repository.ensureLoaded()
        repository.refresh()

        val state = repository.feedState.value
        assertEquals(listOf("a1", "a2"), state.items.map { it.id })
        assertFalse(state.isRefreshing)
        assertFalse(state.isSessionExpired)
        assertNotNull(state.errorMessage)
    }

    @Test
    fun setSearchQuerySendsOriginalFileNameAndResetsWhenCleared() = runTest {
        server.enqueue(pageResponse(ids = listOf("a1", "a2"), nextPage = null, total = 2))
        server.enqueue(pageResponse(ids = listOf("vacation-1"), nextPage = null, total = 1))
        server.enqueue(pageResponse(ids = listOf("a1", "a2"), nextPage = null, total = 2))

        repository.ensureLoaded()
        val initialRequest = server.takeRequest()
        val initialBody = JsonParser.parseString(initialRequest.body.readUtf8()).asJsonObject
        assertFalse(initialBody.has("originalFileName"))

        repository.setSearchQuery("  vacation  ")
        val searchRequest = server.takeRequest()
        assertEquals("/api/search/metadata", searchRequest.path)
        val searchBody = JsonParser.parseString(searchRequest.body.readUtf8()).asJsonObject
        assertEquals("vacation", searchBody.get("originalFileName").asString)
        assertEquals("vacation", repository.feedState.value.activeQuery)
        assertEquals(listOf("vacation-1"), repository.feedState.value.items.map { it.id })

        repository.setSearchQuery("   ")
        val clearedRequest = server.takeRequest()
        assertEquals("/api/search/metadata", clearedRequest.path)
        val clearedBody = JsonParser.parseString(clearedRequest.body.readUtf8()).asJsonObject
        assertFalse(clearedBody.has("originalFileName"))
        assertEquals("", repository.feedState.value.activeQuery)
        assertEquals(listOf("a1", "a2"), repository.feedState.value.items.map { it.id })
    }

    @Test
    fun unauthorizedResponseMarksSessionExpired() = runTest {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"message":"Unauthorized"}"""))

        repository.ensureLoaded()

        val state = repository.feedState.value
        assertTrue(state.isSessionExpired)
        assertNotNull(state.errorMessage)
        assertFalse(state.isInitialLoading)
    }

    @Test
    fun logoutClearsCredentialsAndResetsFeedState() = runTest {
        server.enqueue(pageResponse(ids = listOf("a1", "a2"), nextPage = "2", total = 2))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"successful":true}"""))

        repository.ensureLoaded()
        assertEquals(2, repository.feedState.value.items.size)

        repository.logout()

        assertEquals(1, clearAccountCount)
        assertEquals(ImmichConnectionState.Disconnected, connectionState.value)
        assertEquals(ImmichFeedState(), repository.feedState.value)

        server.takeRequest() // initial search request
        val logoutRequest = server.takeRequest()
        assertEquals("POST", logoutRequest.method)
        assertEquals("/api/auth/logout", logoutRequest.path)
        assertEquals("Bearer $TEST_TOKEN", logoutRequest.getHeader("Authorization"))
    }

    private fun pageResponse(
        ids: List<String>,
        nextPage: String?,
        total: Int,
    ): MockResponse {
        val itemsJson = ids.joinToString(",") { id ->
            """{"id":"$id","type":"IMAGE","originalFileName":"$id.jpg","localDateTime":"2024-06-15T10:00:00Z"}"""
        }
        val nextPageJson = nextPage?.let { "\"$it\"" } ?: "null"
        return MockResponse()
            .setResponseCode(200)
            .setBody(
                """
                {
                  "assets": {
                    "total": $total,
                    "count": ${ids.size},
                    "nextPage": $nextPageJson,
                    "items": [$itemsJson]
                  }
                }
                """.trimIndent(),
            )
    }

    companion object {
        private const val TEST_TOKEN = "repo-test-token"
    }
}
