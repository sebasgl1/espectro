plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "io.github.sebasgl1.espectro"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.sebasgl1.espectro"
        minSdk = 26
        targetSdk = 35
        versionCode = (findProperty("codigoPrueba") as String?)?.toInt() ?: 2 // codigoPrueba: solo para probar la actualización
        versionName = "0.2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Llave fija para que cada versión nueva se instale encima de la anterior sin perder datos
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

// El juego vive una sola vez, en /index.html. Aquí se copia a la app con las letras incluidas, para jugar sin internet.
abstract class CopiarJuego : DefaultTask() {
    @get:InputFile abstract val origen: RegularFileProperty
    @get:OutputDirectory abstract val destino: DirectoryProperty

    @TaskAction fun copiar() {
        val html = origen.get().asFile.readText()
        val listo = html.replace(Regex("https://fonts\\.googleapis\\.com/[^\"]+"), "letras.css")
        check(listo != html) { "index.html ya no enlaza las letras de Google: revisar este paso" }
        destino.get().asFile.resolve("index.html").writeText(listo)
    }
}
val copiarJuego = tasks.register<CopiarJuego>("copiarJuego") {
    origen.set(rootProject.file("index.html"))
}
androidComponents.onVariants { it.sources.assets?.addGeneratedSourceDirectory(copiarJuego, CopiarJuego::destino) }

dependencies {
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
}
