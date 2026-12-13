package app.grimoire.ui

import android.annotation.SuppressLint
import android.app.Dialog
import android.graphics.Color
import android.os.Message
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import app.grimoire.source.Http

/** What every site shown in Grimoire needs: scripts, storage, the app's user agent and cookies, and popups. */
@SuppressLint("SetJavaScriptEnabled")
fun WebView.siteSettings() {
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.userAgentString = Http.userAgent
    // Pages laid out for the phone's width, which can still be zoomed with two fingers.
    settings.useWideViewPort = true
    settings.loadWithOverviewMode = true
    settings.builtInZoomControls = true
    settings.displayZoomControls = false
    // window.open and target="_blank" reach onCreateWindow instead of being dropped.
    settings.setSupportMultipleWindows(true)
    settings.javaScriptCanOpenWindowsAutomatically = true
    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
}

/**
 * Opens the windows a site asks for (a login with Google or Apple, a "connect" button, a link
 * meant for a new tab) in a full-screen dialog above the page, with a Fermer bar. The window is
 * always really created: refusing one makes window.open() return nothing, which sites take for
 * a popup blocker. It keeps its link to the page (window.opener) and closes when the site closes
 * it, with Fermer, or with Back. [setUp] gives a popup what the page has (downloads…).
 */
open class PopupChromeClient(private val setUp: (WebView) -> Unit = {}) : WebChromeClient() {
    override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
        val context = view.context
        val popup = WebView(context)
        popup.siteSettings()
        popup.webViewClient = WebViewClient()
        val dialog = Dialog(context, android.R.style.Theme_DeviceDefault_Light_NoActionBar)
        popup.webChromeClient = object : PopupChromeClient(setUp) {
            override fun onCloseWindow(window: WebView) {
                dialog.dismiss()
            }
        }
        setUp(popup)
        val density = context.resources.displayMetrics.density
        val bar = TextView(context).apply {
            text = "✕  Fermer la fenêtre"
            textSize = 17f
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.WHITE)
            val pad = (14 * density).toInt()
            setPadding(pad, pad, pad, pad)
            setOnClickListener { dialog.dismiss() }
        }
        val line = View(context).apply { setBackgroundColor(Color.BLACK) }
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            addView(line, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (2 * density).toInt()))
            addView(popup, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        }
        dialog.setContentView(layout, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        dialog.setOnDismissListener {
            CookieManager.getInstance().flush()
            popup.destroy()
        }
        dialog.setOnKeyListener { _, keyCode, event ->
            if (keyCode == android.view.KeyEvent.KEYCODE_BACK && event.action == android.view.KeyEvent.ACTION_UP && popup.canGoBack()) {
                popup.goBack()
                true
            } else false
        }
        dialog.show()
        (resultMsg.obj as WebView.WebViewTransport).webView = popup
        resultMsg.sendToTarget()
        return true
    }
}
