package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.zip.ZipFile

data class AppReleaseMetadata(
    val buildRevision: Long = BuildConfig.VERSION_CODE.toLong(),
    val versionCode: Int = BuildConfig.VERSION_CODE,
    val versionName: String = BuildConfig.VERSION_NAME,
    val tagName: String = "v${BuildConfig.VERSION_NAME}",
    val dexSignatureChain: String = "",
    val releaseNotes: String = DEFAULT_RELEASE_NOTES,
    val downloadUrl: String = "",
    val hasValidOmniApkAsset: Boolean = false,
    val mandatory: Boolean = false,
    val publishedBy: String = "GitHub Releases",
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val buildTimestampMs: Long = BuildConfig.BUILD_TIMESTAMP_MS
) {
    val signatureList: List<String>
        get() = dexSignatureChain.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    val latestSignature: String
        get() = signatureList.lastOrNull().orEmpty()

    val forceUpdate: Boolean
        get() = mandatory

    companion object {
        const val GITHUB_OWNER = "marcussilvavaz"
        const val GITHUB_REPO = "AuraFamily"
        const val OMNI_APK_ASSET_NAME = "Omni.apk"
        const val GITHUB_RELEASES_LATEST_PAGE_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
        const val GITHUB_LATEST_RELEASE_API_URL = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
        const val GITHUB_DEFAULT_APK_DOWNLOAD_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest/download/$OMNI_APK_ASSET_NAME"

        const val LEGACY_GENERIC_OTA_PHRASE =
            "Atualização oficial OTA do aplicativo Omni (Organização Familiar & Finanças)."

        const val RELEASE_NOTES_SIMPLE =
            "• Navegação mais limpa em Compras e Diário Privado: removemos as sub-abas redundantes no topo e transformamos o Diário em tela dedicada com botão Voltar (mantendo o PIN/Biometria isolado).\n" +
            "• Blocos do Hub 100% funcionais e sincronizados na nuvem: agora a visibilidade e a ordem escolhidas em Perfil → Módulos & Meu Hub (incluindo o Finanças opcional no Hub) realmente reorganizam o Hub e acompanham seu perfil na nuvem.\n" +
            "• Pílula \"Recado (0)\" turbinada: agora você pode editar recados na hora, agendar data e horário de lembrete opcional e usar o banner \"Desfazer\" em 1 toque ao concluir ou remover um recado.\n" +
            "• Assistente Universal com memória curta e Saúde: faça perguntas de continuação (\"E só em alimentação?\", \"E amanhã?\") e consulte glicemia, pressão arterial, água de hoje, vacinas pendentes, contas a vencer e recados.\n" +
            "• Modularização interna dos componentes do Hub, Diário e Saúde para manter o aplicativo rápido, estável e fácil de evoluir."

        const val DEFAULT_RELEASE_NOTES = RELEASE_NOTES_SIMPLE

        fun formatReleaseNotesForUser(rawBody: String?): String =
            AppUpdateManager.formatReleaseNotesForUser(rawBody)
    }
}

data class AppUpdateUiState(
    val localVersionCode: Int = BuildConfig.VERSION_CODE,
    val localVersionName: String = BuildConfig.VERSION_NAME,
    val localBuildSignature: String = "",
    val localBuildTimestampMs: Long = BuildConfig.BUILD_TIMESTAMP_MS,
    val localApkSizeLabel: String = "",
    val localKnownRevision: Long = BuildConfig.VERSION_CODE.toLong(),
    val isRunningOnStudioPreview: Boolean = false,
    val remoteRelease: AppReleaseMetadata? = null,
    val isUpdateAvailable: Boolean = false,
    val hasValidGitHubApkAsset: Boolean = false,
    val isModalDismissedForSession: Boolean = false,
    val isCheckingOrPublishing: Boolean = false,
    val lastCheckStatusMessage: String = "Verificando GitHub Releases...",
    val customDownloadUrl: String = "",
    val justUpgradedBannerMessage: String? = null
) {
    /**
     * Only true when GitHub Releases responded with a strictly newer semantic version
     * AND a valid Omni.apk asset URL is confirmed ready for download.
     */
    val canTriggerUpdate: Boolean
        get() = isUpdateAvailable &&
            hasValidGitHubApkAsset &&
            remoteRelease != null &&
            remoteRelease.hasValidOmniApkAsset &&
            AppUpdateManager.isValidGitHubApkDownloadUrl(remoteRelease.downloadUrl)

    val showUpdateDialog: Boolean
        get() = canTriggerUpdate && !isModalDismissedForSession

    val isDownloading: Boolean
        get() = isCheckingOrPublishing
}

class AppUpdateManager(
    context: Context
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val localSignature: String = computeLocalApkSignature(appContext)
    private val localBuildTimestampMs: Long = BuildConfig.BUILD_TIMESTAMP_MS
    private val isStudioPreview: Boolean = isRunningOnEmulatorOrPreview()
    private val localApkSizeLabel: String = computeLocalApkSizeLabel(appContext)
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _uiState = MutableStateFlow(
        AppUpdateUiState(
            localVersionCode = BuildConfig.VERSION_CODE,
            localVersionName = BuildConfig.VERSION_NAME,
            localBuildSignature = localSignature,
            localBuildTimestampMs = localBuildTimestampMs,
            localApkSizeLabel = localApkSizeLabel,
            localKnownRevision = BuildConfig.VERSION_CODE.toLong(),
            isRunningOnStudioPreview = isStudioPreview,
            remoteRelease = null,
            isUpdateAvailable = false,
            hasValidGitHubApkAsset = false,
            customDownloadUrl = ""
        )
    )
    val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

    init {
        purgeAllLegacyCachedUpdateUrlsFromPrefs()
        ensureUpdateNotificationChannel()
        detectLocalApkUpgrade()
        checkGitHubReleaseInBackground(isManualCheck = false)
    }

    /**
     * Completely removes any legacy cached URLs (`tmpfiles.org`, `aistudio.google.com`,
     * `.run.app`, Google Drive, or old Firestore revision keys) from SharedPreferences
     * so an outdated link is never opened or shown.
     */
    fun purgeAllLegacyCachedUpdateUrlsFromPrefs() {
        prefs.edit()
            .remove(KEY_LEGACY_CUSTOM_DOWNLOAD_URL)
            .remove(KEY_LEGACY_LAST_UPLOADED_APK_SIG)
            .remove(KEY_LEGACY_LAST_UPLOADED_APK_URL)
            .remove(KEY_LEGACY_LOCAL_KNOWN_REVISION)
            .remove(KEY_LEGACY_SELF_PUBLISHED_REVISION)
            .remove(KEY_LEGACY_ACKNOWLEDGED_REVISION)
            .remove(KEY_PENDING_GITHUB_VERSION_NAME)
            .remove(KEY_PENDING_GITHUB_DOWNLOAD_URL)
            .apply()
    }

    /**
     * Clears any pending update state in memory and SharedPreferences when the GitHub release
     * is not strictly newer than the installed version.
     */
    fun clearPendingUpdateCache() {
        purgeAllLegacyCachedUpdateUrlsFromPrefs()
        _uiState.value = _uiState.value.copy(
            remoteRelease = null,
            isUpdateAvailable = false,
            hasValidGitHubApkAsset = false,
            customDownloadUrl = ""
        )
    }

    /**
     * Checks if the user just installed a newer APK over a previous one on this device.
     */
    private fun detectLocalApkUpgrade() {
        val previousRecordedVerName = prefs.getString(KEY_LAST_INSTALLED_VERSION_NAME, null)
        val previousRecordedVerCode = prefs.getInt(KEY_LAST_INSTALLED_VERSION_CODE, -1)

        val upgradedBySemanticVersion = !previousRecordedVerName.isNullOrBlank() &&
            isRemoteVersionStrictlyNewer(
                remoteTagOrVersion = BuildConfig.VERSION_NAME,
                installedVersionName = previousRecordedVerName
            )
        val upgradedByVersionCode = previousRecordedVerCode != -1 &&
            BuildConfig.VERSION_CODE > previousRecordedVerCode

        if (upgradedBySemanticVersion || upgradedByVersionCode) {
            prefs.edit()
                .putString(KEY_LAST_INSTALLED_SIGNATURE, localSignature)
                .putInt(KEY_LAST_INSTALLED_VERSION_CODE, BuildConfig.VERSION_CODE)
                .putString(KEY_LAST_INSTALLED_VERSION_NAME, BuildConfig.VERSION_NAME)
                .remove(KEY_DISMISSED_VERSION_NAME)
                .apply()
            _uiState.value = _uiState.value.copy(
                justUpgradedBannerMessage = "✅ Aplicativo atualizado com sucesso para a versão v${BuildConfig.VERSION_NAME}!"
            )
        } else if (previousRecordedVerName == null || previousRecordedVerCode == -1) {
            prefs.edit()
                .putString(KEY_LAST_INSTALLED_SIGNATURE, localSignature)
                .putInt(KEY_LAST_INSTALLED_VERSION_CODE, BuildConfig.VERSION_CODE)
                .putString(KEY_LAST_INSTALLED_VERSION_NAME, BuildConfig.VERSION_NAME)
                .apply()
        }
    }

    fun clearJustUpgradedBanner() {
        _uiState.value = _uiState.value.copy(justUpgradedBannerMessage = null)
    }

    /**
     * Called when Auth state changes; re-checks GitHub Releases only (no Firestore).
     */
    fun onAuthSessionChanged() {
        checkGitHubReleaseInBackground(isManualCheck = false)
    }

    /**
     * Evaluates a parsed GitHub Release metadata object against the currently installed version
     * using strict semantic version comparison (`major.minor.patch`) and `Omni.apk` asset validation.
     */
    internal fun evaluateGitHubRelease(
        ghRelease: AppReleaseMetadata?,
        installedVersionName: String = BuildConfig.VERSION_NAME,
        isManualCheck: Boolean = false
    ): Boolean {
        if (ghRelease == null) {
            if (isManualCheck) {
                _uiState.value = _uiState.value.copy(
                    isCheckingOrPublishing = false,
                    lastCheckStatusMessage = "Não foi possível consultar o GitHub Releases agora. Tente novamente em instantes."
                )
            }
            return false
        }

        val isStrictlyNewer = isRemoteVersionStrictlyNewer(
            remoteTagOrVersion = ghRelease.tagName.ifBlank { ghRelease.versionName },
            installedVersionName = installedVersionName
        )
        val hasValidAssetAndUrl = ghRelease.hasValidOmniApkAsset &&
            isValidGitHubApkDownloadUrl(ghRelease.downloadUrl)

        if (!isStrictlyNewer || !hasValidAssetAndUrl) {
            clearPendingUpdateCache()
            val statusMsg = if (!isStrictlyNewer) {
                "✅ Você já está na versão mais recente (v$installedVersionName)."
            } else {
                "Versão v${ghRelease.versionName} encontrada no GitHub, aguardando publicação do pacote ${AppReleaseMetadata.OMNI_APK_ASSET_NAME}."
            }
            _uiState.value = _uiState.value.copy(
                remoteRelease = null,
                isUpdateAvailable = false,
                hasValidGitHubApkAsset = false,
                customDownloadUrl = "",
                isCheckingOrPublishing = false,
                lastCheckStatusMessage = statusMsg
            )
            return false
        }

        val cleanNormalizedVersion = normalizeSemanticVersionString(ghRelease.versionName)
        val dismissedVersionName = prefs.getString(KEY_DISMISSED_VERSION_NAME, "").orEmpty()
        val shouldDismissModal = !isManualCheck &&
            (dismissedVersionName == cleanNormalizedVersion ||
                (_uiState.value.isModalDismissedForSession &&
                    _uiState.value.remoteRelease?.versionName == cleanNormalizedVersion))

        val verifiedRelease = ghRelease.copy(
            versionName = cleanNormalizedVersion,
            downloadUrl = ghRelease.downloadUrl.trim()
        )

        _uiState.value = _uiState.value.copy(
            remoteRelease = verifiedRelease,
            isUpdateAvailable = true,
            hasValidGitHubApkAsset = true,
            isModalDismissedForSession = shouldDismissModal,
            isCheckingOrPublishing = false,
            customDownloadUrl = verifiedRelease.downloadUrl,
            lastCheckStatusMessage = "🚀 Nova versão disponível no GitHub Releases: v${verifiedRelease.versionName}!"
        )

        if (!shouldDismissModal) {
            maybeSendSystemUpdateNotification(verifiedRelease)
        }
        return true
    }

    /**
     * Used by unit tests to verify update prompt behavior with a release payload.
     */
    internal fun handleRemoteReleaseForTesting(
        remote: AppReleaseMetadata,
        installedVersionNameOverride: String = BuildConfig.VERSION_NAME
    ) {
        evaluateGitHubRelease(
            ghRelease = remote,
            installedVersionName = installedVersionNameOverride,
            isManualCheck = false
        )
    }

    /**
     * Checks GitHub Releases (`https://api.github.com/repos/marcussilvavaz/AuraFamily/releases/latest`)
     * as the single source of truth for app updates.
     */
    private fun checkGitHubReleaseInBackground(
        isManualCheck: Boolean,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        backgroundScope.launch {
            var hasUpdate = false
            try {
                val ghRelease = fetchLatestGitHubRelease()
                hasUpdate = evaluateGitHubRelease(
                    ghRelease = ghRelease,
                    installedVersionName = BuildConfig.VERSION_NAME,
                    isManualCheck = isManualCheck
                )
            } catch (_: Exception) {
                if (isManualCheck) {
                    _uiState.value = _uiState.value.copy(
                        lastCheckStatusMessage = "Não foi possível conectar ao GitHub Releases. Verifique sua internet."
                    )
                }
            } finally {
                _uiState.value = _uiState.value.copy(isCheckingOrPublishing = false)
                val msg = _uiState.value.lastCheckStatusMessage
                if (onComplete != null) {
                    withContext(Dispatchers.Main) {
                        onComplete(hasUpdate, msg)
                    }
                }
            }
        }
    }

    private fun fetchLatestGitHubRelease(): AppReleaseMetadata? {
        return runCatching {
            val url = URL(AppReleaseMetadata.GITHUB_LATEST_RELEASE_API_URL)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 12000
                useCaches = false
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("User-Agent", "Omni-Android-Updater/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return@runCatching null
            }
            val bodyText = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            parseGitHubReleaseJson(bodyText, localSignature)
        }.getOrNull()
    }

    /**
     * Forces an immediate manual check exclusively against GitHub Releases (`/releases/latest`).
     */
    fun checkNow(onResult: ((Boolean, String) -> Unit)? = null) {
        _uiState.value = _uiState.value.copy(
            isCheckingOrPublishing = true,
            isModalDismissedForSession = false,
            lastCheckStatusMessage = "Verificando atualizações no GitHub Releases..."
        )
        checkGitHubReleaseInBackground(isManualCheck = true, onComplete = onResult)
    }

    fun dismissModalForSession() {
        val remote = _uiState.value.remoteRelease
        val mandatory = remote?.mandatory == true
        if (!mandatory) {
            if (remote != null && isRemoteVersionStrictlyNewer(remote.versionName, BuildConfig.VERSION_NAME)) {
                prefs.edit().putString(KEY_DISMISSED_VERSION_NAME, remote.versionName).apply()
            }
            _uiState.value = _uiState.value.copy(isModalDismissedForSession = true)
        }
    }

    fun reopenUpdateModal() {
        if (_uiState.value.canTriggerUpdate) {
            _uiState.value = _uiState.value.copy(isModalDismissedForSession = false)
        }
    }

    /**
     * Marks the current remote version as dismissed/acknowledged on this device.
     */
    fun acknowledgeCurrentRevisionOnThisDevice() {
        val remote = _uiState.value.remoteRelease
        if (remote != null) {
            prefs.edit().putString(KEY_DISMISSED_VERSION_NAME, remote.versionName).apply()
        }
        clearPendingUpdateCache()
        _uiState.value = _uiState.value.copy(
            isUpdateAvailable = false,
            hasValidGitHubApkAsset = false,
            isModalDismissedForSession = true,
            lastCheckStatusMessage = "✅ Versão confirmada neste aparelho."
        )
    }

    /**
     * Returns the suggested file name for exporting/downloading the compiled APK directly from the app.
     */
    fun suggestedApkFileName(): String {
        val cleanVer = BuildConfig.VERSION_NAME.replace(" ", "_")
        return "Omni-v$cleanVer-build-$localSignature.apk"
    }

    /**
     * Exports/saves the currently running compiled `.apk` binary (`applicationInfo.sourceDir`)
     * directly to the user-selected destination URI (via Storage Access Framework `CreateDocument`).
     */
    fun exportCurrentInstalledApkToUri(
        context: Context,
        destinationUri: Uri
    ): Result<String> {
        return runCatching {
            val sourceApkFile = File(context.applicationInfo.sourceDir)
            require(sourceApkFile.exists() && sourceApkFile.length() > 0L) {
                "Arquivo APK base não encontrado no dispositivo."
            }
            var totalBytes = 0L
            FileInputStream(sourceApkFile).use { input ->
                val output = context.contentResolver.openOutputStream(destinationUri)
                    ?: error("Não foi possível abrir o destino selecionado para gravação.")
                output.use { outStream ->
                    totalBytes = input.copyTo(outStream)
                    outStream.flush()
                }
            }
            val sizeMb = String.format(Locale.forLanguageTag("pt-BR"), "%.1f MB", totalBytes / (1024.0 * 1024.0))
            "✅ Instalador ${suggestedApkFileName()} ($sizeMb) salvo com sucesso!"
        }
    }

    /**
     * Shares the compiled `.apk` file directly via Android's native Share Sheet (`FileProvider`).
     */
    fun shareCurrentInstalledApk(context: Context): Result<String> {
        return runCatching {
            val sourceApkFile = File(context.applicationInfo.sourceDir)
            require(sourceApkFile.exists() && sourceApkFile.length() > 0L) {
                "Arquivo APK base não encontrado no dispositivo."
            }
            val exportDir = File(context.cacheDir, "apk_exports").apply { mkdirs() }
            exportDir.listFiles()?.forEach { it.delete() }

            val targetFile = File(exportDir, suggestedApkFileName())
            sourceApkFile.copyTo(targetFile, overwrite = true)

            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                targetFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, apkUri)
                putExtra(
                    Intent.EXTRA_SUBJECT,
                    "Instalador Omni v${BuildConfig.VERSION_NAME} (#$localSignature)"
                )
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Instalador atualizado do Omni — v${BuildConfig.VERSION_NAME} (Compilação #$localSignature)."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(
                shareIntent,
                "Salvar ou Enviar Instalador .APK (${suggestedApkFileName()})"
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            "Compartilhando instalador ${suggestedApkFileName()}..."
        }
    }

    /**
     * Returns true ONLY if a verified GitHub Releases APK URL is available.
     */
    fun hasValidExternalDownloadUrl(urlOverride: String? = null): Boolean {
        val candidate = urlOverride ?: _uiState.value.remoteRelease?.downloadUrl.orEmpty()
        return isValidGitHubApkDownloadUrl(candidate)
    }

    /**
     * Returns the verified GitHub Releases APK URL from the loaded release metadata,
     * or empty string if no valid GitHub release is loaded.
     */
    fun getEffectiveExternalDownloadUrl(urlOverride: String? = null): String {
        val release = _uiState.value.remoteRelease
        val candidate = when {
            !urlOverride.isNullOrBlank() -> urlOverride.trim()
            release != null && release.hasValidOmniApkAsset -> {
                release.downloadUrl.trim().ifBlank { AppReleaseMetadata.GITHUB_DEFAULT_APK_DOWNLOAD_URL }
            }
            else -> ""
        }
        return if (isValidGitHubApkDownloadUrl(candidate)) candidate else ""
    }

    /**
     * Opens ONLY a verified GitHub Releases APK download URL in the system browser.
     * Never opens any legacy site or placeholder URL.
     */
    fun openUpdateDownloadLink(context: Context, urlOverride: String? = null): Boolean {
        val targetUrl = getEffectiveExternalDownloadUrl(urlOverride)
        if (targetUrl.isBlank()) return false

        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun dismissUpdateDialog() {
        dismissModalForSession()
    }

    fun downloadAndInstallUpdate(context: Context, onMessage: (String) -> Unit) {
        val state = _uiState.value
        val remote = state.remoteRelease
        if (!state.canTriggerUpdate || remote == null) {
            onMessage("Nenhuma atualização válida do GitHub Releases disponível no momento.")
            return
        }

        val targetUrl = getEffectiveExternalDownloadUrl(remote.downloadUrl)
        if (targetUrl.isBlank()) {
            onMessage("O pacote ${AppReleaseMetadata.OMNI_APK_ASSET_NAME} ainda não está disponível nesta release do GitHub.")
            return
        }

        // Check unknown sources permission on Android 8.0+ (API 26+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canInstall = runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(true)
            if (!canInstall) {
                runCatching {
                    val intent = Intent(
                        android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    onMessage("Autorize 'Instalar apps desconhecidos' para atualizar o Omni diretamente.")
                    return
                }
            }
        }

        val verName = remote.versionName

        _uiState.value = _uiState.value.copy(
            isCheckingOrPublishing = true,
            lastCheckStatusMessage = "Baixando instalador Omni v$verName do GitHub Releases..."
        )
        onMessage("Baixando atualização Omni v$verName do GitHub Releases...")

        backgroundScope.launch {
            try {
                // Clean old .apk files before downloading
                val exportDir = File(context.cacheDir, "apk_exports").apply { mkdirs() }
                exportDir.listFiles()?.forEach { file ->
                    if (file.name.endsWith(".apk", ignoreCase = true)) {
                        runCatching { file.delete() }
                    }
                }
                context.getExternalFilesDir(null)?.let { extDir ->
                    File(extDir, "updates").listFiles()?.forEach { file ->
                        if (file.name.endsWith(".apk", ignoreCase = true)) {
                            runCatching { file.delete() }
                        }
                    }
                }

                val targetFile = File(exportDir, "Omni-update-v$verName.apk")
                val downloaded = downloadApkFollowingRedirects(targetUrl, targetFile)

                withContext(Dispatchers.Main) {
                    if (downloaded && targetFile.exists() && targetFile.length() > 100_000L) {
                        val apkUri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            targetFile
                        )
                        val installIntent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(apkUri, "application/vnd.android.package-archive")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(installIntent)
                        onMessage("Instalador Omni v$verName pronto! Confirme a instalação na tela.")
                    } else {
                        val opened = openUpdateDownloadLink(context, targetUrl)
                        if (opened) {
                            onMessage("Abrindo download oficial do GitHub Releases (Omni v$verName)...")
                        } else {
                            onMessage("Não foi possível baixar o APK do GitHub Releases.")
                        }
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    val opened = openUpdateDownloadLink(context, targetUrl)
                    if (opened) {
                        onMessage("Abrindo download oficial do GitHub Releases (v$verName)...")
                    } else {
                        onMessage("Erro ao baixar atualização do GitHub: ${e.localizedMessage ?: "verifique sua conexão"}")
                    }
                }
            } finally {
                _uiState.value = _uiState.value.copy(
                    isCheckingOrPublishing = false,
                    lastCheckStatusMessage = "Pronto (v${BuildConfig.VERSION_NAME} • Código ${BuildConfig.VERSION_CODE})"
                )
            }
        }
    }

    private fun downloadApkFollowingRedirects(startUrl: String, destinationFile: File): Boolean {
        return runCatching {
            var currentUrl = startUrl
            var redirects = 0
            while (redirects < 6) {
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15000
                    readTimeout = 60000
                    setRequestProperty("User-Agent", "Omni-Android-Updater/${BuildConfig.VERSION_NAME}")
                    setRequestProperty("Accept", "application/octet-stream, application/vnd.android.package-archive, */*")
                }
                val status = conn.responseCode
                if (status in 300..399) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank()) return@runCatching false
                    currentUrl = location
                    redirects++
                    continue
                }
                if (status !in 200..299) {
                    conn.disconnect()
                    return@runCatching false
                }
                conn.inputStream.use { input ->
                    destinationFile.outputStream().use { output ->
                        input.copyTo(output)
                        output.flush()
                    }
                }
                conn.disconnect()
                return@runCatching destinationFile.exists() && destinationFile.length() > 100_000L
            }
            false
        }.getOrDefault(false)
    }

    private fun ensureUpdateNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                UPDATE_CHANNEL_ID,
                "Atualizações do Aplicativo",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Avisa quando houver uma nova versão oficial disponível no GitHub Releases."
            }
            val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    private fun maybeSendSystemUpdateNotification(remote: AppReleaseMetadata) {
        val lastNotifiedVer = prefs.getString(KEY_LAST_NOTIFIED_VERSION_NAME, "").orEmpty()
        if (lastNotifiedVer == remote.versionName) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        prefs.edit().putString(KEY_LAST_NOTIFIED_VERSION_NAME, remote.versionName).apply()

        runCatching {
            val launchIntent = appContext.packageManager.getLaunchIntentForPackage(appContext.packageName)
            val pendingIntent = if (launchIntent != null) {
                PendingIntent.getActivity(
                    appContext,
                    9010,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                null
            }

            val notification = NotificationCompat.Builder(appContext, UPDATE_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("🚀 Nova versão disponível: v${remote.versionName}")
                .setContentText("Uma nova versão do Omni está disponível no GitHub Releases. Toque para atualizar.")
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText("Nova versão oficial v${remote.versionName} disponível no GitHub Releases.\n\n${remote.releaseNotes}")
                )
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .apply {
                    if (pendingIntent != null) {
                        setContentIntent(pendingIntent)
                    }
                }
                .build()

            NotificationManagerCompat.from(appContext).notify(9010, notification)
        }
    }

    companion object {
        private const val PREFS_NAME = "aura_app_update_prefs"
        private const val KEY_LAST_INSTALLED_SIGNATURE = "last_installed_signature"
        private const val KEY_LAST_INSTALLED_VERSION_CODE = "last_installed_version_code"
        private const val KEY_LAST_INSTALLED_VERSION_NAME = "last_installed_version_name"
        private const val KEY_LAST_NOTIFIED_VERSION_NAME = "last_notified_version_name"
        private const val KEY_DISMISSED_VERSION_NAME = "dismissed_version_name"

        // Legacy keys purged on startup so cached old URLs never trigger
        private const val KEY_LEGACY_CUSTOM_DOWNLOAD_URL = "custom_download_url"
        private const val KEY_LEGACY_LAST_UPLOADED_APK_SIG = "last_uploaded_apk_sig"
        private const val KEY_LEGACY_LAST_UPLOADED_APK_URL = "last_uploaded_apk_url"
        private const val KEY_LEGACY_LOCAL_KNOWN_REVISION = "local_known_revision"
        private const val KEY_LEGACY_SELF_PUBLISHED_REVISION = "self_published_revision"
        private const val KEY_LEGACY_ACKNOWLEDGED_REVISION = "acknowledged_revision"
        private const val KEY_PENDING_GITHUB_VERSION_NAME = "pending_github_version_name"
        private const val KEY_PENDING_GITHUB_DOWNLOAD_URL = "pending_github_download_url"

        private const val UPDATE_CHANNEL_ID = "aura_app_updates_channel"

        /**
         * Normalizes a version string or GitHub `tag_name` (e.g. `"v1.12.15"`, `"V1.13.2-b30"`, `" 1.13.2 "`)
         * into a list of numeric segments `[major, minor, patch]`.
         * Returns null if the input does not start with a valid numeric semantic version.
         */
        fun parseSemanticVersionParts(rawTagOrVersion: String?): List<Int>? {
            if (rawTagOrVersion.isNullOrBlank()) return null
            val cleaned = rawTagOrVersion
                .trim()
                .removePrefix("v")
                .removePrefix("V")
                .trim()
                .substringBefore('-')
                .substringBefore('+')
                .substringBefore('_')
                .substringBefore(' ')
                .trim()
            if (cleaned.isBlank()) return null

            val rawSegments = cleaned.split('.')
            if (rawSegments.isEmpty()) return null
            val numericSegments = mutableListOf<Int>()
            for (seg in rawSegments) {
                val digits = seg.trim()
                if (digits.isEmpty()) return null
                val parsed = digits.toIntOrNull() ?: return null
                if (parsed < 0) return null
                numericSegments.add(parsed)
            }
            while (numericSegments.size < 3) {
                numericSegments.add(0)
            }
            return numericSegments
        }

        /**
         * Returns a clean `"major.minor.patch"` string from a raw tag or version string.
         */
        fun normalizeSemanticVersionString(rawTagOrVersion: String?): String {
            val parts = parseSemanticVersionParts(rawTagOrVersion) ?: return ""
            return parts.take(3).joinToString(".")
        }

        /**
         * Compares `remoteTagOrVersion` against `installedVersionName` segment by segment (major, minor, patch as Int).
         * Returns:
         * - `> 0` if remote is strictly greater than installed
         * - `0` if equal or unparseable
         * - `< 0` if remote is older than installed
         */
        fun compareSemanticVersions(
            remoteTagOrVersion: String?,
            installedVersionName: String? = BuildConfig.VERSION_NAME
        ): Int {
            val remoteParts = parseSemanticVersionParts(remoteTagOrVersion) ?: return 0
            val localParts = parseSemanticVersionParts(installedVersionName) ?: return 0
            val maxLen = maxOf(remoteParts.size, localParts.size, 3)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val l = localParts.getOrElse(i) { 0 }
                if (r != l) {
                    return r.compareTo(l)
                }
            }
            return 0
        }

        /**
         * Returns `true` ONLY when the GitHub `tag_name` / version is STRICTLY GREATER (`>`)
         * than `installedVersionName` (`BuildConfig.VERSION_NAME`).
         * Examples:
         * - `v1.12.15` vs `1.12.15` -> `false`
         * - `v1.12.15` vs `1.13.2` -> `false`
         * - `v1.13.2` vs `1.13.1` -> `true`
         */
        fun isRemoteVersionStrictlyNewer(
            remoteTagOrVersion: String?,
            installedVersionName: String = BuildConfig.VERSION_NAME
        ): Boolean {
            return compareSemanticVersions(remoteTagOrVersion, installedVersionName) > 0
        }

        /**
         * Validates that a download URL points strictly to the configured GitHub repository release APK asset.
         */
        fun isValidGitHubApkDownloadUrl(url: String?): Boolean {
            if (url.isNullOrBlank()) return false
            val trimmed = url.trim()
            val lower = trimmed.lowercase(Locale.US)
            if (!lower.startsWith("https://")) return false
            val isOfficialRepoUrl = lower.startsWith(
                "https://github.com/${AppReleaseMetadata.GITHUB_OWNER.lowercase(Locale.US)}/${AppReleaseMetadata.GITHUB_REPO.lowercase(Locale.US)}/releases/"
            )
            val isGitHubObjectsUrl = lower.startsWith("https://objects.githubusercontent.com/")
            val endsWithApk = lower.substringBefore('?').endsWith(".apk")
            return (isOfficialRepoUrl || isGitHubObjectsUrl) && endsWithApk
        }

        /**
         * Parses the JSON response from `https://api.github.com/repos/<owner>/<repo>/releases/latest`.
         * Extracts `tag_name`, checks `assets` for a valid `Omni.apk` asset (`browser_download_url`
         * or strict fallback to `https://github.com/<owner>/<repo>/releases/latest/download/Omni.apk`),
         * and returns `AppReleaseMetadata`.
         */
        fun parseGitHubReleaseJson(
            bodyText: String,
            localSignature: String = ""
        ): AppReleaseMetadata? {
            return runCatching {
                val json = JSONObject(bodyText)
                if (json.optBoolean("draft", false)) return@runCatching null

                val rawTagName = json.optString("tag_name", "").trim()
                val normalizedVersion = normalizeSemanticVersionString(rawTagName)
                if (normalizedVersion.isBlank()) return@runCatching null

                val releaseBody = json.optString("body", "").trim()
                val bodyCodeMatch = Regex("""VERSION_CODE\s*:\s*(\d+)""", RegexOption.IGNORE_CASE).find(releaseBody)
                val remoteVersionCode = bodyCodeMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
                    ?: BuildConfig.VERSION_CODE

                var foundOmniApkAsset = false
                var resolvedApkUrl = ""
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val assetName = asset.optString("name", "").trim()
                        val assetState = asset.optString("state", "uploaded").trim()
                        val browserUrl = asset.optString("browser_download_url", "").trim()
                        val isOmniApk = assetName.equals(AppReleaseMetadata.OMNI_APK_ASSET_NAME, ignoreCase = true) ||
                            assetName.endsWith(".apk", ignoreCase = true)
                        if (isOmniApk && !assetState.equals("starter", ignoreCase = true)) {
                            foundOmniApkAsset = true
                            resolvedApkUrl = if (isValidGitHubApkDownloadUrl(browserUrl)) {
                                browserUrl
                            } else {
                                AppReleaseMetadata.GITHUB_DEFAULT_APK_DOWNLOAD_URL
                            }
                            if (assetName.equals(AppReleaseMetadata.OMNI_APK_ASSET_NAME, ignoreCase = true)) {
                                break
                            }
                        }
                    }
                }

                val cleanNotes = formatReleaseNotesForUser(releaseBody)

                AppReleaseMetadata(
                    buildRevision = remoteVersionCode.toLong(),
                    versionCode = remoteVersionCode,
                    versionName = normalizedVersion,
                    tagName = rawTagName,
                    dexSignatureChain = localSignature,
                    releaseNotes = cleanNotes,
                    downloadUrl = resolvedApkUrl,
                    hasValidOmniApkAsset = foundOmniApkAsset,
                    mandatory = false,
                    publishedBy = "GitHub Releases",
                    updatedAtEpochMs = System.currentTimeMillis(),
                    buildTimestampMs = System.currentTimeMillis()
                )
            }.getOrNull()
        }

        /**
         * Formata o corpo bruto da GitHub Release para exibição amigável ao usuário:
         * remove linhas técnicas como `VERSION_CODE:...`, remove a frase genérica antiga de OTA
         * quando isolada ou misturada, normaliza marcadores (`- ` / `* ` -> `• `) e faz fallback
         * para `DEFAULT_RELEASE_NOTES` apenas se o texto resultante ficar vazio.
         */
        fun formatReleaseNotesForUser(rawBody: String?): String {
            if (rawBody.isNullOrBlank()) {
                return AppReleaseMetadata.DEFAULT_RELEASE_NOTES
            }
            val cleanedLines = rawBody
                .replace("\r\n", "\n")
                .lines()
                .map { it.trim() }
                .filterNot { line ->
                    line.startsWith("VERSION_CODE:", ignoreCase = true) ||
                        line.matches(Regex("""^VERSION_CODE\s*:.*$""", RegexOption.IGNORE_CASE)) ||
                        line.equals(AppReleaseMetadata.LEGACY_GENERIC_OTA_PHRASE, ignoreCase = true) ||
                        line.startsWith("Atualização oficial OTA do aplicativo Omni", ignoreCase = true)
                }
                .map { line ->
                    when {
                        line.startsWith("- ") -> "• " + line.removePrefix("- ").trim()
                        line.startsWith("* ") -> "• " + line.removePrefix("* ").trim()
                        line.startsWith("•") && !line.startsWith("• ") -> "• " + line.removePrefix("•").trim()
                        else -> line
                    }
                }

            val collapsed = buildList {
                var previousBlank = true
                for (line in cleanedLines) {
                    if (line.isBlank()) {
                        if (!previousBlank) {
                            add("")
                            previousBlank = true
                        }
                    } else {
                        add(line)
                        previousBlank = false
                    }
                }
            }.joinToString("\n").trim()

            return collapsed.ifBlank { AppReleaseMetadata.DEFAULT_RELEASE_NOTES }
        }

        fun computeLocalApkSizeLabel(context: Context): String {
            return runCatching {
                val file = File(context.applicationInfo.sourceDir)
                if (file.exists() && file.length() > 0L) {
                    val mb = file.length() / (1024.0 * 1024.0)
                    String.format(Locale.forLanguageTag("pt-BR"), "%.1f MB", mb)
                } else {
                    "APK Local"
                }
            }.getOrDefault("APK Local")
        }

        /**
         * Detects if the app is running inside the AI Studio Streaming Emulator / virtual device preview
         * vs a physical Android smartphone/tablet.
         */
        fun isRunningOnEmulatorOrPreview(): Boolean {
            val fingerprint = Build.FINGERPRINT.lowercase(Locale.US)
            val model = Build.MODEL.lowercase(Locale.US)
            val manufacturer = Build.MANUFACTURER.lowercase(Locale.US)
            val brand = Build.BRAND.lowercase(Locale.US)
            val device = Build.DEVICE.lowercase(Locale.US)
            val product = Build.PRODUCT.lowercase(Locale.US)
            val hardware = Build.HARDWARE.lowercase(Locale.US)

            return fingerprint.startsWith("generic") ||
                fingerprint.startsWith("unknown") ||
                model.contains("google_sdk") ||
                model.contains("emulator") ||
                model.contains("android sdk built for") ||
                model.contains("sdk_gphone") ||
                manufacturer.contains("genymotion") ||
                (brand.startsWith("generic") && device.startsWith("generic")) ||
                product.contains("sdk") ||
                product.contains("emulator") ||
                hardware.contains("goldfish") ||
                hardware.contains("ranchu") ||
                hardware.contains("cuttlefish")
        }

        /**
         * Computes an 8-character uppercase hex signature from the compiled APK's `classes.dex`
         * and `resources.arsc` CRC-32 checksums + `BuildConfig.VERSION_CODE`.
         */
        fun computeLocalApkSignature(context: Context): String {
            return runCatching {
                val apkPath = context.applicationInfo.sourceDir
                var combinedHash = BuildConfig.VERSION_CODE.toLong() * 31L
                ZipFile(apkPath).use { zip ->
                    val trackedEntries = listOf(
                        "classes.dex",
                        "classes2.dex",
                        "classes3.dex",
                        "resources.arsc",
                        "AndroidManifest.xml"
                    )
                    for (entryName in trackedEntries) {
                        val entry = zip.getEntry(entryName)
                        if (entry != null) {
                            combinedHash = (combinedHash * 31L) xor entry.crc xor entry.size
                        }
                    }
                }
                val positive32 = (combinedHash and 0xFFFFFFFFL)
                String.format(Locale.US, "%08X", positive32)
            }.getOrDefault("V${BuildConfig.VERSION_CODE}00000")
        }
    }
}
