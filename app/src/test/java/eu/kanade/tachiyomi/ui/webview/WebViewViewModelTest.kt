package eu.kanade.tachiyomi.ui.webview

import eu.kanade.tachiyomi.network.AndroidCookieJar
import eu.kanade.tachiyomi.network.NetworkHelper
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class WebViewViewModelTest {

    private var clearance: String? = null

    private val cookies = mockk<AndroidCookieJar> {
        every { getCloudflareClearance(any()) } answers { clearance }
    }
    private val network = mockk<NetworkHelper> {
        every { cookieJar } returns cookies
        every { onCloudflareCleared(any()) } returns true
    }

    private fun viewModel() = WebViewViewModel(null, "https://source.com/list", mockk(), network)

    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a challenge that isn't completed yet doesn't count`() {
        viewModel().consumeNewClearance() shouldBe false
    }

    @Test
    fun `an empty clearance doesn't count`() {
        val viewModel = viewModel()
        clearance = ""

        viewModel.consumeNewClearance() shouldBe false
    }

    @Test
    fun `a rejected clearance that's still around doesn't count`() {
        clearance = "rejected"

        viewModel().consumeNewClearance() shouldBe false
    }

    @Test
    fun `a new clearance counts only once`() {
        clearance = "rejected"
        val viewModel = viewModel()
        clearance = "new"

        List(3) { viewModel.consumeNewClearance() } shouldBe listOf(true, false, false)
    }

    @Test
    fun `a new clearance tells what else failed on the site`() {
        val viewModel = viewModel()
        clearance = "new"
        val _ = viewModel.consumeNewClearance()

        verify(exactly = 1) { network.onCloudflareCleared("source.com") }
    }
}
