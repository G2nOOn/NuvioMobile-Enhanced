package com.nuvio.app.core.build

import platform.Foundation.NSBundle

actual object ForkBuildInfo {
    // publish-ipa renames TEST builds to "Nuvio TEST" with the bundle id com.nuvio.media.test.
    actual val isTestBuild: Boolean by lazy {
        val bundle = NSBundle.mainBundle
        val id = bundle.bundleIdentifier.orEmpty()
        val name = (bundle.objectForInfoDictionaryKey("CFBundleDisplayName") as? String).orEmpty()
        id.endsWith(".test") || name.contains("TEST")
    }
}
