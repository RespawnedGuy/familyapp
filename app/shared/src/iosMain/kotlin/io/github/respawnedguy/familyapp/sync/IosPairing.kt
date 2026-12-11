package io.github.respawnedguy.familyapp.sync

import platform.Foundation.NSData
import kotlin.math.sqrt

/**
 * QR code drawing (CoreImage) and scanning (AVFoundation camera) live in the iOS app, in
 * PairingBridge.swift, because both need UIKit views or Swift-only types.
 */
interface NativePairing {
    /** Modules row by row, one byte each (1 = dark), without quiet zone; null if it cannot be drawn. */
    fun qrModules(text: String): NSData?

    /** Opens the camera scanner; calls back with the scanned text, or null if cancelled or not allowed. */
    fun scanQr(onResult: (String?) -> Unit)
}

/** [PairingPlatform] on iOS. A shared sync folder (Files app) comes later; pairing works without it. */
class IosPairing(private val native: NativePairing) : PairingPlatform {
    override fun qrCode(text: String): QrMatrix? {
        val modules = native.qrModules(text)?.toByteArray() ?: ByteArray(0)
        val size = sqrt(modules.size.toDouble()).toInt()
        return if (size > 0 && size * size == modules.size) {
            QrMatrix(size, BooleanArray(modules.size) { modules[it] != 0.toByte() })
        } else {
            null
        }
    }

    override fun scanQr(onResult: (String?) -> Unit) = native.scanQr(onResult)

    override fun pickFolder(onResult: (String?) -> Unit) = onResult(null)

    override fun describeFolder(reference: String): String = reference
}
