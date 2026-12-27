package com.agdesign.agsoundplayer

import android.app.Activity
import android.os.Bundle
import android.webkit.*
import android.content.Intent
import android.content.ActivityNotFoundException
import android.net.Uri
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import android.util.Base64

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private val pickAudio = 1001
    private val saveProjectRequest = 1002
    private val openProjectRequest = 1003
    private var pendingProjectBytes: ByteArray? = null
    private var pendingProjectName: String = "Projeto.agsp"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON, WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN

        webView = WebView(this)
        webView.settings.javaScriptEnabled = true
        // Use a secure HTTPS base origin instead of file:// so embedded YouTube can receive a valid Referer.
        webView.settings.userAgentString = WebSettings.getDefaultUserAgent(this)
        webView.settings.domStorageEnabled = true
        webView.settings.allowFileAccess = true
        webView.settings.allowContentAccess = true
        // Permite que a próxima faixa comece sem novo toque quando o evento 'ended' avança a playlist.
        // O usuário ainda inicia a reprodução normalmente pelo botão do player.
        webView.settings.mediaPlaybackRequiresUserGesture = false
        webView.settings.loadsImagesAutomatically = true
        webView.settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        webView.addJavascriptInterface(object {
            @JavascriptInterface fun saveProjectFile(filename: String, encoded: String) {
                try {
                    pendingProjectBytes = Base64.decode(encoded, Base64.DEFAULT)
                    pendingProjectName = if (filename.endsWith(".agsp")) filename else "$filename.agsp"
                    runOnUiThread {
                        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "application/octet-stream"
                            putExtra(Intent.EXTRA_TITLE, pendingProjectName)
                        }
                        startActivityForResult(intent, saveProjectRequest)
                    }
                } catch (e: Exception) {
                    runOnUiThread { Toast.makeText(this@MainActivity, "Falha ao preparar projeto: " + e.localizedMessage, Toast.LENGTH_LONG).show() }
                }
            }
            @JavascriptInterface fun openProjectFile() {
                runOnUiThread {
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                        putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/octet-stream", "application/json"))
                    }
                    startActivityForResult(intent, openProjectRequest)
                }
            }
        }, "AndroidProjectIO")

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView?,
                callback: ValueCallback<Array<Uri>>?,
                params: FileChooserParams?
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback

                val multiple = params?.mode == FileChooserParams.MODE_OPEN_MULTIPLE
                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "audio/*"
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, multiple)
                }

                return try {
                    startActivityForResult(Intent.createChooser(intent, "Selecionar áudio"), pickAudio)
                    true
                } catch (error: ActivityNotFoundException) {
                    fileCallback?.onReceiveValue(null)
                    fileCallback = null
                    Toast.makeText(this@MainActivity, "Nenhum seletor de arquivos disponível neste aparelho.", Toast.LENGTH_LONG).show()
                    false
                } catch (error: Exception) {
                    fileCallback?.onReceiveValue(null)
                    fileCallback = null
                    Toast.makeText(this@MainActivity, "Não foi possível abrir os áudios: ${error.localizedMessage}", Toast.LENGTH_LONG).show()
                    false
                }
            }
        }

        webView.webViewClient = WebViewClient()
        setContentView(webView)
        val page = assets.open("index.html").bufferedReader(Charsets.UTF_8).use { it.readText() }
        webView.loadDataWithBaseURL(
            "https://agdesignoficial2ps.github.io/AG-Sound-Player/",
            page,
            "text/html",
            "UTF-8",
            null
        )
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == saveProjectRequest) {
            if (resultCode == RESULT_OK && data?.data != null) {
                try {
                    contentResolver.openOutputStream(data.data!!)?.use { it.write(pendingProjectBytes ?: ByteArray(0)) }
                    Toast.makeText(this, "Projeto exportado para a pasta escolhida.", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(this, "Erro ao salvar projeto: " + e.localizedMessage, Toast.LENGTH_LONG).show()
                }
            }
            pendingProjectBytes = null
            return
        }
        if (requestCode == openProjectRequest) {
            if (resultCode == RESULT_OK && data?.data != null) {
                try {
                    val bytes = contentResolver.openInputStream(data.data!!)?.use { it.readBytes() } ?: ByteArray(0)
                    val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    webView.evaluateJavascript("window.onNativeProjectFile('" + encoded + "')", null)
                } catch (e: Exception) {
                    Toast.makeText(this, "Erro ao abrir projeto: " + e.localizedMessage, Toast.LENGTH_LONG).show()
                }
            }
            return
        }
        if (requestCode == pickAudio) {
            val results = if (resultCode == RESULT_OK && data != null) {
                val clip = data.clipData
                if (clip != null) {
                    Array(clip.itemCount) { index -> clip.getItemAt(index).uri }
                } else {
                    data.data?.let { arrayOf(it) }
                }
            } else null

            fileCallback?.onReceiveValue(results)
            fileCallback = null
        }
    }

    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }
}
