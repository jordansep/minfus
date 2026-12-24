package mihon.data.extension.service

import eu.kanade.tachiyomi.network.NetworkHelper
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.json.Json
import kotlinx.serialization.protobuf.ProtoBuf
import mihon.data.extension.model.NetworkExtensionStore
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Test

class ExtensionStoreServiceTest {

    private val requestedUrls = mutableListOf<String>()

    private val extensionList = NetworkExtensionStore.ExtensionList(
        listOf(
            NetworkExtensionStore.Extension(
                name = "Example",
                packageName = "org.example",
                resources = NetworkExtensionStore.Resources(apkUrl = "$STORE_URL/apk", iconUrl = "$STORE_URL/icon"),
                extensionLib = "1.5",
                versionCode = 3,
                versionName = "1.5.3",
                contentWarning = NetworkExtensionStore.ContentWarning.SAFE,
                sources = listOf(NetworkExtensionStore.Source(id = 7, name = "Example", language = "en")),
            ),
        ),
    )

    @Test
    fun `A list that came in the index gives the same extensions without another request`() = runTest {
        val service = createService(mapOf(STORE_URL to store(extensionList = extensionList)))
        val fetched = service.fetch(STORE_URL).getOrThrow()

        val extensions = service.getExtensions(fetched.store, fetched.extensionList).getOrThrow()
        requestedUrls shouldBe listOf(STORE_URL)

        extensions.map { it.pkgName } shouldBe listOf("org.example")
        extensions shouldBe service.getExtensions(fetched.store).getOrThrow()
    }

    @Test
    fun `A list kept apart from the index is still requested`() = runTest {
        val service = createService(
            mapOf(
                STORE_URL to store(extensionListUrl = LIST_URL),
                LIST_URL to ProtoBuf.encodeToByteArray(extensionList),
            ),
        )
        val fetched = service.fetch(STORE_URL).getOrThrow()

        val extensions = service.getExtensions(fetched.store, fetched.extensionList).getOrThrow()

        extensions.map { it.pkgName } shouldBe listOf("org.example")
        requestedUrls shouldBe listOf(STORE_URL, LIST_URL)
    }

    private fun store(
        extensionList: NetworkExtensionStore.ExtensionList? = null,
        extensionListUrl: String? = null,
    ): ByteArray = ProtoBuf.encodeToByteArray(
        NetworkExtensionStore(
            name = "Store",
            badgeLabel = "Store",
            signingKey = "key",
            contact = NetworkExtensionStore.Contact(website = STORE_URL, discord = null),
            iconUrl = null,
            extensionList = extensionList,
            extensionListUrl = extensionListUrl,
        ),
    )

    private fun createService(responses: Map<String, ByteArray>): ExtensionStoreService {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                requestedUrls += url
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("")
                    .body(responses.getValue(url).toResponseBody())
                    .build()
            }
            .build()
        val networkHelper = mockk<NetworkHelper> { every { this@mockk.client } returns client }
        return ExtensionStoreService(networkHelper, Json { ignoreUnknownKeys = true }, ProtoBuf)
    }

    private companion object {
        const val STORE_URL = "https://example.org/index.pb"
        const val LIST_URL = "https://example.org/list.pb"
    }
}
