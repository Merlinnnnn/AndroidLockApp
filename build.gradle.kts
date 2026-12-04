plugins {
    id("com.android.application") version "8.9.1" apply false
    id("org.jetbrains.kotlin.android") version "2.1.0" apply false
}

allprojects {
    layout.buildDirectory.set(file("${System.getProperty("user.home")}/.android_build_cache/${rootProject.name}/${project.name}"))
}

