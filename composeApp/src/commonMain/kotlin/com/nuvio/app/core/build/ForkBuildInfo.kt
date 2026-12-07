package com.nuvio.app.core.build

/** Fork: which app this is. TEST builds ("Nuvio TEST", com.nuvio.media.test) get fuller debugging. */
expect object ForkBuildInfo {
    val isTestBuild: Boolean
}
