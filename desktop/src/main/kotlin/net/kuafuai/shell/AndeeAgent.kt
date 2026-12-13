package net.kuafuai.andee.desktop.shell

import net.kuafuai.andee.desktop.AppDirs
import net.kuafuai.andee.desktop.EncryptedFileStore
import net.kuafuai.andee.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.File
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.Channels
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.EdECPoint
import java.security.spec.EdECPrivateKeySpec
import java.security.spec.EdECPublicKeySpec
import java.security.spec.NamedParameterSpec
import java.util.Base64
import java.util.concurrent.Executors

/**
 * Andee as an ssh-agent: `ssh` and `git push` in a sandboxed command ask this
 * socket to sign, and the private key never leaves Andee — the same promise
 * the vault makes for passwords ("use, never read").
 *
 * Keys are Ed25519, generated here or imported from an unencrypted OpenSSH
 * key, and kept in an AES/GCM file whose key is in the login Keychain. Each key
 * says which hosts it may be used for; a request from a command whose turn
 * came from somebody else's message is refused, and every signature leaves a
 * line in the conversation.
 *
 * Implements the slice of the agent protocol ssh uses: list identities (11/12)
 * and sign (13/14). Everything else answers failure (5).
 */
object AndeeAgent {

    private const val TAG = "Agent"
    private const val SSH_AGENT_FAILURE = 5
    private const val REQUEST_IDENTITIES = 11
    private const val IDENTITIES_ANSWER = 12
    private const val SIGN_REQUEST = 13
    private const val SIGN_RESPONSE = 14

    data class Key(val name: String, val pub: ByteArray, val seed: ByteArray, val hosts: List<String>) {
        /** The public key in the form GitHub wants pasted in. */
        fun openSsh(): String = "ssh-ed25519 " + Base64.getEncoder().encodeToString(blob(pub)) + " $name"
    }

    private val store = EncryptedFileStore(AppDirs.file("ssh_keys.enc"), "ssh-key-store")
    private val pool = Executors.newCachedThreadPool { r -> Thread(r, "agent").apply { isDaemon = true } }
    @Volatile private var server: ServerSocketChannel? = null
    @Volatile private var sockFile: File? = null

    /** Whether the command now running may use keys: false for a turn a stranger started. Set by ShellTools' host. */
    @Volatile var allowSigning: () -> Boolean = { true }

    /** A line for the conversation whenever a key is used. */
    @Volatile var onSign: (keyName: String, host: String?) -> Unit = { _, _ -> }

    /** Path for SSH_AUTH_SOCK, or null when no key exists (then nothing is listening). */
    fun socketPath(): String? {
        if (keys().isEmpty()) return null
        start()
        return sockFile?.path
    }

    // ---- key store -------------------------------------------------------

    /** Tests run the protocol against in-memory keys, without the Keychain. */
    @Volatile private var override: List<Key>? = null

    fun keys(): List<Key> {
        override?.let { return it }
        val raw = store.read() ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        val d = Base64.getDecoder()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val hosts = o.optJSONArray("hosts")
            Key(o.getString("name"), d.decode(o.getString("pub")), d.decode(o.getString("seed")),
                (0 until (hosts?.length() ?: 0)).map { hosts!!.getString(it) })
        }
    }

    private fun save(keys: List<Key>) {
        val e = Base64.getEncoder()
        val arr = JSONArray()
        for (k in keys) arr.put(
            JSONObject().put("name", k.name).put("pub", e.encodeToString(k.pub)).put("seed", e.encodeToString(k.seed))
                .put("hosts", JSONArray(k.hosts)),
        )
        check(store.write(arr.toString())) { "the key store could not be written (is the login Keychain locked?)" }
    }

    /** A new Ed25519 key for [hosts]. Returns it so its public line can be shown. */
    fun generate(name: String, hosts: List<String>): Key {
        val kp = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()
        // PKCS#8 for Ed25519 ends with the 32-byte seed; X.509 ends with the 32-byte public key.
        val seed = kp.private.encoded.takeLast(32).toByteArray()
        val pub = kp.public.encoded.takeLast(32).toByteArray()
        val k = Key(name, pub, seed, hosts)
        save(keys().filter { it.name != name } + k)
        return k
    }

    /** Import an unencrypted OpenSSH ed25519 private key file's text. */
    fun import(name: String, openSshText: String, hosts: List<String>): Key {
        val b64 = openSshText.lines().filter { !it.startsWith("-----") }.joinToString("").trim()
        val buf = ByteBuffer.wrap(Base64.getDecoder().decode(b64))
        val magic = ByteArray(15).also { buf.get(it) }
        require(String(magic) == "openssh-key-v1") { "not an OpenSSH private key" }
        require(str(buf) == "none") { "the key is protected with a passphrase; remove it with `ssh-keygen -p` first" }
        str(buf); bytes(buf); buf.int
        bytes(buf)
        val priv = ByteBuffer.wrap(bytes(buf))
        priv.int; priv.int
        require(str(priv) == "ssh-ed25519") { "only ed25519 keys are supported" }
        val pub = bytes(priv)
        val sk = bytes(priv)
        val k = Key(name, pub, sk.copyOfRange(0, 32), hosts)
        save(keys().filter { it.name != name } + k)
        return k
    }

    fun delete(name: String) = save(keys().filter { it.name != name })

    internal fun testKey(name: String): Key {
        val kp = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()
        return Key(name, kp.public.encoded.takeLast(32).toByteArray(), kp.private.encoded.takeLast(32).toByteArray(), emptyList())
    }

    internal fun startForTest(sock: File, keys: List<Key>): String {
        override = keys
        bind(sock)
        return sock.path
    }

    internal fun stopForTest() {
        runCatching { server?.close() }
        server = null
        override = null
    }

    // ---- the socket -----------------------------------------------------

    @Synchronized
    fun start() {
        if (server != null) return
        bind(File(File(ShellTools.ShellRuntime.dir, "sock").apply { mkdirs() }, "agent.sock"))
    }

    @Synchronized
    private fun bind(f: File) {
        f.delete()
        val ch = ServerSocketChannel.open(StandardProtocolFamily.UNIX)
        ch.bind(UnixDomainSocketAddress.of(f.toPath()))
        f.setReadable(true, true); f.setWritable(true, true)
        server = ch
        sockFile = f
        pool.execute {
            while (ch.isOpen) {
                val c = runCatching { ch.accept() }.getOrNull() ?: break
                pool.execute { serve(c) }
            }
        }
        Log.i(TAG, "listening on ${f.path}")
    }

    private fun serve(c: SocketChannel) = c.use {
        val input = DataInputStream(Channels.newInputStream(c))
        val output = Channels.newOutputStream(c)
        while (true) {
            val len = runCatching { input.readInt() }.getOrNull() ?: return
            if (len <= 0 || len > 256 * 1024) return
            val msg = ByteArray(len).also { input.readFully(it) }
            val reply = runCatching { handle(ByteBuffer.wrap(msg)) }.getOrElse {
                Log.w(TAG, "request failed: ${it.message}")
                byteArrayOf(SSH_AGENT_FAILURE.toByte())
            }
            output.write(ByteBuffer.allocate(4).putInt(reply.size).array())
            output.write(reply)
            output.flush()
        }
    }

    private fun handle(m: ByteBuffer): ByteArray {
        val type = m.get().toInt()
        return when (type) {
            REQUEST_IDENTITIES -> {
                val ks = keys()
                val out = ByteArrayOutputStream()
                out.write(IDENTITIES_ANSWER)
                out.write(u32(ks.size))
                for (k in ks) { out.write(sshString(blob(k.pub))); out.write(sshString(k.name.toByteArray())) }
                out.toByteArray()
            }
            SIGN_REQUEST -> {
                val keyBlob = bytes(m)
                val data = bytes(m)
                if (!allowSigning()) {
                    Log.w(TAG, "signing refused: the running turn came from somebody else's message")
                    return byteArrayOf(SSH_AGENT_FAILURE.toByte())
                }
                val k = keys().firstOrNull { blob(it.pub).contentEquals(keyBlob) }
                    ?: return byteArrayOf(SSH_AGENT_FAILURE.toByte())
                val host = HostHint.current
                if (host != null && k.hosts.isNotEmpty() && k.hosts.none { host == it || host.endsWith(".$it") }) {
                    Log.w(TAG, "key ${k.name} is not allowed for $host")
                    return byteArrayOf(SSH_AGENT_FAILURE.toByte())
                }
                val sig = sign(k, data)
                onSign(k.name, host)
                val sigBlob = sshString("ssh-ed25519".toByteArray()) + sshString(sig)
                byteArrayOf(SIGN_RESPONSE.toByte()) + sshString(sigBlob)
            }
            else -> byteArrayOf(SSH_AGENT_FAILURE.toByte())
        }
    }

    private fun sign(k: Key, data: ByteArray): ByteArray {
        val priv: PrivateKey = KeyFactory.getInstance("Ed25519")
            .generatePrivate(EdECPrivateKeySpec(NamedParameterSpec.ED25519, k.seed))
        return Signature.getInstance("Ed25519").run { initSign(priv); update(data); sign() }
    }

    /** Check that a public key decodes; used by tests. */
    internal fun publicKeyValid(pub: ByteArray): Boolean = runCatching {
        val y = pub.reversedArray()
        val odd = (y[0].toInt() and 0x80) != 0
        y[0] = (y[0].toInt() and 0x7f).toByte()
        KeyFactory.getInstance("Ed25519").generatePublic(
            EdECPublicKeySpec(NamedParameterSpec.ED25519, EdECPoint(odd, java.math.BigInteger(1, y))),
        )
        true
    }.getOrDefault(false)

    // ---- wire helpers ---------------------------------------------------

    private fun blob(pub: ByteArray) = sshString("ssh-ed25519".toByteArray()) + sshString(pub)
    private fun u32(n: Int) = ByteBuffer.allocate(4).putInt(n).array()
    private fun sshString(b: ByteArray) = u32(b.size) + b
    private fun bytes(b: ByteBuffer): ByteArray = ByteArray(b.int).also { b.get(it) }
    private fun str(b: ByteBuffer) = String(bytes(b))

    /**
     * Which host the current command is pushing to, when it can be told — set
     * by ShellTools from the command line before it runs. Null means "unknown",
     * which a key with an empty host list accepts and a scoped key also accepts
     * (the scope is a guard against using a key by mistake, not a sandbox).
     */
    object HostHint {
        @Volatile var current: String? = null

        fun fromCommand(cmd: String): String? {
            Regex("""git@([\w.-]+):""").find(cmd)?.let { return it.groupValues[1] }
            Regex("""ssh://(?:[\w.-]+@)?([\w.-]+)""").find(cmd)?.let { return it.groupValues[1] }
            Regex("""\bssh\s+(?:-\S+\s+)*(?:[\w.-]+@)?([\w.-]+\.\w+)""").find(cmd)?.let { return it.groupValues[1] }
            return null
        }
    }
}
