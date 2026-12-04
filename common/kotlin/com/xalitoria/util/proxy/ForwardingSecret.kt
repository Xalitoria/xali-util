package com.xalitoria.util.proxy

import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlConfiguration
import kotlinx.serialization.Serializable
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText

/**
 * Where each side finds Velocity's forwarding secret: the one secret the proxy and its servers already share, which is what
 * signs the messages between a plugin's proxy half and its server halves. A client can send on any plugin channel, so a
 * message that is not signed with it is never acted on.
 */
object ForwardingSecret {
    /**
     * A server's own: `proxies.velocity.secret` of `config/paper-global.yml` under [serverFolder], the folder that holds `plugins`.
     * Empty unless Velocity forwarding is enabled there, which is also how a server knows it is behind Velocity. Paper reads
     * the file once at startup, so this is asked once as well. A file that is there but cannot be read is given to [onError]
     * and counts as no secret.
     */
    fun ofServer(serverFolder: Path, onError: (Exception) -> Unit = {}): String = try {
        val file = serverFolder.resolve("config/paper-global.yml")
        if (!file.exists()) ""
        else Yaml(configuration = YamlConfiguration(strictMode = false))
            .decodeFromString(PaperGlobal.serializer(), file.readText())
            .proxies.velocity.takeIf { it.enabled }?.secret.orEmpty()
    } catch (e: Exception) {
        onError(e)
        ""
    }

    /**
     * The proxy's, found the way Velocity finds it: `VELOCITY_FORWARDING_SECRET` (from [environment]), else the file named by
     * `forwarding-secret-file` in `velocity.toml` (`forwarding.secret` when it names none), under [proxyFolder]. The proxy's
     * API does not expose it. Null when it cannot be read or is blank.
     */
    fun ofProxy(proxyFolder: Path, environment: (String) -> String? = System::getenv): String? {
        environment("VELOCITY_FORWARDING_SECRET")?.takeIf { it.isNotBlank() }?.let { return it }
        return runCatching {
            val named = runCatching {
                FILE.find(proxyFolder.resolve("velocity.toml").readText())?.let { match ->
                    match.groupValues[1].ifEmpty { match.groupValues[2] }
                }
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "forwarding.secret"
            proxyFolder.resolve(named).readText().takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private val FILE = Regex("""(?m)^\s*forwarding-secret-file\s*=\s*(?:"([^"]*)"|'([^']*)')""")

    @Serializable
    private class PaperGlobal(val proxies: Proxies = Proxies()) {
        @Serializable
        class Proxies(val velocity: Velocity = Velocity())

        @Serializable
        class Velocity(val enabled: Boolean = false, val secret: String = "")
    }
}
