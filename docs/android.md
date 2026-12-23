# Android Integration Guide

Complete guide for adding Updora to any Jetpack Compose app (`minSdk 26`, Kotlin `2.4+`, AGP `9+`).

## 1. Add the Dependency

In `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}
```

In `app/build.gradle.kts`:

```kotlin
dependencies {
    implementation("com.github.rugved-danej:updora:v1.1.0")
}
```

## 2. Manifest & `FileProvider`

Add these permissions to `AndroidManifest.xml`:

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
<uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />
```

If you use `InstallStrategy.BROWSER_HANDOFF`, you can drop `REQUEST_INSTALL_PACKAGES`.

Register `FileProvider` inside `<application>`:

```xml
<provider
    android:name="androidx.core.content.FileProvider"
    android:authorities="${applicationId}.files"
    android:exported="false"
    android:grantUriPermissions="true">
    <meta-data
        android:name="android.support.FILE_PROVIDER_PATHS"
        android:resource="@xml/file_paths" />
</provider>
```

Create `res/xml/file_paths.xml`:

```xml
<paths>
    <cache-path name="updora_cache" path="updater/" />
</paths>
```

> If `updater/` is missing, `UpdateInstaller` catches the error and tells you exactly what line to add.

## 3. Initialize in `Application.onCreate()`

Initializing once in your `Application` class ensures background `WorkManager` checks still have access to your repository after the OS restarts the process:

```kotlin
class MyApp : Application() {
    lateinit var updater: UpdateController
        private set

    override fun onCreate() {
        super.onCreate()
        updater = Updora.github(
            context = this,
            owner = "your-user",
            repo = "your-repo",
            currentVersion = BuildConfig.VERSION_NAME,
            appName = "My App"
        )
    }
}
```

## 4. Show Top In-App Notification, Floating Dock & Update Dialog

```kotlin
val state by app.updater.state.collectAsState()
var showDialog by remember { mutableStateOf(false) }
var showTopNotif by remember { mutableStateOf(true) }

LaunchedEffect(Unit) {
    if (!app.updater.handleIntent(intent) { showDialog = true }) {
        app.updater.checkOnLaunchIfEnabled()
    }
}

UpdateInAppNotification(
    visible = showTopNotif && state.hasUpdate && !showDialog,
    state = state,
    onClick = { showTopNotif = false; showDialog = true },
    onDismiss = { showTopNotif = false }
)

UpdateFloatingDock(
    state = if (!showDialog) state else null,
    onClick = { showDialog = true },
    onCancelDownload = { app.updater.cancelDownload() }
)

if (showDialog) {
    UpdateSheetDialog(
        state = state,
        appName = "My App",
        expectsUpdate = state.hasUpdate,
        onDownload = { ignoreMetered -> app.updater.downloadUpdate(ignoreMetered) },
        onInstall = { app.updater.installUpdate() },
        onRetry = { app.updater.downloadUpdate(ignoreMeteredCheck = true) },
        onRetryCheck = { app.updater.checkForUpdate(autoTriggered = false) },
        onLoadOlder = { app.updater.loadOlderChangelog() },
        onDismissMetered = { app.updater.dismissMeteredWarning() },
        onCancelDownload = { app.updater.cancelDownload() },
        onMinimize = { showDialog = false },
        onDismiss = {
            app.updater.resetOlderChangelog()
            showDialog = false
        }
    )
}
```

Customize sounds, localization strings, or load folder-based extensions (`UpdoraExtensionHost`):

```kotlin
val updater = Updora.github(
    context = this,
    owner = "your-user",
    repo = "your-repo",
    currentVersion = BuildConfig.VERSION_NAME,
    appName = "My App"
) { config ->
    config.copy(
        sounds = UpdateSoundConfig(
            updateAvailableRes = R.raw.update_chime,
            updateCompletedRes = R.raw.update_done
        ),
        strings = UpdateStrings(updateAvailableTitle = "Update available"),
        extensionsDirectory = File(filesDir, "updora-extensions")
    )
}
```

## 5. Custom Themes

```kotlin
// Default OLED obsidian + white
UpdoraTheme(colors = UpdoraColors.obsidian()) { ... }

// Clean light theme
UpdoraTheme(colors = UpdoraColors.light()) { ... }

// Custom accent color on obsidian
UpdoraTheme(colors = UpdoraColors.obsidian(accent = Color(0xFF22C55E))) { ... }

// Inherit your host app's Material 3 ColorScheme
UpdoraTheme(colors = UpdoraColors.fromMaterialScheme(MaterialTheme.colorScheme)) { ... }
```

## 6. Custom Release Backend

Use `Updora.manifest(...)` for any static JSON host or implement `ReleaseSource`:

```kotlin
class MyApiSource : ReleaseSource {
    override suspend fun fetchLatestRelease(
        client: OkHttpClient,
        channel: ReleaseChannel,
        currentVersion: String,
        comparator: VersionComparator
    ): UpdateCheckResult {
        // Fetch from your server and return Available / UpToDate / Failed
        return UpdateCheckResult.UpToDate
    }
}
```

## 7. R8 / ProGuard

Updora ships `consumer-rules.pro` automatically, so no extra rules are required in most projects.

## 8. Install Strategies

| Strategy | Behavior | Permission Needed |
|---|---|---|
| `PACKAGE_INSTALLER_SESSION` | **Default.** Streams directly into Android `PackageInstaller.Session` with zero APK storage in app data and built-in status receiver | `REQUEST_INSTALL_PACKAGES` |
| `SYSTEM_INSTALLER` | Standard Android package installer via `FileProvider` | `REQUEST_INSTALL_PACKAGES` |
| `BROWSER_HANDOFF` | Opens download URL in the system browser | None |
