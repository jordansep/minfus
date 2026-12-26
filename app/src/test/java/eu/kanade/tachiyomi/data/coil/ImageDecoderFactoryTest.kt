package eu.kanade.tachiyomi.data.coil

import coil3.decode.DataSource
import coil3.decode.Decoder
import coil3.decode.ImageSource
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import okio.Buffer
import okio.ByteString
import okio.ByteString.Companion.decodeHex
import okio.ByteString.Companion.encodeUtf8
import okio.FileSystem
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.util.system.ImageUtil
import java.io.InputStream

class ImageDecoderFactoryTest {

    // Finding the type this way opens a decoder
    @BeforeEach
    fun setUp() {
        mockkObject(ImageUtil)
        every { ImageUtil.findImageType(any<InputStream>()) } returns null
    }

    @AfterEach
    fun tearDown() {
        unmockkObject(ImageUtil)
    }

    @Test
    fun `a format Android decodes is left to it without opening a decoder`() {
        val jpeg = "ffd8ffe000104a464946".decodeHex()
        val png = "89504e470d0a1a0a0000000d49484452".decodeHex()
        val gif = "GIF89a".encodeUtf8()
        val webp = "524946460001000057454250".decodeHex()

        listOf(jpeg, png, gif, webp).forEach { createDecoder(it).shouldBeNull() }

        verify(exactly = 0) { val _ = ImageUtil.findImageType(any<InputStream>()) }
    }

    @Test
    fun `any other format still gets the app's decoder`() {
        every { ImageUtil.findImageType(any<InputStream>()) } returns ImageUtil.ImageType.AVIF

        createDecoder("0000001c6674797061766966".decodeHex()).shouldNotBeNull()
    }

    private fun createDecoder(image: ByteString): Decoder? {
        val source = ImageSource(source = Buffer().write(image), fileSystem = FileSystem.SYSTEM)
        return ImageDecoder.Factory().create(
            result = SourceFetchResult(source = source, mimeType = null, dataSource = DataSource.DISK),
            options = Options(context = mockk()),
            imageLoader = mockk(),
        )
    }
}
