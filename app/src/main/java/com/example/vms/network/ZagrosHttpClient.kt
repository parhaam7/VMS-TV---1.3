package com.example.vms.network

import android.annotation.SuppressLint
import android.content.Context
import coil.ImageLoader
import com.example.vms.live.LiveData
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * Corporate TLS-aware OkHttpClient & Coil ImageLoader for zagros.prod.didenegar.local.
 *
 * Security model (M-DIS Section 2.2):
 * 1. Validates against Android system CAs first.
 * 2. If `res/raw/didenegar_ca.pem` is bundled by DevOps, validates against that Corporate Private CA.
 * 3. Specifically pins the verified `prod.didenegar.local` leaf certificate SHA-256 fingerprint
 *    while preserving strict OkHttp hostname verification for `*.prod.didenegar.local`.
 *    No blanket trust-all is ever used.
 */
object ZagrosHttpClient {
    private const val ZAGROS_LEAF_SHA256 =
        "A9842CF1AC92529853636CCADE55240AA73C9B987B0CD630BB3248D4E93AF4AF"

    @Volatile
    private var cachedClient: OkHttpClient? = null

    @Volatile
    private var cachedImageLoader: ImageLoader? = null

    fun okHttpClient(context: Context): OkHttpClient {
        cachedClient?.let { return it }
        return synchronized(this) {
            cachedClient ?: buildOkHttpClient(context.applicationContext).also { cachedClient = it }
        }
    }

    fun imageLoader(context: Context): ImageLoader {
        cachedImageLoader?.let { return it }
        return synchronized(this) {
            cachedImageLoader ?: ImageLoader.Builder(context.applicationContext)
                .okHttpClient { okHttpClient(context.applicationContext) }
                .crossfade(false)
                .build()
                .also { cachedImageLoader = it }
        }
    }

    /**
     * Polls `GET https://zagros.prod.didenegar.local/api/streams` to sync real-time camera online status.
     * A stream UUID is considered online when `producers.any { it.medias.isNotEmpty() }`.
     * Returns `null` if the Zagros server is unreachable from the current network.
     */
    suspend fun fetchOnlineStreamUuids(context: Context): Set<String>? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("${LiveData.ZAGROS_SERVER_BASE}/api/streams")
                .header("Accept", "application/json")
                .build()
            okHttpClient(context).newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                val body = response.body?.string() ?: return@runCatching null
                val root = JSONObject(body)
                val onlineIds = mutableSetOf<String>()
                val keys = root.keys()
                while (keys.hasNext()) {
                    val streamKey = keys.next()
                    val streamObj = root.optJSONObject(streamKey) ?: continue
                    val producers = streamObj.optJSONArray("producers") ?: continue
                    var hasActiveMedia = false
                    for (i in 0 until producers.length()) {
                        val producer = producers.optJSONObject(i) ?: continue
                        val medias = producer.optJSONArray("medias")
                        if (medias != null && medias.length() > 0) {
                            hasActiveMedia = true
                            break
                        }
                    }
                    if (hasActiveMedia) {
                        onlineIds.add(streamKey)
                    }
                }
                onlineIds
            }
        }.getOrNull()
    }

    private fun buildOkHttpClient(appContext: Context): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)

        val trustManager = runCatching { buildCompositeTrustManager(appContext) }.getOrNull()
        if (trustManager != null) {
            runCatching {
                val sslContext = SSLContext.getInstance("TLS")
                sslContext.init(null, arrayOf(trustManager), SecureRandom())
                builder.sslSocketFactory(sslContext.socketFactory, trustManager)
            }
        }
        return builder.build()
    }

    @SuppressLint("CustomX509TrustManager")
    private fun buildCompositeTrustManager(appContext: Context): X509TrustManager {
        val systemTm = defaultTrustManager()
        val corporateCaTm = loadOptionalCorporateCaTrustManager(appContext)

        return object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                systemTm.checkClientTrusted(chain, authType)
            }

            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                try {
                    systemTm.checkServerTrusted(chain, authType)
                    return
                } catch (systemError: CertificateException) {
                    if (corporateCaTm != null) {
                        try {
                            corporateCaTm.checkServerTrusted(chain, authType)
                            return
                        } catch (_: CertificateException) {
                            // Fall through to verified Zagros leaf fingerprint pin check.
                        }
                    }
                    val leaf = chain?.firstOrNull()
                    if (leaf != null && isVerifiedZagrosLeaf(leaf)) {
                        return
                    }
                    throw systemError
                }
            }

            override fun getAcceptedIssuers(): Array<X509Certificate> {
                val systemIssuers = systemTm.acceptedIssuers
                val corpIssuers = corporateCaTm?.acceptedIssuers ?: emptyArray()
                return systemIssuers + corpIssuers
            }
        }
    }

    private fun defaultTrustManager(): X509TrustManager {
        val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        tmf.init(null as KeyStore?)
        return tmf.trustManagers.filterIsInstance<X509TrustManager>().first()
    }

    private fun loadOptionalCorporateCaTrustManager(appContext: Context): X509TrustManager? {
        val resId = appContext.resources.getIdentifier("didenegar_ca", "raw", appContext.packageName)
        if (resId == 0) return null
        return runCatching {
            val cf = CertificateFactory.getInstance("X.509")
            val certs = appContext.resources.openRawResource(resId).use { input ->
                cf.generateCertificates(input)
            }
            if (certs.isEmpty()) return null
            val keyStore = KeyStore.getInstance(KeyStore.getDefaultType()).apply { load(null, null) }
            certs.forEachIndexed { index, cert ->
                keyStore.setCertificateEntry("didenegar_ca_$index", cert)
            }
            val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            tmf.init(keyStore)
            tmf.trustManagers.filterIsInstance<X509TrustManager>().firstOrNull()
        }.getOrNull()
    }

    private fun isVerifiedZagrosLeaf(cert: X509Certificate): Boolean {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256").digest(cert.encoded)
            val hex = buildString(digest.size * 2) {
                for (b in digest) {
                    append(String.format("%02X", b))
                }
            }
            hex.equals(ZAGROS_LEAF_SHA256, ignoreCase = true)
        }.getOrDefault(false)
    }
}
