package com.arny.promptcontract

/** Pure normalization of "IP + port" and pasted endpoint URLs for local providers. */
data class ParsedEndpoint(
    val scheme: String,
    val host: String,
    val port: Int?,
    val path: String,
    val baseUrl: String,
)

object LocalEndpointNormalizer {
    /**
     * Accepts `192.168.0.1:11434`, `http://192.168.0.1:11434/v1`, or host + separate port.
     * Returns a canonical OpenAI-compatible base URL ending with [defaultPath] unless a path is present.
     */
    fun normalize(
        raw: String,
        portInput: String = "",
        defaultPath: String = "/v1",
        defaultPort: Int? = null,
    ): String = parse(raw, portInput, defaultPath, defaultPort).baseUrl

    fun normalizeOrNull(
        raw: String,
        portInput: String = "",
        defaultPath: String = "/v1",
        defaultPort: Int? = null,
    ): String? = runCatching { normalize(raw, portInput, defaultPath, defaultPort) }.getOrNull()

    fun parse(
        raw: String,
        portInput: String = "",
        defaultPath: String = "/v1",
        defaultPort: Int? = null,
    ): ParsedEndpoint {
        val input = raw.trim()
        require(input.isNotEmpty()) { "Укажите IP или адрес сервера" }
        val scheme = if (input.contains("://")) input.substringBefore("://").lowercase() else "http"
        require(scheme == "http" || scheme == "https") { "Адрес должен начинаться с http:// или https://" }
        val remainder = if (input.contains("://")) input.substringAfter("://") else input
        require(remainder.isNotBlank()) { "Укажите IP или адрес сервера" }
        require(!remainder.startsWith("/")) { "Укажите IP или домен сервера" }

        val authority = remainder.substringBefore('/').substringBefore('?').substringBefore('#')
        require(authority.isNotBlank() && !authority.contains('@') && authority.none(Char::isWhitespace)) {
            "Проверьте IP/домен сервера"
        }

        val host: String
        val parsedPort: Int?
        if (authority.startsWith("[")) {
            val end = authority.indexOf(']')
            require(end > 1) { "Проверьте IPv6-адрес сервера" }
            host = authority.substring(1, end)
            parsedPort = authority.substring(end + 1).takeIf { it.startsWith(":") }
                ?.removePrefix(":")?.takeIf(String::isNotEmpty)?.let(::requirePort)
        } else if (authority.count { it == ':' } == 1) {
            val index = authority.lastIndexOf(':')
            host = authority.substring(0, index)
            val portText = authority.substring(index + 1)
            parsedPort = if (portText.isEmpty()) null else requirePort(portText)
        } else {
            host = authority
            parsedPort = null
        }
        require(host.isNotBlank()) { "Укажите IP или домен сервера" }

        val portFromField = portInput.trim().takeIf(String::isNotEmpty)?.let(::requirePort)
        val port = portFromField ?: parsedPort ?: defaultPort
        val rawPath = remainder.substringAfter('/', "")
            .substringBefore('?')
            .substringBefore('#')
        val requestedPath = if (rawPath.isEmpty()) defaultPath else "/$rawPath"
        val path = requestedPath
            .removeSuffix("/models")
            .removeSuffix("/chat/completions")
            .removeSuffix("/api/tags")
            .trimEnd('/')
            .ifEmpty { defaultPath }
        val hostPart = if (host.contains(':') && !host.startsWith("[")) "[$host]" else host
        val portPart = port?.let { ":$it" }.orEmpty()
        return ParsedEndpoint(
            scheme = scheme,
            host = host,
            port = port,
            path = path,
            baseUrl = "$scheme://$hostPart$portPart$path",
        )
    }

    /** Returns host and port from a canonical or configured base URL, or null when no port is present. */
    fun hostAndPort(baseUrl: String): Pair<String, String>? = runCatching {
        val parsed = parse(baseUrl)
        val port = parsed.port ?: return null
        parsed.host to port.toString()
    }.getOrNull()

    private fun requirePort(text: String): Int {
        val port = text.toIntOrNull() ?: throw IllegalArgumentException("Порт должен быть числом 1–65535")
        require(port in 1..65535) { "Порт должен быть числом 1–65535" }
        return port
    }
}

/** Russian pluralization for model count messages. */
fun formatModelsCountRu(count: Int): String {
    val abs = kotlin.math.abs(count)
    val mod100 = abs % 100
    val mod10 = abs % 10
    val word = when {
        mod100 in 11..14 -> "моделей"
        mod10 == 1 -> "модель"
        mod10 in 2..4 -> "модели"
        else -> "моделей"
    }
    return "$count $word"
}

/** Human-readable diagnostics without echoing exception strings, URLs, or credentials. */
object ProviderDiagnostics {
    fun messageFor(error: Throwable?, profile: ProviderProfile? = null): String {
        val status = (error as? ModelProbeHttpError)?.status
        if (status != null) return httpMessage(status)
        val text = error?.message.orEmpty().lowercase()
        return when {
            text.contains("cleartext") || text.contains("plaintext") ->
                "Android блокирует HTTP-подключение. Разрешите cleartext для локальной сети или используйте HTTPS."
            text.contains("timeout") || text.contains("timed out") || text.contains("timeoutexception") ->
                "Сервер не ответил вовремя. Проверьте, что телефон и ПК в одной Wi-Fi сети, порт открыт в файрволе и сервер слушает 0.0.0.0, а не 127.0.0.1. Команда: OLLAMA_HOST=0.0.0.0 ollama serve"
            text.contains("refused") || text.contains("failed to connect") || text.contains("connectexception") ->
                "IP отвечает, но сервер на этом порту не запущен. Проверьте порт и запустите сервер (Ollama/LM Studio/Jan/llama.cpp)."
            text.contains("unable to resolve") || text.contains("unknownhost") || text.contains("nodename") ->
                "Не удалось найти адрес сервера. Проверьте IP/домен и подключение к Wi-Fi."
            profile?.baseUrl?.startsWith("https://") == false ->
                "Не удалось получить список моделей. Проверьте адрес, порт и доступность локального сервера."
            else ->
                "Не удалось получить список моделей. Проверьте адрес, ключ и доступность провайдера."
        }
    }

    fun httpMessage(status: Int): String = when (status) {
        401 -> "Нужен API-ключ или ключ неверный (HTTP 401)."
        402 -> "Недостаточно средств или кредитов (HTTP 402)."
        403 -> "Доступ запрещён провайдером (HTTP 403). Проверьте ключ и ограничения профиля."
        404 -> "Endpoint не найден (HTTP 404). Проверьте адрес API, например /v1."
        429 -> "Слишком много запросов (HTTP 429). Повторите через минуту."
        in 500..599 -> "Ошибка на стороне провайдера (HTTP $status). Повторите позже."
        else -> "Провайдер вернул ошибку HTTP $status."
    }
}
