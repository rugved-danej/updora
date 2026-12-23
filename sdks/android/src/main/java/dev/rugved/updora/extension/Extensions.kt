package dev.rugved.updora.extension

import android.content.Context
import androidx.compose.runtime.Composable
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dalvik.system.DexClassLoader
import dev.rugved.updora.core.ReleaseAsset
import dev.rugved.updora.core.UpdateConfig
import dev.rugved.updora.core.UpdateState
import dev.rugved.updora.core.UpdateStrings
import dev.rugved.updora.core.VersionComparator
import dev.rugved.updora.source.GitHubReleaseSource
import dev.rugved.updora.source.JsonReleaseSource
import dev.rugved.updora.source.ReleaseSource
import dev.rugved.updora.ui.UpdoraThemeSpec
import dev.rugved.updora.ui.UpdoraUiSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URLClassLoader
import java.util.ServiceLoader
import java.util.jar.JarFile

/**
 * Runtime context passed to every [UpdoraExtension], giving unrestricted access
 * to Android [androidContext], [config], [httpClient], live [state], and [extensionsDir].
 */
data class UpdoraExtensionContext(
    val androidContext: Context?,
    val config: UpdateConfig,
    val httpClient: OkHttpClient,
    val state: StateFlow<UpdateState>,
    val extensionsDir: File?
)

/**
 * Unrestricted extension contract for Updora.
 *
 * Implement only the hooks you need, or override everything:
 * - Supply custom [ReleaseSource], [VersionComparator], [UpdateStrings], or [UpdoraThemeSpec]
 * - Intercept or short-circuit check, download, install, and error lifecycle events
 * - Render custom Compose UI inside `UpdateSheetDialog` via [ExtraSheetContent]
 */
interface UpdoraExtension {
    val id: String
    val name: String get() = id
    val version: String get() = "1.0.0"

    fun onLoad(context: UpdoraExtensionContext) {}
    fun onUnload() {}

    fun provideReleaseSource(context: UpdoraExtensionContext): ReleaseSource? = null
    fun provideVersionComparator(context: UpdoraExtensionContext): VersionComparator? = null
    fun provideThemeSpec(context: UpdoraExtensionContext): UpdoraThemeSpec? = null
    fun provideStrings(context: UpdoraExtensionContext, current: UpdateStrings): UpdateStrings = current

    /** Return `false` to short-circuit Updora's built-in update check and handle it yourself. */
    suspend fun onBeforeCheck(context: UpdoraExtensionContext): Boolean = true

    /** Transform, replace, or return `null` to suppress an available release. */
    suspend fun onUpdateFound(context: UpdoraExtensionContext, release: ReleaseAsset): ReleaseAsset? = release

    /** Return `false` to handle downloading yourself. */
    suspend fun onBeforeDownload(context: UpdoraExtensionContext, release: ReleaseAsset): Boolean = true

    fun onDownloadProgress(context: UpdoraExtensionContext, downloadedBytes: Long, totalBytes: Long) {}

    /** Return `false` to handle installation yourself. */
    suspend fun onBeforeInstall(context: UpdoraExtensionContext, release: ReleaseAsset): Boolean = true

    fun onInstallCompleted(context: UpdoraExtensionContext, release: ReleaseAsset?) {}
    fun onError(context: UpdoraExtensionContext, error: Throwable) {}

    @Composable
    fun ExtraSheetContent(context: UpdoraExtensionContext) {}
}

/**
 * Manages runtime and folder-based Updora extensions.
 *
 * When [directory] is provided, Updora scans it for:
 * - `.updora.json` / `.json` declarative extension manifests
 * - `.jar` / `.apk` / `.dex` compiled extension modules (via `ServiceLoader` or `META-INF/updora-extension.txt`)
 */
class UpdoraExtensionHost(
    val directory: File? = null,
    initialExtensions: List<UpdoraExtension> = emptyList()
) {
    private val manualExtensions = initialExtensions.toMutableList()
    private val loadedFromDisk = mutableListOf<UpdoraExtension>()
    private val _extensions = MutableStateFlow<List<UpdoraExtension>>(manualExtensions.toList())
    val extensions: StateFlow<List<UpdoraExtension>> = _extensions.asStateFlow()

    fun register(extension: UpdoraExtension, context: UpdoraExtensionContext? = null) {
        manualExtensions.removeAll { it.id == extension.id }
        manualExtensions.add(extension)
        if (context != null) runCatching { extension.onLoad(context) }
        publish()
    }

    fun unregister(id: String) {
        manualExtensions.filter { it.id == id }.forEach { runCatching { it.onUnload() } }
        manualExtensions.removeAll { it.id == id }
        publish()
    }

    /** Scans [directory] and reloads all file-based extensions. */
    fun reload(context: UpdoraExtensionContext) {
        loadedFromDisk.forEach { runCatching { it.onUnload() } }
        loadedFromDisk.clear()

        val dir = directory
        if (dir != null) {
            if (!dir.exists()) dir.mkdirs()
            val files = dir.listFiles()?.sortedBy { it.name } ?: emptyList()
            for (file in files) {
                if (!file.isFile) continue
                val lower = file.name.lowercase()
                when {
                    lower.endsWith(".updora.json") || lower.endsWith(".json") -> {
                        parseJsonExtension(file)?.let { loadedFromDisk.add(it) }
                    }
                    lower.endsWith(".jar") || lower.endsWith(".apk") || lower.endsWith(".dex") -> {
                        loadedFromDisk.addAll(loadCompiledExtensions(file, context.androidContext))
                    }
                }
            }
        }

        val all = _extensions.value
        val next = (manualExtensions + loadedFromDisk).distinctBy { it.id }
        all.forEach { old -> if (next.none { it.id == old.id }) runCatching { old.onUnload() } }
        _extensions.value = next
        next.forEach { ext -> runCatching { ext.onLoad(context) } }
    }

    fun resolveReleaseSource(context: UpdoraExtensionContext): ReleaseSource? =
        _extensions.value.firstNotNullOfOrNull { runCatching { it.provideReleaseSource(context) }.getOrNull() }

    fun resolveVersionComparator(context: UpdoraExtensionContext): VersionComparator? =
        _extensions.value.firstNotNullOfOrNull { runCatching { it.provideVersionComparator(context) }.getOrNull() }

    fun resolveThemeSpec(context: UpdoraExtensionContext): UpdoraThemeSpec? =
        _extensions.value.firstNotNullOfOrNull { runCatching { it.provideThemeSpec(context) }.getOrNull() }

    fun resolveStrings(context: UpdoraExtensionContext, base: UpdateStrings): UpdateStrings =
        _extensions.value.fold(base) { acc, ext ->
            runCatching { ext.provideStrings(context, acc) }.getOrDefault(acc)
        }

    private fun publish() {
        _extensions.value = (manualExtensions + loadedFromDisk).distinctBy { it.id }
    }

    private fun parseJsonExtension(file: File): UpdoraExtension? = runCatching {
        val obj = JsonParser.parseString(file.readText()).asJsonObject
        val id = obj.get("id")?.asString?.takeIf { it.isNotBlank() } ?: file.nameWithoutExtension
        val name = obj.get("name")?.asString ?: id
        val version = obj.get("version")?.asString ?: "1.0.0"
        JsonDeclaredExtension(id = id, name = name, version = version, spec = obj)
    }.getOrNull()

    private fun loadCompiledExtensions(file: File, androidContext: Context?): List<UpdoraExtension> =
        runCatching {
            val parent = javaClass.classLoader
            val loader: ClassLoader = if (androidContext != null) {
                val optDir = File(androidContext.codeCacheDir, "updora_ext_opt").apply { mkdirs() }
                DexClassLoader(file.absolutePath, optDir.absolutePath, null, parent)
            } else {
                URLClassLoader(arrayOf(file.toURI().toURL()), parent)
            }

            val discovered = mutableListOf<UpdoraExtension>()
            ServiceLoader.load(UpdoraExtension::class.java, loader).forEach { discovered.add(it) }

            if (discovered.isEmpty() && file.name.endsWith(".jar", ignoreCase = true)) {
                JarFile(file).use { jar ->
                    val entry = jar.getJarEntry("META-INF/updora-extension.txt")
                    if (entry != null) {
                        jar.getInputStream(entry).bufferedReader().readLines()
                            .map { it.trim() }
                            .filter { it.isNotEmpty() && !it.startsWith("#") }
                            .forEach { className ->
                                val clazz = Class.forName(className, true, loader)
                                val instance = clazz.getDeclaredConstructor().newInstance()
                                if (instance is UpdoraExtension) discovered.add(instance)
                            }
                    }
                }
            }
            discovered
        }.getOrDefault(emptyList())
}

private class JsonDeclaredExtension(
    override val id: String,
    override val name: String,
    override val version: String,
    private val spec: JsonObject
) : UpdoraExtension {

    override fun provideReleaseSource(context: UpdoraExtensionContext): ReleaseSource? {
        val src = spec.getAsJsonObject("releaseSource") ?: return null
        val manifestUrl = src.get("manifestUrl")?.asString?.takeIf { it.isNotBlank() }
        if (manifestUrl != null) {
            return JsonReleaseSource(
                endpointUrl = manifestUrl,
                changelogUrl = src.get("changelogUrl")?.asString
            )
        }
        val github = src.getAsJsonObject("github") ?: return null
        val owner = github.get("owner")?.asString ?: return null
        val repo = github.get("repo")?.asString ?: return null
        return GitHubReleaseSource(owner = owner, repo = repo)
    }

    override fun provideThemeSpec(context: UpdoraExtensionContext): UpdoraThemeSpec? {
        val themeObj = spec.getAsJsonObject("theme") ?: return null
        return runCatching { UpdoraUiSpec.fromJson(themeObj.toString()) }.getOrNull()
    }

    override fun provideStrings(context: UpdoraExtensionContext, current: UpdateStrings): UpdateStrings {
        val s = spec.getAsJsonObject("strings") ?: return current
        return current.copy(
            updateAvailableTitle = s.get("updateAvailableTitle")?.asString ?: current.updateAvailableTitle,
            downloadingTitle = s.get("downloadingTitle")?.asString ?: current.downloadingTitle,
            readyToInstallTitle = s.get("readyToInstallTitle")?.asString ?: current.readyToInstallTitle,
            installingTitle = s.get("installingTitle")?.asString ?: current.installingTitle,
            installFailedTitle = s.get("installFailedTitle")?.asString ?: current.installFailedTitle,
            updateCompletedTitle = s.get("updateCompletedTitle")?.asString ?: current.updateCompletedTitle,
            downloadAction = s.get("downloadAction")?.asString ?: current.downloadAction,
            installAction = s.get("installAction")?.asString ?: current.installAction,
            cancelAction = s.get("cancelAction")?.asString ?: current.cancelAction
        )
    }

    override suspend fun onUpdateFound(context: UpdoraExtensionContext, release: ReleaseAsset): ReleaseAsset? {
        val webhook = spec.getAsJsonObject("webhook")?.get("onUpdateFoundUrl")?.asString
        if (!webhook.isNullOrBlank()) {
            runCatching {
                val url = webhook.replace("{version}", release.version)
                context.httpClient.newCall(Request.Builder().url(url).build()).execute().close()
            }
        }
        return release
    }
}
