package com.canopyio.ui

import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.max

/** Two PNG images compared pixel by pixel, as 8-bit ARGB. */
internal class ImageComparison(actual: ByteArray, expected: ByteArray) {
    /** How the two images differ. */
    sealed class Difference {
        data class Size(val actual: Pixels, val expected: Pixels) : Difference() {
            override fun toString(): String =
                "drawn ${actual.width}x${actual.height}, approved ${expected.width}x${expected.height}"
        }

        data class Changed(val count: Int, val largest: Int) : Difference() {
            override fun toString(): String =
                "$count pixels differ, the largest channel by $largest of 255"
        }
    }

    private val actual = Pixels.of(actual)
    private val expected = Pixels.of(expected)

    /**
     * How the images differ, or `null` where every channel of every pixel is within [TOLERANCE].
     */
    val difference: Difference? by lazy {
        if (
            this.actual.width != this.expected.width || this.actual.height != this.expected.height
        ) {
            return@lazy Difference.Size(this.actual, this.expected)
        }

        if (this.actual.argb.contentEquals(this.expected.argb)) {
            return@lazy null
        }

        var count = 0
        var largest = 0

        for (index in this.actual.argb.indices) {
            val most = channelDifference(this.actual.argb[index], this.expected.argb[index])

            if (most > TOLERANCE) {
                count += 1
                largest = max(largest, most)
            }
        }

        if (count == 0) null else Difference.Changed(count, largest)
    }

    /**
     * The approved image dimmed, with every pixel that differs, or that only one of the two images
     * covers, in solid red, at the larger of the two sizes, as PNG bytes.
     */
    fun diffPng(): ByteArray {
        val width = max(actual.width, expected.width)
        val height = max(actual.height, expected.height)
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val mine = actual.at(x, y)
                val theirs = expected.at(x, y)
                val changed =
                    mine == null || theirs == null || channelDifference(mine, theirs) > TOLERANCE

                image.setRGB(x, y, if (changed) RED else dimmed(checkNotNull(theirs)))
            }
        }

        return png(image)
    }

    /** An image's pixels, row by row, each as `0xAARRGGBB`. */
    class Pixels(val width: Int, val height: Int, val argb: IntArray) {
        /** The pixel at `x`, `y`, or `null` outside the image. */
        fun at(x: Int, y: Int): Int? = if (x < width && y < height) argb[y * width + x] else null

        companion object {
            fun of(png: ByteArray): Pixels {
                val image =
                    checkNotNull(ImageIO.read(ByteArrayInputStream(png))) { "not a PNG image" }
                val width = image.width
                val height = image.height

                return Pixels(width, height, image.getRGB(0, 0, width, height, null, 0, width))
            }
        }
    }

    companion object {
        /**
         * How far a channel may differ, out of 255, before its pixel counts as changed: room for
         * the rendering differences between two machines drawing with the same tools.
         */
        const val TOLERANCE: Int = 2

        private const val RED: Int = 0xFFFF0000.toInt()

        /** The largest difference of one channel between two pixels. */
        private fun channelDifference(mine: Int, theirs: Int): Int {
            var most = 0

            for (shift in intArrayOf(0, 8, 16, 24)) {
                most = max(most, abs((mine ushr shift and 0xFF) - (theirs ushr shift and 0xFF)))
            }

            return most
        }

        /** `pixel` faded three quarters of the way to white, opaque. */
        private fun dimmed(pixel: Int): Int {
            var faded = 0xFF shl 24

            for (shift in intArrayOf(0, 8, 16)) {
                faded = faded or (((pixel ushr shift and 0xFF) + 3 * 255) / 4 shl shift)
            }

            return faded
        }

        private fun png(image: BufferedImage): ByteArray {
            val bytes = ByteArrayOutputStream()

            check(ImageIO.write(image, "png", bytes)) { "no PNG writer" }

            return bytes.toByteArray()
        }
    }
}
