package com.example.calls

import com.example.data.local.PreferencesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.ConnectException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

data class TurnEndpoint(
    val uri: String,
    val scheme: String,
    val host: String,
    val port: Int,
    val isTls: Boolean,
    val isTcp: Boolean
)

data class TurnValidationResult(
    val isValid: Boolean,
    val normalizedUrl: String,
    val endpoints: List<TurnEndpoint>,
    val isCustomServer: Boolean,
    val errorMessage: String? = null
)

sealed class TurnProbeResult {
    data object Idle : TurnProbeResult()
    data object Checking : TurnProbeResult()
    data class Reachable(
        val host: String,
        val port: Int,
        val latencyMs: Long,
        val detail: String
    ) : TurnProbeResult()

    data class Unreachable(val message: String) : TurnProbeResult()
}

object TurnServerHelper {

    const val PRESET_METERED_URLS =
        "turn:global.relay.metered.ca:80, turn:global.relay.metered.ca:443, turns:global.relay.metered.ca:443?transport=tcp"

    const val PRESET_COTURN_URLS =
        "turn:tu-dominio.com:3478, turns:tu-dominio.com:5349?transport=tcp"

    fun normalizeTurnUrls(raw: String): List<String> {
        return raw.split(",", ";", "\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { token ->
                val lower = token.lowercase()
                when {
                    lower.startsWith("http://") || lower.startsWith("https://") -> null
                    lower.startsWith("turns:") -> "turns:" + token.substring(6).trim()
                    lower.startsWith("turn:") -> "turn:" + token.substring(5).trim()
                    lower.startsWith("stun:") || lower.startsWith("stuns:") -> null
                    else -> "turn:$token"
                }
            }
            .distinct()
    }

    fun parseTurnEndpoint(uri: String): TurnEndpoint? {
        val trimmed = uri.trim()
        val lower = trimmed.lowercase()
        val (scheme, rest) = when {
            lower.startsWith("turns:") -> "turns" to trimmed.substring(6)
            lower.startsWith("turn:") -> "turn" to trimmed.substring(5)
            else -> return null
        }

        val queryIdx = rest.indexOf('?')
        val authority = (if (queryIdx >= 0) rest.substring(0, queryIdx) else rest).trim()
        val query = if (queryIdx >= 0) rest.substring(queryIdx + 1).lowercase() else ""
        if (authority.isEmpty() || authority.any { it.isWhitespace() } || authority.contains('/')) {
            return null
        }

        val (host, port) = if (authority.startsWith("[")) {
            val closeBracket = authority.indexOf(']')
            if (closeBracket <= 1) return null
            val ipv6Host = authority.substring(1, closeBracket)
            val afterBracket = authority.substring(closeBracket + 1)
            val parsedPort = when {
                afterBracket.isEmpty() -> if (scheme == "turns") 5349 else 3478
                afterBracket.startsWith(":") -> afterBracket.substring(1).toIntOrNull() ?: return null
                else -> return null
            }
            ipv6Host to parsedPort
        } else {
            val colonCount = authority.count { it == ':' }
            when (colonCount) {
                0 -> authority to (if (scheme == "turns") 5349 else 3478)
                1 -> {
                    val idx = authority.indexOf(':')
                    val h = authority.substring(0, idx)
                    val p = authority.substring(idx + 1).toIntOrNull() ?: return null
                    h to p
                }
                else -> return null
            }
        }

        if (host.isBlank() || port !in 1..65535) return null
        val isTls = scheme == "turns"
        val isTcp = isTls || query.contains("transport=tcp")
        return TurnEndpoint(
            uri = "$scheme:$authority${if (queryIdx >= 0) "?${rest.substring(queryIdx + 1)}" else ""}",
            scheme = scheme,
            host = host,
            port = port,
            isTls = isTls,
            isTcp = isTcp
        )
    }

    fun isDefaultOpenRelay(rawUrl: String): Boolean {
        val endpoints = normalizeTurnUrls(rawUrl).mapNotNull(::parseTurnEndpoint)
        if (endpoints.isEmpty()) return true
        return endpoints.all { it.host.equals("openrelay.metered.ca", ignoreCase = true) }
    }

    fun isUsingCustomTurn(url: String, username: String, credential: String): Boolean {
        val validation = validateTurnConfig(url, username, credential)
        return validation.isValid && validation.isCustomServer
    }

    fun validateTurnConfig(
        rawUrl: String,
        username: String,
        credential: String
    ): TurnValidationResult {
        val tokens = rawUrl.split(",", ";", "\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (tokens.isEmpty()) {
            return TurnValidationResult(
                isValid = false,
                normalizedUrl = "",
                endpoints = emptyList(),
                isCustomServer = false,
                errorMessage = "Ingresa al menos una URL de servidor TURN (ej. turn:servidor:80)."
            )
        }

        val normalizedList = normalizeTurnUrls(rawUrl)
        if (normalizedList.size != tokens.size) {
            return TurnValidationResult(
                isValid = false,
                normalizedUrl = "",
                endpoints = emptyList(),
                isCustomServer = false,
                errorMessage = "Usa el formato turn:servidor:puerto o turns:servidor:443?transport=tcp (no http/https)."
            )
        }

        val endpoints = normalizedList.map { uri ->
            parseTurnEndpoint(uri) ?: return TurnValidationResult(
                isValid = false,
                normalizedUrl = "",
                endpoints = emptyList(),
                isCustomServer = false,
                errorMessage = "Dirección TURN inválida: «$uri». Ejemplo válido: turn:global.relay.metered.ca:80"
            )
        }

        val isCustom = !endpoints.all { it.host.equals("openrelay.metered.ca", ignoreCase = true) }
        val cleanUser = username.trim()
        val cleanCred = credential.trim()

        if (isCustom && (cleanUser.isEmpty() || cleanCred.isEmpty())) {
            return TurnValidationResult(
                isValid = false,
                normalizedUrl = endpoints.joinToString(", ") { it.uri },
                endpoints = endpoints,
                isCustomServer = true,
                errorMessage = "Para usar un servidor TURN propio debes ingresar Usuario TURN y Clave TURN."
            )
        }

        if (isCustom && (cleanUser == PreferencesManager.DEFAULT_TURN_USERNAME ||
                cleanCred == PreferencesManager.DEFAULT_TURN_CREDENTIAL)
        ) {
            return TurnValidationResult(
                isValid = false,
                normalizedUrl = endpoints.joinToString(", ") { it.uri },
                endpoints = endpoints,
                isCustomServer = true,
                errorMessage = "Cambia el usuario y clave de ejemplo (openrelayproject) por las credenciales de tu cuenta."
            )
        }

        if (isCustom && endpoints.any { it.host.equals("tu-dominio.com", ignoreCase = true) }) {
            return TurnValidationResult(
                isValid = false,
                normalizedUrl = endpoints.joinToString(", ") { it.uri },
                endpoints = endpoints,
                isCustomServer = true,
                errorMessage = "Reemplaza «tu-dominio.com» por la dirección real de tu servidor Coturn."
            )
        }

        return TurnValidationResult(
            isValid = true,
            normalizedUrl = endpoints.joinToString(", ") { it.uri },
            endpoints = endpoints,
            isCustomServer = isCustom
        )
    }

    suspend fun probeTurnConnectivity(
        rawUrl: String,
        username: String,
        credential: String
    ): TurnProbeResult = withContext(Dispatchers.IO) {
        val validation = validateTurnConfig(rawUrl, username, credential)
        if (!validation.isValid) {
            return@withContext TurnProbeResult.Unreachable(
                validation.errorMessage ?: "Configuración TURN inválida."
            )
        }

        val candidate = validation.endpoints.firstOrNull {
            it.isTls || it.isTcp || it.port == 443 || it.port == 80 || it.port == 5349
        } ?: validation.endpoints.first()

        val dnsStart = System.currentTimeMillis()
        val address = runCatching {
            InetAddress.getByName(candidate.host)
        }.getOrElse {
            return@withContext TurnProbeResult.Unreachable(
                "No se pudo resolver «${candidate.host}». Verifica la dirección o tu conexión a internet."
            )
        }
        val dnsMs = (System.currentTimeMillis() - dnsStart).coerceAtLeast(1L)

        val connectStart = System.currentTimeMillis()
        return@withContext try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(address, candidate.port), 4_000)
            }
            val elapsed = (System.currentTimeMillis() - connectStart).coerceAtLeast(1L)
            TurnProbeResult.Reachable(
                host = candidate.host,
                port = candidate.port,
                latencyMs = elapsed,
                detail = "Servidor accesible (${candidate.host}:${candidate.port} en $elapsed ms). Listo para llamadas 4G/5G."
            )
        } catch (_: ConnectException) {
            if (!candidate.isTcp && !candidate.isTls && candidate.port == 3478) {
                TurnProbeResult.Reachable(
                    host = candidate.host,
                    port = candidate.port,
                    latencyMs = dnsMs,
                    detail = "Servidor ${candidate.host} encontrado ($dnsMs ms). El puerto 3478 suele usar UDP; se recomienda añadir :443?transport=tcp si usas redes móviles estrictas."
                )
            } else {
                TurnProbeResult.Unreachable(
                    "El servidor ${candidate.host}:${candidate.port} rechazó la conexión. Revisa puerto, TLS o firewall."
                )
            }
        } catch (e: Exception) {
            TurnProbeResult.Unreachable(
                "No respondió ${candidate.host}:${candidate.port} (${e.localizedMessage ?: "tiempo agotado"}). Prueba con :443?transport=tcp."
            )
        }
    }
}
