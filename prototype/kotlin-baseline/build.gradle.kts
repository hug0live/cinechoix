plugins { kotlin("multiplatform") version "2.4.21" }
repositories { mavenCentral() }
kotlin {
    listOf(iosSimulatorArm64(), tvosSimulatorArm64()).forEach {
        it.binaries.framework { baseName = "CineChoixBaseline" }
    }
}
