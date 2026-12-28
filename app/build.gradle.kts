plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.umutyasa.avmizgin"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.umutyasa.avmizgin"
        minSdk = 26
        targetSdk = 34
        val run = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionCode = run
        versionName = "0.1.$run"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // "deneme" ayrı paket adıyla yan yana kurulur, asıl uygulamanın kayıtlarına erişemez.
    flavorDimensions += "kanal"
    productFlavors {
        create("asil") {
            dimension = "kanal"
            manifestPlaceholders["uygulamaAdi"] = "Av.Mizgin"
            buildConfigField("boolean", "DENEME", "false")
        }
        create("deneme") {
            dimension = "kanal"
            applicationIdSuffix = ".deneme"
            manifestPlaceholders["uygulamaAdi"] = "Av.Mizgin Deneme"
            buildConfigField("boolean", "DENEME", "true")
        }
    }
    // Hesap testleri hem bilgisayarda hem sanal telefonda çalışır; ikisinin metin ve tarih kuralları farklı olabiliyor.
    sourceSets {
        getByName("test").java.srcDir("src/ortakTest/java")
        getByName("androidTest").java.srcDir("src/ortakTest/java")
    }
    testOptions { unitTests.isReturnDefaultValues = true }
    signingConfigs {
        create("dev") {
            storeFile = file("dev.keystore")
            storePassword = "avmizgin"
            keyAlias = "dev"
            keyPassword = "avmizgin"
        }
    }
    buildTypes {
        debug { signingConfig = signingConfigs.getByName("dev") }
        release {
            signingConfig = signingConfigs.getByName("dev")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
}

tasks.named("preBuild") {
    doFirst { check(file("src/main/assets/kanun.db").exists()) { "Önce python3 tools/mevzuat_db.py çalıştırın" } }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.3")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test:runner:1.6.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
