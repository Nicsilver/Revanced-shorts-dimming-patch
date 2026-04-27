plugins {
    alias(libs.plugins.kotlin.jvm)
}

group = "app.revanced"
version = "1.0.0"

kotlin {
    jvmToolchain(17)
}

dependencies {
    compileOnly(libs.revanced.patcher)
}
