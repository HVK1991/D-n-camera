package com.camerasetup.app

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private val executor = Executors.newFixedThreadPool(12)

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webView)
        webView.webViewClient = WebViewClient()

        with(webView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        }

        webView.addJavascriptInterface(NetworkBridge(), "AndroidNet")
        webView.loadUrl("file:///android_asset/index.html")
    }

    inner class NetworkBridge {
        @JavascriptInterface
        fun scanPorts(host: String, portsCsv: String, timeoutMs: Int) {
            val ports = portsCsv.split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .distinct()

            executor.execute {
                val results = JSONArray()
                for (port in ports) {
                    val start = System.currentTimeMillis()
                    var isOpen = false
                    try {
                        Socket().use { socket ->
                            socket.connect(InetSocketAddress(host, port), timeoutMs)
                            isOpen = true
                        }
                    } catch (_: Exception) {
                        isOpen = false
                    }
                    val latency = System.currentTimeMillis() - start
                    val obj = JSONObject().apply {
                        put("port", port)
                        put("open", isOpen)
                        put("latency", latency)
                    }
                    results.put(obj)
                }

                val payload = JSONObject().apply {
                    put("host", host)
                    put("results", results)
                }.toString()

                runOnUiThread {
                    webView.evaluateJavascript("window.onNativeScanResult($payload);", null)
                }
            }
        }
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }

    override fun onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }
}
