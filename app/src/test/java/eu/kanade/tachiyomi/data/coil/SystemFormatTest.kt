package eu.kanade.tachiyomi.data.coil

import io.kotest.matchers.shouldBe
import okio.Buffer
import okio.ByteString
import okio.ByteString.Companion.decodeHex
import okio.ByteString.Companion.encodeUtf8
import org.junit.jupiter.api.Test

class SystemFormatTest {

    @Test
    fun `formats Android decodes are recognised by their first bytes`() {
        startsWithSystemFormat("ffd8ffe000104a464946".decodeHex()) shouldBe true
        startsWithSystemFormat("89504e470d0a1a0a0000000d49484452".decodeHex()) shouldBe true
        startsWithSystemFormat("GIF87a".encodeUtf8()) shouldBe true
        startsWithSystemFormat("GIF89a".encodeUtf8()) shouldBe true
        startsWithSystemFormat("524946460001000057454250".decodeHex()) shouldBe true
    }

    @Test
    fun `formats that need the app's decoder are left to it`() {
        val avif = "0000001c6674797061766966".decodeHex()
        val heif = "000000186674797068656963".decodeHex()
        val jxlCodestream = "ff0a".decodeHex()
        val jxlContainer = "0000000c4a584c200d0a870a".decodeHex()
        val jp2 = "0000000c6a5020200d0a870a".decodeHex()

        listOf(avif, heif, jxlCodestream, jxlContainer, jp2).forEach { startsWithSystemFormat(it) shouldBe false }
    }

    @Test
    fun `cut off and unknown files are not taken for an image`() {
        val cutJpeg = "ffd8".decodeHex()
        val cutPng = "89504e47".decodeHex()
        val cutWebp = "5249464600010000".decodeHex()
        val wave = "524946460001000057415645".decodeHex()
        val html = "<html>".encodeUtf8()

        listOf(ByteString.EMPTY, cutJpeg, cutPng, cutWebp, wave, html)
            .forEach { startsWithSystemFormat(it) shouldBe false }
    }

    @Test
    fun `the image is still whole for the decoder that comes next`() {
        val jpeg = "ffd8ffe000104a464946".decodeHex()
        val source = Buffer().write(jpeg)

        source.startsWithSystemFormat() shouldBe true

        source.readByteString() shouldBe jpeg
    }

    private fun startsWithSystemFormat(image: ByteString) = Buffer().write(image).startsWithSystemFormat()
}
