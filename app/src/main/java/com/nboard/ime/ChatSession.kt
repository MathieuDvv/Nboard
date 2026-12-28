package com.nboard.ime

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import com.nboard.ime.ai.TextGenerationClient
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.jose4j.jwa.AlgorithmConstraints
import org.jose4j.jwk.JsonWebKeySet
import org.jose4j.jwt.consumer.JwtConsumerBuilder
import org.jose4j.keys.resolvers.JwksVerificationKeyResolver
import org.json.JSONObject
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val AUTH = "https://auth.openai.com"
private const val API = "https://api.openai.com/v1"
private const val DIRECT = "chatgpt.tokens.use.direct"
private const val FIRST = "dynamic_agent_client"
private val sessions = Mutex()
private val http by lazy {
    OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .callTimeout(75, TimeUnit.SECONDS).build()
}

internal fun callbackClient(state: String, returnedState: String?, issued: String?, previous: String?): String {
    require(state.isNotEmpty() && state == returnedState)
    require(issued == null || previous == null || issued == previous)
    return requireNotNull(issued ?: previous).also { require(it.isNotBlank() && it != FIRST) }
}

internal fun responseText(next: () -> String?): String {
    val result = StringBuilder()
    while (true) {
        val line = next() ?: break
        if (!line.startsWith("data:")) continue
        val data = line.substringAfter(':').trim()
        if (data == "[DONE]") break
        val event = JSONObject(data)
        when (event.optString("type")) {
            "response.output_text.delta" -> result.append(event.getString("delta"))
            "response.completed" -> return result.toString().also { check(it.isNotBlank()) }
            "response.failed", "response.incomplete", "error" -> break
        }
    }
    throw IOException("ChatGPT did not complete the response")
}

private fun key(): SecretKey {
    val alias = "Nboard.ChatGPT"
    val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    (store.getKey(alias, null) as? SecretKey)?.let { return it }
    return KeyGenerator.getInstance("AES", "AndroidKeyStore").run {
        init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        generateKey()
    }
}

private fun encode(bytes: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
private fun randomValue() = encode(ByteArray(32).also { SecureRandom().nextBytes(it) })

/** Public client. Only the system browser receives the authorization URL. */
internal class ChatSession(context: Context) : TextGenerationClient {
    private val prefs = context.getSharedPreferences("chatgpt_accounts", Context.MODE_PRIVATE)
    private val current get() = prefs.getString("active", null)
    val accounts get() = prefs.getStringSet("clients", emptySet()).orEmpty().sorted()
    override val isConfigured get() = current?.let { prefs.contains("session:$it") } == true
    fun label(id: String) = "Account " + (accounts.indexOf(id) + 1) + if (current == id) " · Selected" else ""
    fun description() = if (isConfigured) "Connected · " + label(current!!).substringBefore(" ·") else "Sign in with an eligible ChatGPT plan"
    fun modelLabel() = prefs.getString("display:$current", null) ?: if (isConfigured) "Choose a model" else "Sign in to choose a model"
    fun select(id: String) { prefs.edit().putString("active", id).apply() }
    fun connected(id: String) = prefs.contains("session:$id")
    fun chooseModel(slug: String, label: String) {
        val id = current ?: return
        prefs.edit().putString("model:$id", slug).putString("display:$id", label).apply()
    }

    private fun load(id: String): JSONObject {
        val bytes = Base64.getUrlDecoder().decode(requireNotNull(prefs.getString("session:$id", null)))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, 12))
        cipher.updateAAD(id.toByteArray())
        return JSONObject(String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8))
    }

    private fun save(id: String, token: JSONObject, subject: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(id.toByteArray())
        val encrypted = encode(cipher.iv + cipher.doFinal(token.toString().toByteArray()))
        check(prefs.edit().putStringSet("clients", accounts.toSet() + id)
            .putString("subject:$id", subject).putString("session:$id", encrypted).commit())
    }

    private fun json(request: Request) = http.newCall(request).execute().use {
        if (!it.isSuccessful) throw IOException("OpenAI returned ${it.code}")
        JSONObject(requireNotNull(it.body).string())
    }

    private fun grant(id: String, fields: FormBody.Builder, old: JSONObject? = null): JSONObject {
        val body = fields.add("client_id", id).add("resource", API).build()
        val token = json(Request.Builder().url("$AUTH/api/accounts/oauth/token").post(body).build())
        for (field in listOf("scope", "refresh_token", "id_token")) {
            if (!token.has(field) && old != null) token.put(field, old.getString(field))
        }
        check(DIRECT in token.getString("scope").split(' '))
        check(token.getString("access_token").isNotBlank() && token.getString("refresh_token").isNotBlank())
        return token.put("expires", System.currentTimeMillis() + token.getLong("expires_in") * 1000)
    }

    suspend fun signIn(activity: MainActivity, previous: String?) = withContext(Dispatchers.IO) {
        val host = prefs.getString("host", null) ?: "urn:uuid:${UUID.randomUUID()}".also {
            check(prefs.edit().putString("host", it).commit())
        }
        val state = randomValue()
        val nonce = randomValue()
        val verifier = randomValue()
        val challenge = encode(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
        ServerSocket(0, 4, InetAddress.getByName("127.0.0.1")).use { server ->
            val redirect = "http://127.0.0.1:${server.localPort}/auth/callback"
            val url = Uri.parse("$AUTH/api/accounts/authorize").buildUpon()
                .appendQueryParameter("client_id", previous ?: FIRST)
                .apply { if (previous == null) appendQueryParameter("agent_name_hint", "Nboard") }
                .appendQueryParameter("ext_agent_host_id", host)
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("redirect_uri", redirect)
                .appendQueryParameter("scope", "openid profile email offline_access resource.invoke $DIRECT")
                .appendQueryParameter("resource", API)
                .appendQueryParameter("state", state).appendQueryParameter("nonce", nonce)
                .appendQueryParameter("code_challenge", challenge).appendQueryParameter("code_challenge_method", "S256")
                .build()
            withContext(Dispatchers.Main) {
                activity.startActivity(Intent(Intent.ACTION_VIEW, url).addCategory(Intent.CATEGORY_BROWSABLE))
            }
            server.soTimeout = 1000
            val until = android.os.SystemClock.elapsedRealtime() + 180_000
            var callback: Uri? = null
            while (callback == null && android.os.SystemClock.elapsedRealtime() < until) {
                ensureActive()
                try {
                    server.accept().use { socket ->
                        socket.soTimeout = 2000
                        val path = okio.Buffer().let {
                            val input = socket.getInputStream()
                            while (it.size < 16384) {
                                val byte = input.read()
                                if (byte < 0 || byte == 10) break
                                it.writeByte(byte)
                            }
                            it.readUtf8().split(' ').getOrNull(1).orEmpty()
                        }
                        if (!path.startsWith("/auth/callback?")) return@use
                        val uri = Uri.parse(path)
                        if (uri.getQueryParameter("state") != state) return@use
                        callback = uri
                        socket.getOutputStream().write(("HTTP/1.1 200 OK\r\nCache-Control: no-store\r\n" +
                            "Content-Type: text/plain\r\nConnection: close\r\n\r\nReturn to Nboard to check your connection.").toByteArray())
                    }
                } catch (_: SocketTimeoutException) { /* Check cancellation once per second. */ }
            }
            val result = requireNotNull(callback)
            require(result.getQueryParameter("error") == null)
            val id = callbackClient(state, result.getQueryParameter("state"), result.getQueryParameter("client_id"), previous)
            val token = grant(id, FormBody.Builder().add("grant_type", "authorization_code")
                .add("redirect_uri", redirect).add("code_verifier", verifier)
                .add("code", requireNotNull(result.getQueryParameter("code"))))
            val jwks = json(Request.Builder().url("$AUTH/.well-known/jwks.json").build())
            val resolver = JwksVerificationKeyResolver(JsonWebKeySet(jwks.toString()).jsonWebKeys)
            val claims = JwtConsumerBuilder().setRequireExpirationTime().setRequireSubject()
                .setExpectedAudience(id).setExpectedIssuer(AUTH).setVerificationKeyResolver(resolver)
                .setJwsAlgorithmConstraints(AlgorithmConstraints.ConstraintType.PERMIT, "RS256", "ES256")
                .build().processToClaims(token.getString("id_token"))
            require(claims.getStringClaimValue("nonce") == nonce)
            val expected = prefs.getString("subject:$id", null)
            require(expected == null || expected == claims.subject)
            sessions.withLock {
                save(id, token, claims.subject)
                select(id)
            }
        }
    }

    private suspend fun access(id: String): String = sessions.withLock {
        val old = load(id)
        if (old.getLong("expires") > System.currentTimeMillis() + 90_000) return@withLock old.getString("access_token")
        val fresh = grant(id, FormBody.Builder().add("grant_type", "refresh_token")
            .add("refresh_token", old.getString("refresh_token")), old)
        save(id, fresh, requireNotNull(prefs.getString("subject:$id", null)))
        fresh.getString("access_token")
    }

    suspend fun signOut(id: String) = withContext(Dispatchers.IO) {
        sessions.withLock {
            try {
                val config = json(Request.Builder().url("$AUTH/.well-known/openid-configuration").build())
                val endpoint = config.getString("revocation_endpoint")
                require(endpoint.startsWith("$AUTH/"))
                val form = FormBody.Builder().add("token", load(id).getString("refresh_token"))
                    .add("token_type_hint", "refresh_token").add("client_id", id).build()
                http.newCall(Request.Builder().url(endpoint).post(form).build()).execute().use { check(it.code == 200) }
            } finally {
                prefs.edit().remove("session:$id").remove("model:$id").remove("display:$id").apply()
            }
        }
    }

    private suspend fun models(token: String): List<Pair<String, String>> {
        val array = json(Request.Builder().url("$API/models").header("Authorization", "Bearer $token").build())
            .getJSONArray("models")
        return (0 until array.length()).mapNotNull { i ->
            val item = array.getJSONObject(i)
            if (item.optString("visibility") == "list") item.getString("slug") to item.getString("display_name") else null
        }.also { check(it.isNotEmpty()) }
    }

    suspend fun models() = withContext(Dispatchers.IO) { models(access(requireNotNull(current))) }

    override suspend fun generateText(prompt: String, systemInstruction: String?, outputCharLimit: Int) =
        withContext(Dispatchers.IO) {
            runCatching {
                val id = requireNotNull(current)
                val token = access(id)
                val model = prefs.getString("model:$id", null) ?: models(token).first().first
                check(id == current && connected(id))
                val body = JSONObject().put("model", model).put("input", prompt)
                    .put("instructions", systemInstruction).put("store", false).put("stream", true)
                val request = Request.Builder().url("$API/responses").header("Authorization", "Bearer $token")
                    .post(body.toString().toRequestBody("application/json".toMediaType())).build()
                http.newCall(request).execute().use {
                    if (!it.isSuccessful) throw IOException("ChatGPT request failed (${it.code})")
                    val source = requireNotNull(it.body).source()
                    val text = responseText { source.readUtf8Line() }
                    if (outputCharLimit > 0) text.take(outputCharLimit) else text
                }
            }
        }
}

private fun MainActivity.chatAction(error: String, action: suspend () -> Unit) {
    lifecycleScope.launch {
        try {
            action()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Toast.makeText(this@chatAction, error, Toast.LENGTH_LONG).show()
        } finally {
            refreshValues()
        }
    }
}

internal fun MainActivity.manageChatGPT() {
    val chat = ChatSession(this)
    fun connect(id: String?) {
        chatAction("Sign-in incomplete. Check your browser and ChatGPT plan access.") {
            chat.signIn(this, id)
            KeyboardModeSettings.saveAiProvider(this, AiProvider.CHATGPT)
            Toast.makeText(this, "ChatGPT connected", Toast.LENGTH_SHORT).show()
        }
    }
    val ids = chat.accounts
    if (ids.isEmpty()) return connect(null)
    val items = ids.map { chat.label(it) + if (chat.connected(it)) "" else " · Sign in" } + "Add account"
    AlertDialog.Builder(this).setTitle("ChatGPT accounts").setItems(items.toTypedArray()) { _, i ->
        val id = ids.getOrNull(i)
        if (id == null || !chat.connected(id)) connect(id)
        else AlertDialog.Builder(this).setTitle(chat.label(id)).setPositiveButton("Use") { _, _ ->
            chat.select(id)
            KeyboardModeSettings.saveAiProvider(this, AiProvider.CHATGPT)
            refreshValues()
        }.setNeutralButton("Sign out") { _, _ ->
            chatAction("Signed out locally. Check connected apps in ChatGPT settings.") { chat.signOut(id) }
        }.setNegativeButton("Cancel", null).show()
    }.setNegativeButton("Cancel", null).show()
}

internal fun MainActivity.selectChatModel() {
    val chat = ChatSession(this)
    if (!chat.isConfigured) return manageChatGPT()
    chatAction("Could not load models. Check your ChatGPT connection.") {
        val models = chat.models()
        AlertDialog.Builder(this).setTitle("ChatGPT model").setItems(models.map { it.second }.toTypedArray()) { _, i ->
            chat.chooseModel(models[i].first, models[i].second)
            refreshValues()
        }.show()
    }
}
