package com.tiktokprinter.launcher

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var statusText: TextView
    private lateinit var retryButton: Button
    private val handler = Handler(Looper.getMainLooper())
    private var attempts = 0

    private val serverUrl = "http://127.0.0.1:8080"
    // Path ini HARUS sama persis dengan lokasi proyek bot di Termux.
    private val nodeProjectPath = "/data/data/com.termux/files/home/tiktok-printer-termux"
    private val runCommandPermission = "com.termux.permission.RUN_COMMAND"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webView)
        statusText = findViewById(R.id.statusText)
        retryButton = findViewById(R.id.retryButton)

        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                statusText.visibility = View.GONE
                retryButton.visibility = View.GONE
                webView.visibility = View.VISIBLE
            }

            override fun onReceivedError(
                view: WebView?,
                errorCode: Int,
                description: String?,
                failingUrl: String?
            ) {
                scheduleRetry()
            }
        }

        retryButton.setOnClickListener { startFlow() }

        if (!isPackageInstalled("com.termux") || !isPackageInstalled("com.termux.api")) {
            statusText.text = "App ini butuh Termux + Termux:API terpasang.\n\n" +
                "1. Install Termux (F-Droid)\n" +
                "2. Install Termux:API (F-Droid)\n" +
                "3. Setup proyek bot di Termux (lihat panduan)\n" +
                "4. Tap tombol di bawah"
            retryButton.text = "Cek lagi"
            retryButton.visibility = View.VISIBLE
            return
        }

        ensurePermissionThenStart()
    }

    private fun isPackageInstalled(pkg: String): Boolean {
        return try {
            packageManager.getPackageInfo(pkg, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    private fun ensurePermissionThenStart() {
        if (ContextCompat.checkSelfPermission(this, runCommandPermission)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(runCommandPermission), 1001)
        } else {
            startFlow()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1001) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startFlow()
            } else {
                statusText.text = "Izin RUN_COMMAND ditolak.\n" +
                    "App tidak bisa menjalankan bot tanpa izin ini.\n" +
                    "Tap 'Cek lagi' untuk mencoba ulang."
                retryButton.text = "Cek lagi"
                retryButton.visibility = View.VISIBLE
            }
        }
    }

    private fun startFlow() {
        statusText.visibility = View.VISIBLE
        statusText.text = "Menyalakan bot lewat Termux..."
        retryButton.visibility = View.GONE
        webView.visibility = View.GONE
        attempts = 0
        startTermuxServer()
        handler.postDelayed({ tryLoadWebView() }, 3000)
    }

    private fun startTermuxServer() {
        try {
            val intent = Intent()
            intent.setClassName("com.termux", "com.termux.app.RunCommandService")
            intent.action = "com.termux.RUN_COMMAND"
            intent.putExtra("com.termux.RUN_COMMAND_PATH", "$nodeProjectPath/start-app.sh")
            intent.putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)
            startService(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal memanggil Termux: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun tryLoadWebView() {
        attempts++
        statusText.text = "Menyambungkan ke server lokal... (percobaan $attempts)"
        webView.loadUrl(serverUrl)
    }

    private fun scheduleRetry() {
        if (attempts >= 12) {
            statusText.text = "Tidak bisa menyambung ke server bot.\n" +
                "Pastikan proyek sudah di-setup di Termux (start-app.sh ada & bisa dijalankan),\n" +
                "lalu tap 'Cek lagi'."
            retryButton.text = "Cek lagi"
            retryButton.visibility = View.VISIBLE
            return
        }
        handler.postDelayed({ tryLoadWebView() }, 2000)
    }
}
