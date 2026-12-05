@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.nuvio.app.features.details

import coil3.Image
import coil3.toBitmap
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.EncodedImageFormat
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.UIImage

/** Fork: Coil's picture as a UIImage for PosterFlight.swift (high-quality JPEG, a few ms). */
internal actual fun posterFlightPlatformImage(image: Image): Any? {
    val bitmap = image.toBitmap()
    val encoded = org.jetbrains.skia.Image.makeFromBitmap(bitmap).encodeToData(EncodedImageFormat.JPEG, 95) ?: return null
    val bytes = encoded.bytes
    if (bytes.isEmpty()) return null
    val data = bytes.usePinned { pinned ->
        NSData.create(bytes = pinned.addressOf(0), length = bytes.size.toULong())
    }
    return UIImage.imageWithData(data)
}
