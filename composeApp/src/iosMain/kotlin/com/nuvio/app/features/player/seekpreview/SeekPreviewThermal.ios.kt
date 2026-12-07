package com.nuvio.app.features.player.seekpreview

import platform.Foundation.NSProcessInfo
import platform.Foundation.thermalState

// NSProcessInfoThermalState: 0 nominal, 1 fair, 2 serious, 3 critical.
internal actual fun seekPreviewThermalLevel(): Int = NSProcessInfo.processInfo.thermalState.value.toInt()
