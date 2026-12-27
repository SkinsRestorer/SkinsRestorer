plugins {
    id("sr.base-logic")
}

dependencies {
    compileOnly(libs.viabackwards) {
        isTransitive = false
    }
    compileOnly(libs.viaversion) {
        isTransitive = false
    }
    testImplementation(libs.viaversion)
    testImplementation(libs.viabackwards)
    testRuntimeOnly("io.netty:netty-transport:4.1.118.Final")
    testRuntimeOnly("io.netty:netty-codec:4.1.118.Final")
    testRuntimeOnly("com.google.guava:guava:33.4.8-jre")
}
