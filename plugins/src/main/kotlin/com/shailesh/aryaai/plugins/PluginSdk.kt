package com.shailesh.aryaai.plugins

import com.shailesh.aryaai.core.AryaError
import com.shailesh.aryaai.core.AryaResult
import com.shailesh.aryaai.security.InputValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.TimeUnit

@Serializable
enum class PluginPermission {
    NETWORK_HTTPS,
    READ_DEVICE_INFO,
    CREATE_REMINDER,
    OPEN_WEB_URL,
    ACCESS_OAUTH_TOKEN
}

@Serializable
data class PluginManifest(
    val id: String,
    val name: String,
    val version: String,
    val minAryaVersionCode: Int = 1,
    val author: String,
    val description: String,
    val category: String,
    val endpointUrl: String? = null, // Declarative HTTPS adapter — NO arbitrary DEX code execution!
    val permissions: List<PluginPermission> = emptyList(),
    val requiresOAuth: Boolean = false,
    val signatureSha256: String? = null,
    val isBuiltIn: Boolean = false
)

@Serializable
data class PluginExecutionLog(
    val pluginId: String,
    val action: String,
    val success: Boolean,
    val message: String,
    val timestampMs: Long = System.currentTimeMillis()
)

interface AryaPlugin {
    val manifest: PluginManifest
    suspend fun execute(params: Map<String, String>): AryaResult<String>
}

object PluginCompatibilityChecker {
    fun validate(manifest: PluginManifest, currentAryaVersionCode: Int = 1): AryaResult<Unit> {
        if (manifest.id.isBlank() || !Regex("^[a-z0-9._-]{3,64}$").matches(manifest.id)) {
            return AryaResult.Failure(AryaError.Validation("Invalid plugin ID format: ${manifest.id}"))
        }
        if (manifest.name.isBlank()) return AryaResult.Failure(AryaError.Validation("Plugin name required."))
        if (manifest.minAryaVersionCode > currentAryaVersionCode) {
            return AryaResult.Failure(AryaError.Validation("Plugin requires ARYA versionCode >= ${manifest.minAryaVersionCode}."))
        }
        if (!manifest.isBuiltIn && manifest.endpointUrl != null) {
            val urlCheck = InputValidator.validateHttpsEndpoint(manifest.endpointUrl)
            if (urlCheck is AryaResult.Failure) return urlCheck
        }
        return AryaResult.Success(Unit)
    }
}

/**
 * Sandboxed declarative plugin executor: executes ONLY HTTPS webhook/REST adapters
 * with explicit permission checks. Never loads arbitrary DEX/JAR bytecode into the app.
 */
class PluginSandboxExecutor(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    suspend fun executeRemotePlugin(
        manifest: PluginManifest,
        grantedPermissions: Set<PluginPermission>,
        params: Map<String, String>
    ): AryaResult<String> = withContext(Dispatchers.IO) {
        if (PluginPermission.NETWORK_HTTPS !in grantedPermissions) {
            return@withContext AryaResult.Failure(
                AryaError.PermissionDenied("NETWORK_HTTPS", "Plugin '${manifest.name}' lacks NETWORK_HTTPS permission.")
            )
        }
        val endpoint = manifest.endpointUrl
            ?: return@withContext AryaResult.Failure(AryaError.Validation("Plugin has no configured HTTPS endpoint."))
        val validated = InputValidator.validateHttpsEndpoint(endpoint)
        if (validated is AryaResult.Failure) return@withContext validated

        val queryParams = params.entries.joinToString("&") {
            "${java.net.URLEncoder.encode(it.key, "UTF-8")}=${java.net.URLEncoder.encode(it.value, "UTF-8")}"
        }
        val finalUrl = if (queryParams.isNotEmpty()) {
            if (endpoint.contains("?")) "$endpoint&$queryParams" else "$endpoint?$queryParams"
        } else endpoint

        runCatching {
            val req = Request.Builder().url(finalUrl).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext AryaResult.Failure(AryaError.Network("Plugin HTTP ${resp.code}"))
                }
                AryaResult.Success(resp.body?.string().orEmpty().take(4000))
            }
        }.getOrElse { AryaResult.Failure(AryaError.Network("Plugin execution error: ${it.message}", it)) }
    }
}

class PluginRegistry(
    private val sandboxExecutor: PluginSandboxExecutor = PluginSandboxExecutor()
) {
    private val _catalog = MutableStateFlow<List<PluginManifest>>(BuiltInPlugins.defaultCatalog)
    val catalog: StateFlow<List<PluginManifest>> = _catalog.asStateFlow()

    private val _installedIds = MutableStateFlow<Set<String>>(
        BuiltInPlugins.defaultCatalog.filter { it.isBuiltIn }.map { it.id }.toSet()
    )
    val installedIds: StateFlow<Set<String>> = _installedIds.asStateFlow()

    private val _grantedPermissions = MutableStateFlow<Map<String, Set<PluginPermission>>>(
        BuiltInPlugins.defaultCatalog.associate { it.id to it.permissions.toSet() }
    )

    private val _executionLogs = MutableStateFlow<List<PluginExecutionLog>>(emptyList())
    val executionLogs: StateFlow<List<PluginExecutionLog>> = _executionLogs.asStateFlow()

    fun installCustom(manifest: PluginManifest): AryaResult<PluginManifest> {
        val check = PluginCompatibilityChecker.validate(manifest)
        if (check is AryaResult.Failure) return check
        _catalog.value = (_catalog.value.filterNot { it.id == manifest.id }) + manifest
        _installedIds.value = _installedIds.value + manifest.id
        _grantedPermissions.value = _grantedPermissions.value + (manifest.id to emptySet()) // Least privilege default
        log(manifest.id, "install", true, "Installed v${manifest.version} (grant permissions to enable network)")
        return AryaResult.Success(manifest)
    }

    /**
     * Imports a declarative JSON PluginManifest directly from a raw HTTPS URL
     * (e.g. GitHub raw link). Never executes arbitrary DEX/APK code.
     */
    suspend fun importFromManifestUrl(rawHttpsUrl: String): AryaResult<PluginManifest> = withContext(Dispatchers.IO) {
        val checkUrl = InputValidator.validateHttpsEndpoint(rawHttpsUrl)
        if (checkUrl is AryaResult.Failure) return@withContext checkUrl
        val client = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()
        runCatching {
            val req = Request.Builder().url(rawHttpsUrl.trim()).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext AryaResult.Failure(AryaError.Network("Manifest HTTP ${resp.code}"))
                val jsonText = resp.body?.string().orEmpty()
                val manifest = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
                    .decodeFromString<PluginManifest>(jsonText)
                installCustom(manifest)
            }
        }.getOrElse { AryaResult.Failure(AryaError.Validation("Invalid plugin manifest URL/JSON: ${it.message}")) }
    }

    fun installFromCatalog(pluginId: String): AryaResult<Unit> {
        val item = _catalog.value.firstOrNull { it.id == pluginId }
            ?: return AryaResult.Failure(AryaError.NotFound("Plugin not found: $pluginId"))
        _installedIds.value = _installedIds.value + item.id
        log(pluginId, "install", true, "Installed ${item.name}")
        return AryaResult.Success(Unit)
    }

    fun uninstall(pluginId: String) {
        _installedIds.value = _installedIds.value - pluginId
        _grantedPermissions.value = _grantedPermissions.value - pluginId
        log(pluginId, "uninstall", true, "Uninstalled")
    }

    fun togglePermission(pluginId: String, permission: PluginPermission, granted: Boolean) {
        val current = _grantedPermissions.value[pluginId].orEmpty()
        val updated = if (granted) current + permission else current - permission
        _grantedPermissions.value = _grantedPermissions.value + (pluginId to updated)
    }

    fun getGrantedPermissions(pluginId: String): Set<PluginPermission> =
        _grantedPermissions.value[pluginId].orEmpty()

    suspend fun runPlugin(pluginId: String, params: Map<String, String>): AryaResult<String> {
        if (pluginId !in _installedIds.value) {
            return AryaResult.Failure(AryaError.NotFound("Plugin '$pluginId' is not installed."))
        }
        val manifest = _catalog.value.firstOrNull { it.id == pluginId }
            ?: return AryaResult.Failure(AryaError.NotFound("Plugin manifest missing: $pluginId"))
        val perms = getGrantedPermissions(pluginId)
        val result = sandboxExecutor.executeRemotePlugin(manifest, perms, params)
        when (result) {
            is AryaResult.Success -> log(pluginId, "execute", true, "Completed (${result.data.length} chars)")
            is AryaResult.Failure -> log(pluginId, "execute", false, result.error.message)
        }
        return result
    }

    private fun log(id: String, action: String, ok: Boolean, msg: String) {
        _executionLogs.value = (listOf(PluginExecutionLog(id, action, ok, msg)) + _executionLogs.value).take(100)
    }
}

object BuiltInPlugins {
    val defaultCatalog: List<PluginManifest> = listOf(
        PluginManifest(
            id = "arya.weather.openmeteo",
            name = "Open-Meteo Weather",
            version = "1.0.0",
            author = "Shailesh Arya Developer",
            description = "Live weather, temperature, and rain forecast (no API key required).",
            category = "Information",
            endpointUrl = "https://api.open-meteo.com/v1/forecast",
            permissions = listOf(PluginPermission.NETWORK_HTTPS),
            isBuiltIn = true
        ),
        PluginManifest(
            id = "arya.wiki.research",
            name = "Wikipedia Research",
            version = "1.0.0",
            author = "Shailesh Arya Developer",
            description = "Instant encyclopedic summaries and fact checking.",
            category = "Research",
            endpointUrl = "https://en.wikipedia.org/api/rest_v1/page/summary/",
            permissions = listOf(PluginPermission.NETWORK_HTTPS),
            isBuiltIn = true
        ),
        PluginManifest(
            id = "arya.dictionary.free",
            name = "English Dictionary",
            version = "1.0.0",
            author = "Shailesh Arya Developer",
            description = "Word meanings, phonetics, and pronunciation lookup.",
            category = "Education",
            endpointUrl = "https://api.dictionaryapi.dev/api/v2/entries/en/",
            permissions = listOf(PluginPermission.NETWORK_HTTPS),
            isBuiltIn = true
        ),
        PluginManifest(
            id = "arya.google.calendar.oauth",
            name = "Google Calendar Connector",
            version = "1.0.0",
            author = "Shailesh Arya Developer",
            description = "Connect Google account via OAuth 2.0 PKCE to read upcoming events.",
            category = "Productivity",
            endpointUrl = "https://www.googleapis.com/calendar/v3/calendars/primary/events",
            permissions = listOf(PluginPermission.NETWORK_HTTPS, PluginPermission.ACCESS_OAUTH_TOKEN),
            requiresOAuth = true,
            isBuiltIn = false
        ),
        PluginManifest(
            id = "arya.custom.webhook",
            name = "Custom HTTPS Webhook",
            version = "1.0.0",
            author = "Community",
            description = "Trigger your own automation webhook safely over HTTPS.",
            category = "Automation",
            permissions = listOf(PluginPermission.NETWORK_HTTPS),
            isBuiltIn = false
        )
    )
}

/**
 * OAuth 2.0 PKCE helper (RFC 7636) for secure third-party account connections.
 */
object OAuthPkceHelper {
    data class PkceSession(val codeVerifier: String, val codeChallenge: String, val state: String)

    fun createSession(): PkceSession {
        val random = SecureRandom()
        val verifierBytes = ByteArray(32).also { random.nextBytes(it) }
        val stateBytes = ByteArray(16).also { random.nextBytes(it) }
        val encoder = Base64.getUrlEncoder().withoutPadding()
        val verifier = encoder.encodeToString(verifierBytes)
        val challenge = encoder.encodeToString(
            MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        )
        return PkceSession(verifier, challenge, encoder.encodeToString(stateBytes))
    }

    fun buildAuthUrl(
        authEndpoint: String,
        clientId: String,
        redirectUri: String,
        scopes: List<String>,
        session: PkceSession
    ): String {
        val enc = { v: String -> java.net.URLEncoder.encode(v, "UTF-8") }
        return "$authEndpoint?response_type=code" +
            "&client_id=${enc(clientId)}" +
            "&redirect_uri=${enc(redirectUri)}" +
            "&scope=${enc(scopes.joinToString(" "))}" +
            "&state=${enc(session.state)}" +
            "&code_challenge=${enc(session.codeChallenge)}" +
            "&code_challenge_method=S256"
    }
}
