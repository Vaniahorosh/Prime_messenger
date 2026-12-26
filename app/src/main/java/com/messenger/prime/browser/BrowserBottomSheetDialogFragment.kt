package com.messenger.prime.browser

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Message
import android.os.SystemClock
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.messenger.prime.DownloadsManager
import com.messenger.prime.MediaPlayerActivity
import com.messenger.prime.PrimeNotification
import com.messenger.prime.PrimePopupMenu
import com.messenger.prime.PrimePredictiveBack
import com.messenger.prime.R
import com.messenger.prime.SearchHubActivity
import com.messenger.prime.SettingsActivity
import com.messenger.prime.SettingsSupport
import com.messenger.prime.setupBlur

class BrowserBottomSheetDialogFragment : BottomSheetDialogFragment() {

    private var initialUrl: String = "https://www.google.com"

    private lateinit var layoutBrowserHeader: LinearLayout
    private lateinit var layoutBrowserFullscreenVideo: FrameLayout
    private lateinit var tvPageTitle: TextView
    private lateinit var ivSecurityStatus: ImageView
    private lateinit var webView: ObservableWebView
    private lateinit var progressBar: ProgressBar

    private var isLoadingPage: Boolean = false
    private var lastScrollProgressUpdateMs: Long = 0L
    private var lastScrollProgressPercent: Int = -1
    private var lastBarToggleMs: Long = 0L
    private var lastPopupCreateMs: Long = 0L
    private var isActivelyScrolling: Boolean = false
    private val scrollSettleRunnable = Runnable {
        isActivelyScrolling = false
        if (isAdded && ::layoutBottomBarContainer.isInitialized && !isLowEndBrowserMode()) {
            com.messenger.prime.setBlurAutoUpdateSafe(layoutBottomBarContainer, true)
            layoutBottomBarContainer.invalidate()
        }
    }
    private var pendingFindRunnable: Runnable? = null

    private lateinit var layoutBottomBarContainer: View
    private lateinit var layoutControlsRow: LinearLayout
    private lateinit var layoutSiteInfoRow: LinearLayout
    private lateinit var btnRestorePanel: View

    private var isBottomBarCollapsed: Boolean = false
    private var isPanelHiddenCompletely: Boolean = false
    private val inactivityHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val expandRunnable = Runnable { expandBottomBar() }

    private lateinit var btnBackClose: ImageView
    private lateinit var btnForward: ImageView
    private lateinit var cardAddressBar: LinearLayout
    private lateinit var ivAddressSearchIcon: ImageView
    private lateinit var etAddressInput: EditText
    private lateinit var btnGoOrRefresh: ImageView
    private lateinit var btnMenu: ImageView

    private lateinit var layoutFindInPage: View
    private lateinit var etFindQuery: EditText
    private lateinit var tvFindMatches: TextView
    private lateinit var btnFindPrev: ImageView
    private lateinit var btnFindNext: ImageView
    private lateinit var btnFindClose: ImageView

    private var isDesktopUserAgent = false
    private lateinit var defaultMobileUserAgent: String
    private val desktopUserAgent =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Safari/537.36"

    private var customVideoView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var pendingFilePathCallback: ValueCallback<Array<Uri>>? = null
    private var popupRedirectWebView: WebView? = null

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val callback = pendingFilePathCallback ?: return@registerForActivityResult
            pendingFilePathCallback = null
            val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            if (uris != null) {
                callback.onReceiveValue(uris)
            } else if (result.resultCode == Activity.RESULT_OK && result.data?.data != null) {
                callback.onReceiveValue(arrayOf(result.data!!.data!!))
            } else {
                callback.onReceiveValue(null)
            }
        }

    private val webBackPressedCallback = object : androidx.activity.OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (customVideoView != null) {
                exitCustomFullscreenView()
                updateBackButtonEnabled()
            } else if (::webView.isInitialized && webView.canGoBack()) {
                webView.goBack()
                updateBackButtonEnabled()
            } else {
                isEnabled = false
            }
        }
    }

    companion object {
        private const val ARG_URL = "arg_url"

        @JvmStatic
        fun newInstance(url: String): BrowserBottomSheetDialogFragment {
            val fragment = BrowserBottomSheetDialogFragment()
            val args = Bundle()
            args.putString(ARG_URL, url)
            fragment.arguments = args
            return fragment
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NORMAL, R.style.Theme_Prime_BottomSheetDialog)
        arguments?.getString(ARG_URL)?.let {
            initialUrl = it
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState) as BottomSheetDialog
        dialog.dismissWithAnimation = true
        dialog.window?.let { w ->
            w.setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
            )
            w.clearFlags(
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
            )
        }

        dialog.setOnShowListener { dialogInterface ->
            val bottomSheetDialog = dialogInterface as BottomSheetDialog
            bottomSheetDialog.window?.clearFlags(
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
            )
            val bottomSheet = bottomSheetDialog.findViewById<FrameLayout>(
                com.google.android.material.R.id.design_bottom_sheet
            )
            bottomSheet?.let { sheet ->
                sheet.layoutParams.height = ViewGroup.LayoutParams.MATCH_PARENT
                sheet.requestLayout()
                val behavior = BottomSheetBehavior.from(sheet)
                behavior.isFitToContents = false
                behavior.expandedOffset = 0
                behavior.state = BottomSheetBehavior.STATE_EXPANDED
                behavior.skipCollapsed = true
                behavior.isDraggable = true
            }
        }

        updateBackButtonEnabled()
        dialog.onBackPressedDispatcher.addCallback(this, webBackPressedCallback)
        return dialog
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return try {
            inflater.inflate(R.layout.dialog_browser_bottom_sheet, container, false)
        } catch (e: Exception) {
            Log.e("BrowserDebug", "Error inflating dialog_browser_bottom_sheet layout", e)
            null
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        try {
            bindViews(view)
            setupWebView()
            setupListeners()

            ViewCompat.setOnApplyWindowInsetsListener(view) { _, insets ->
                val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                val imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime())
                val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime()) || imeInsets.bottom > systemBars.bottom
                val bottomInset = maxOf(systemBars.bottom, imeInsets.bottom).coerceAtLeast(0)
                val density = resources.displayMetrics.density
                val baseMargin = (12 * density).toInt()

                if (imeVisible) {
                    expandBottomBar()
                }

                val layoutParams = layoutBottomBarContainer.layoutParams as? ViewGroup.MarginLayoutParams
                if (layoutParams != null) {
                    val targetMargin = baseMargin + bottomInset
                    if (layoutParams.bottomMargin != targetMargin) {
                        layoutParams.bottomMargin = targetMargin
                        layoutBottomBarContainer.layoutParams = layoutParams
                    }
                }

                val restoreParams = btnRestorePanel.layoutParams as? ViewGroup.MarginLayoutParams
                if (restoreParams != null) {
                    val targetRestore = (16 * density).toInt() + bottomInset
                    if (restoreParams.bottomMargin != targetRestore) {
                        restoreParams.bottomMargin = targetRestore
                        btnRestorePanel.layoutParams = restoreParams
                    }
                }

                val islandHeight = layoutBottomBarContainer.height.takeIf { it > 0 } ?: (90 * density).toInt()
                val targetWebBottom = islandHeight + bottomInset + baseMargin
                if (webView.paddingBottom != targetWebBottom) {
                    webView.setPadding(
                        webView.paddingLeft,
                        webView.paddingTop,
                        webView.paddingRight,
                        targetWebBottom
                    )
                    webView.clipToPadding = false
                }

                insets
            }

            view.post {
                if (isAdded) {
                    setupBlurView(view)
                    ViewCompat.requestApplyInsets(view)
                }
            }

            val startUrl = BrowserPreferences.buildSearchOrUrl(requireContext(), initialUrl)
            webView.loadUrl(startUrl)
        } catch (e: Exception) {
            Log.e("BrowserDebug", "Error initializing views in onViewCreated", e)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onStart() {
        super.onStart()
        PrimePredictiveBack.isGestureLocked = true

        val dialog = dialog as? BottomSheetDialog ?: return
        dialog.window?.let { w ->
            w.clearFlags(
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
            )
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        val bottomSheet = dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet) ?: return

        bottomSheet.layoutParams.height = ViewGroup.LayoutParams.MATCH_PARENT
        view?.layoutParams?.height = ViewGroup.LayoutParams.MATCH_PARENT
        bottomSheet.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        bottomSheet.clipToOutline = true
        view?.clipToOutline = true

        bottomSheet.requestLayout()
        view?.requestLayout()

        val behavior = BottomSheetBehavior.from(bottomSheet)
        behavior.maxHeight = ViewGroup.LayoutParams.MATCH_PARENT
        behavior.isFitToContents = false
        behavior.expandedOffset = 0
        behavior.peekHeight = resources.displayMetrics.heightPixels
        behavior.state = BottomSheetBehavior.STATE_EXPANDED
        behavior.skipCollapsed = true
        behavior.isHideable = true
        behavior.isDraggable = true
    }

    override fun onResume() {
        super.onResume()
        PrimePredictiveBack.isGestureLocked = true
        if (::webView.isInitialized) {
            webView.onResume()
        }
        if (::layoutBottomBarContainer.isInitialized && !isLowEndBrowserMode()) {
            com.messenger.prime.setBlurAutoUpdateSafe(layoutBottomBarContainer, true)
            com.messenger.prime.setBlurAutoUpdateSafe(btnRestorePanel, true)
            com.messenger.prime.setBlurAutoUpdateSafe(layoutFindInPage, true)
        }
    }

    override fun onPause() {
        inactivityHandler.removeCallbacks(scrollSettleRunnable)
        isActivelyScrolling = false
        if (::layoutBottomBarContainer.isInitialized) {
            com.messenger.prime.setBlurAutoUpdateSafe(layoutBottomBarContainer, false)
            com.messenger.prime.setBlurAutoUpdateSafe(btnRestorePanel, false)
            com.messenger.prime.setBlurAutoUpdateSafe(layoutFindInPage, false)
        }
        if (::webView.isInitialized) {
            webView.onPause()
        }
        super.onPause()
    }

    override fun onStop() {
        PrimePredictiveBack.isGestureLocked = false
        super.onStop()
    }

    override fun onDismiss(dialog: DialogInterface) {
        PrimePredictiveBack.isGestureLocked = false
        if (::layoutBottomBarContainer.isInitialized) {
            com.messenger.prime.setBlurAutoUpdateSafe(layoutBottomBarContainer, false)
            com.messenger.prime.setBlurAutoUpdateSafe(btnRestorePanel, false)
            com.messenger.prime.setBlurAutoUpdateSafe(layoutFindInPage, false)
        }
        super.onDismiss(dialog)
    }

    override fun onDestroyView() {
        inactivityHandler.removeCallbacksAndMessages(null)
        PrimePredictiveBack.isGestureLocked = false
        if (::layoutBottomBarContainer.isInitialized) {
            com.messenger.prime.setBlurAutoUpdateSafe(layoutBottomBarContainer, false)
            com.messenger.prime.setBlurAutoUpdateSafe(btnRestorePanel, false)
            com.messenger.prime.setBlurAutoUpdateSafe(layoutFindInPage, false)
        }
        exitCustomFullscreenView()
        pendingFilePathCallback?.onReceiveValue(null)
        pendingFilePathCallback = null
        try {
            popupRedirectWebView?.let { temp ->
                temp.stopLoading()
                temp.destroy()
            }
            popupRedirectWebView = null
        } catch (_: Exception) {}
        try {
            if (::webView.isInitialized) {
                (webView.parent as? ViewGroup)?.removeView(webView)
                webView.stopLoading()
                webView.loadUrl("about:blank")
                webView.webChromeClient = null
                webView.webViewClient = WebViewClient()
                webView.removeAllViews()
                webView.destroy()
            }
        } catch (e: Exception) {
            Log.e("BrowserDebug", "Error destroying webView", e)
        }
        super.onDestroyView()
    }

    private fun bindViews(root: View) {
        layoutBrowserHeader = root.findViewById(R.id.layoutBrowserHeader)
        layoutBrowserFullscreenVideo = root.findViewById(R.id.layoutBrowserFullscreenVideo)
        tvPageTitle = root.findViewById(R.id.tvPageTitle)
        ivSecurityStatus = root.findViewById(R.id.ivSecurityStatus)
        webView = root.findViewById(R.id.webView)
        progressBar = root.findViewById(R.id.progressBar)

        layoutBottomBarContainer = root.findViewById(R.id.layoutBottomBarContainer)
        layoutControlsRow = root.findViewById(R.id.layoutControlsRow)
        layoutSiteInfoRow = root.findViewById(R.id.layoutSiteInfoRow)
        btnRestorePanel = root.findViewById(R.id.btnRestorePanel)

        btnBackClose = root.findViewById(R.id.btnBackClose)
        btnForward = root.findViewById(R.id.btnForward)
        cardAddressBar = root.findViewById(R.id.cardAddressBar)
        ivAddressSearchIcon = root.findViewById(R.id.ivAddressSearchIcon)
        etAddressInput = root.findViewById(R.id.etAddressInput)
        btnGoOrRefresh = root.findViewById(R.id.btnGoOrRefresh)
        btnMenu = root.findViewById(R.id.btnMenu)

        layoutFindInPage = root.findViewById(R.id.layoutFindInPage)
        etFindQuery = root.findViewById(R.id.etFindQuery)
        tvFindMatches = root.findViewById(R.id.tvFindMatches)
        btnFindPrev = root.findViewById(R.id.btnFindPrev)
        btnFindNext = root.findViewById(R.id.btnFindNext)
        btnFindClose = root.findViewById(R.id.btnFindClose)
    }

    private fun updateBackButtonEnabled() {
        webBackPressedCallback.isEnabled = customVideoView != null ||
            (::webView.isInitialized && webView.canGoBack())
    }

    private fun exitCustomFullscreenView() {
        val current = customVideoView ?: return
        customVideoView = null
        if (::layoutBrowserFullscreenVideo.isInitialized) {
            layoutBrowserFullscreenVideo.removeView(current)
            layoutBrowserFullscreenVideo.visibility = View.GONE
        }
        try {
            customViewCallback?.onCustomViewHidden()
        } catch (_: Throwable) {}
        customViewCallback = null
        updateBackButtonEnabled()
    }

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    private fun setupWebView() {
        val context = requireContext()
        val settings = webView.settings

        settings.javaScriptEnabled = BrowserPreferences.isJavaScriptEnabled(context)
        settings.domStorageEnabled = true
        @Suppress("DEPRECATION")
        settings.databaseEnabled = true
        settings.allowFileAccess = true
        settings.allowContentAccess = true
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.setSupportZoom(true)
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        val lowEnd = isLowEndBrowserMode()
        settings.mediaPlaybackRequiresUserGesture = lowEnd
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.setSupportMultipleWindows(true)
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            settings.offscreenPreRaster = !lowEnd
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings.safeBrowsingEnabled = true
            webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true)
        }
        webView.isVerticalScrollBarEnabled = true
        webView.isHorizontalScrollBarEnabled = false
        webView.overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            try {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(
                    settings,
                    SettingsSupport.isDarkThemeActive(context)
                )
            } catch (_: Throwable) {}
        }

        defaultMobileUserAgent = settings.userAgentString.orEmpty()
        isDesktopUserAgent = BrowserPreferences.isDesktopModeEnabled(context)
        settings.userAgentString = if (isDesktopUserAgent) desktopUserAgent else defaultMobileUserAgent

        val cookieManager = CookieManager.getInstance()
        val cookiesEnabled = BrowserPreferences.areCookiesEnabled(context)
        cookieManager.setAcceptCookie(cookiesEnabled)
        cookieManager.setAcceptThirdPartyCookies(webView, cookiesEnabled)

        webView.isFocusable = true
        webView.isFocusableInTouchMode = true

        webView.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    if (::etAddressInput.isInitialized && etAddressInput.hasFocus()) {
                        etAddressInput.clearFocus()
                        v.requestFocus()
                    }
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!v.canScrollVertically(-1) && event.y > 40) {
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                    } else {
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                }
            }
            false
        }

        webView.setDownloadListener { downloadUrl, userAgent, contentDisposition, mimetype, contentLength ->
            DownloadsManager.downloadBrowserFile(
                context = requireContext(),
                downloadUrl = downloadUrl,
                userAgent = userAgent,
                contentDisposition = contentDisposition,
                mimetype = mimetype,
                contentLength = contentLength
            )
        }

        webView.setOnObservableScrollChangeListener { _, scrollY, _, oldScrollY ->
            val now = SystemClock.elapsedRealtime()

            // Pause live BlurView capture during active WebView scroll to keep 60/120fps smooth
            if (!isActivelyScrolling) {
                isActivelyScrolling = true
                if (::layoutBottomBarContainer.isInitialized) {
                    com.messenger.prime.setBlurAutoUpdateSafe(layoutBottomBarContainer, false)
                }
            }
            inactivityHandler.removeCallbacks(scrollSettleRunnable)
            inactivityHandler.postDelayed(scrollSettleRunnable, 140L)

            if (!isLoadingPage) {
                if (scrollY <= 15 || now - lastScrollProgressUpdateMs >= 150L) {
                    lastScrollProgressUpdateMs = now
                    val scrollProgress = webView.getScrollPercentage()
                    if (scrollY <= 15 || kotlin.math.abs(scrollProgress - lastScrollProgressPercent) >= 2) {
                        lastScrollProgressPercent = scrollProgress
                        updateProgressBar(scrollProgress, animate = false)
                    }
                }
            }

            if (isPanelHiddenCompletely) return@setOnObservableScrollChangeListener

            val dy = scrollY - oldScrollY
            if (scrollY <= 15) {
                expandBottomBar()
            } else if (now - lastBarToggleMs >= 280L) {
                if (dy > 28) {
                    lastBarToggleMs = now
                    collapseBottomBar()
                } else if (dy < -28) {
                    lastBarToggleMs = now
                    expandBottomBar()
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (newProgress < 100) {
                    isLoadingPage = true
                    updateProgressBar(newProgress, animate = true)
                } else {
                    isLoadingPage = false
                    val scrollProgress = webView.getScrollPercentage()
                    lastScrollProgressPercent = scrollProgress
                    updateProgressBar(scrollProgress, animate = true)
                }
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                updateNavigationState(view?.url)
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view == null) {
                    callback?.onCustomViewHidden()
                    return
                }
                if (customVideoView != null) {
                    callback?.onCustomViewHidden()
                    return
                }
                customVideoView = view
                customViewCallback = callback
                layoutBrowserFullscreenVideo.removeAllViews()
                layoutBrowserFullscreenVideo.addView(
                    view,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
                layoutBrowserFullscreenVideo.visibility = View.VISIBLE
                updateBackButtonEnabled()
            }

            override fun onHideCustomView() {
                exitCustomFullscreenView()
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request == null) return
                val ctx = activity ?: run {
                    request.deny()
                    return
                }
                val allowed = ArrayList<String>()
                for (res in request.resources) {
                    when (res) {
                        PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID -> allowed.add(res)
                        PermissionRequest.RESOURCE_VIDEO_CAPTURE -> {
                            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) ==
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                allowed.add(res)
                            }
                        }
                        PermissionRequest.RESOURCE_AUDIO_CAPTURE -> {
                            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                allowed.add(res)
                            }
                        }
                    }
                }
                if (allowed.isNotEmpty()) {
                    request.grant(allowed.toTypedArray())
                } else {
                    request.deny()
                }
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                pendingFilePathCallback?.onReceiveValue(null)
                pendingFilePathCallback = filePathCallback
                return try {
                    val intent = fileChooserParams?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                    }
                    fileChooserLauncher.launch(intent)
                    true
                } catch (_: Exception) {
                    pendingFilePathCallback = null
                    false
                }
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                if (!isUserGesture) return false
                val now = SystemClock.elapsedRealtime()
                if (now - lastPopupCreateMs < 1500L) return false
                lastPopupCreateMs = now

                val result = view?.hitTestResult
                val data = result?.extra
                if (!data.isNullOrEmpty()) {
                    view.loadUrl(data)
                    return true
                }
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val ctx = context ?: return false
                try {
                    popupRedirectWebView?.destroy()
                } catch (_: Exception) {}
                val tempWebView = WebView(ctx).apply {
                    settings.javaScriptEnabled = BrowserPreferences.isJavaScriptEnabled(ctx)
                    webViewClient = object : WebViewClient() {
                        private var forwarded = false
                        override fun shouldOverrideUrlLoading(
                            w: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val target = request?.url?.toString()
                            if (!forwarded && !target.isNullOrEmpty() && target != "about:blank") {
                                forwarded = true
                                forwardPopupUrl(target, this@apply)
                            }
                            return true
                        }

                        override fun onPageStarted(w: WebView?, url: String?, favicon: Bitmap?) {
                            if (!forwarded && !url.isNullOrEmpty() && url != "about:blank") {
                                forwarded = true
                                forwardPopupUrl(url, this@apply)
                            }
                        }
                    }
                }
                popupRedirectWebView = tempWebView
                transport.webView = tempWebView
                resultMsg.sendToTarget()
                return true
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                return handleUrlLoading(url)
            }

            @Deprecated("Deprecated in Java")
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                if (url == null) return false
                return handleUrlLoading(url)
            }

            private fun handleUrlLoading(url: String): Boolean {
                val lowerUrl = url.lowercase()
                if (lowerUrl.startsWith("http://") || lowerUrl.startsWith("https://") ||
                    lowerUrl.startsWith("about:") || lowerUrl.startsWith("file://")
                ) {
                    return false
                }
                if (lowerUrl.startsWith("intent://") || lowerUrl.startsWith("intent:")) {
                    return try {
                        val intent = Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
                        if (intent != null) {
                            val packageManager = context.packageManager
                            if (intent.resolveActivity(packageManager) != null) {
                                startActivity(intent)
                                return true
                            }
                            val fallbackUrl = intent.getStringExtra("browser_fallback_url")
                            if (!fallbackUrl.isNullOrEmpty()) {
                                webView.loadUrl(fallbackUrl)
                                return true
                            }
                        }
                        true
                    } catch (e: Exception) {
                        Log.e("BrowserDebug", "Error handling intent scheme: $url", e)
                        true
                    }
                }
                return try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    startActivity(intent)
                    true
                } catch (e: Exception) {
                    Log.e("BrowserDebug", "Error opening external app for url: $url", e)
                    true
                }
            }

            override fun onReceivedSslError(
                view: WebView?,
                handler: SslErrorHandler?,
                error: android.net.http.SslError?
            ) {
                handler?.cancel()
                tvPageTitle.text = "Ошибка SSL-сертификата"
                ivSecurityStatus.setImageResource(R.drawable.ic_globe)
                ivSecurityStatus.setColorFilter(
                    ContextCompat.getColor(requireContext(), R.color.prime_text_secondary)
                )
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    tvPageTitle.text = "Ошибка загрузки страницы"
                }
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                isLoadingPage = true
                lastScrollProgressPercent = -1
                updateProgressBar(0, animate = false)
                updateNavigationState(url)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                isLoadingPage = false
                val scrollProgress = webView.getScrollPercentage()
                lastScrollProgressPercent = scrollProgress
                updateProgressBar(scrollProgress, animate = true)
                updateNavigationState(url)
            }
        }

        webView.setFindListener { activeMatchOrdinal, numberOfMatches, isDoneCounting ->
            if (isDoneCounting) {
                tvFindMatches.text = if (numberOfMatches == 0) {
                    "0/0"
                } else {
                    "${activeMatchOrdinal + 1}/$numberOfMatches"
                }
            }
        }
    }

    private fun forwardPopupUrl(url: String, tempWebView: WebView) {
        if (::webView.isInitialized && isAdded) {
            webView.loadUrl(url)
        }
        tempWebView.post {
            try {
                tempWebView.stopLoading()
                tempWebView.destroy()
            } catch (_: Exception) {}
            if (popupRedirectWebView === tempWebView) {
                popupRedirectWebView = null
            }
        }
    }

    private fun setupListeners() {
        layoutBrowserHeader.setOnClickListener {
            dismiss()
        }

        btnRestorePanel.setOnClickListener {
            restorePanelCompletely()
        }

        setupDraggableRestoreButton()

        layoutSiteInfoRow.setOnClickListener {
            if (isBottomBarCollapsed) {
                expandBottomBar()
            }
        }

        btnBackClose.setOnClickListener {
            it.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
            if (customVideoView != null) {
                exitCustomFullscreenView()
            } else if (webView.canGoBack()) {
                webView.goBack()
            } else {
                dismiss()
            }
        }

        btnForward.setOnClickListener {
            it.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
            if (webView.canGoForward()) {
                webView.goForward()
            }
        }

        btnGoOrRefresh.setOnClickListener {
            it.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
            if (etAddressInput.hasFocus()) {
                performSearchFromInput()
            } else if (isLoadingPage) {
                webView.stopLoading()
                isLoadingPage = false
                updateNavigationState(webView.url)
            } else {
                webView.reload()
            }
        }

        val focusAndShowAddressKeyboard = View.OnClickListener {
            expandBottomBar()
            if (!etAddressInput.hasFocus()) {
                etAddressInput.requestFocus()
            }
            showKeyboard(etAddressInput)
        }
        cardAddressBar.setOnClickListener(focusAndShowAddressKeyboard)
        etAddressInput.setOnClickListener(focusAndShowAddressKeyboard)

        etAddressInput.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                expandBottomBar()
                etAddressInput.selectAll()
                btnGoOrRefresh.setImageResource(R.drawable.ic_send)
                ivAddressSearchIcon.setImageResource(R.drawable.ic_search)
                showKeyboard(etAddressInput)
            } else {
                btnGoOrRefresh.setImageResource(R.drawable.ic_refresh)
                ivAddressSearchIcon.setImageResource(R.drawable.ic_globe)
            }
        }

        etAddressInput.setOnEditorActionListener { _, actionId, event ->
            val isAction = actionId == EditorInfo.IME_ACTION_GO ||
                actionId == EditorInfo.IME_ACTION_SEARCH ||
                actionId == EditorInfo.IME_ACTION_DONE ||
                actionId == EditorInfo.IME_ACTION_SEND ||
                (actionId == EditorInfo.IME_NULL && event?.action == KeyEvent.ACTION_DOWN)
            if (isAction) {
                performSearchFromInput()
                true
            } else {
                false
            }
        }

        etAddressInput.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_UP) {
                performSearchFromInput()
                true
            } else {
                false
            }
        }

        btnMenu.setOnClickListener { v ->
            v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
            showBrowserOptionsMenu(v)
        }

        etFindQuery.setOnClickListener {
            etFindQuery.requestFocus()
            showKeyboard(etFindQuery)
        }

        etFindQuery.setOnEditorActionListener { _, actionId, event ->
            val isAction = actionId == EditorInfo.IME_ACTION_SEARCH ||
                actionId == EditorInfo.IME_ACTION_DONE ||
                (actionId == EditorInfo.IME_NULL && event?.action == KeyEvent.ACTION_DOWN)
            if (isAction) {
                webView.findNext(true)
                hideKeyboard(etFindQuery)
                true
            } else {
                false
            }
        }

        etFindQuery.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                pendingFindRunnable?.let { inactivityHandler.removeCallbacks(it) }
                val query = s?.toString().orEmpty()
                if (query.isEmpty()) {
                    webView.clearMatches()
                    tvFindMatches.text = "0/0"
                } else {
                    val r = Runnable {
                        if (isAdded && ::webView.isInitialized) {
                            webView.findAllAsync(query)
                        }
                    }
                    pendingFindRunnable = r
                    inactivityHandler.postDelayed(r, 180L)
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        btnFindPrev.setOnClickListener {
            it.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
            webView.findNext(false)
        }
        btnFindNext.setOnClickListener {
            it.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
            webView.findNext(true)
        }
        btnFindClose.setOnClickListener {
            it.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
            setFindInPageVisible(false)
            webView.clearMatches()
            hideKeyboard(etFindQuery)
        }
    }

    private fun setFindInPageVisible(visible: Boolean) {
        if (!::layoutFindInPage.isInitialized) return
        val targetVis = if (visible) View.VISIBLE else View.GONE
        if (layoutFindInPage.visibility == targetVis) return
        val rootContainer = view as? ViewGroup
        val animDisabled = context?.let { com.messenger.prime.PrimeTransitions.areAnimationsDisabled(it) } == true
        if (rootContainer != null && !animDisabled) {
            val transition = androidx.transition.TransitionSet().apply {
                addTransition(androidx.transition.Fade())
                addTransition(androidx.transition.ChangeBounds())
                duration = 180
                interpolator = androidx.interpolator.view.animation.FastOutSlowInInterpolator()
            }
            androidx.transition.TransitionManager.beginDelayedTransition(rootContainer, transition)
        }
        layoutFindInPage.visibility = targetVis
    }

    private fun performSearchFromInput() {
        val query = etAddressInput.text.toString().trim()
        if (query.isNotEmpty()) {
            val destinationUrl = BrowserPreferences.buildSearchOrUrl(requireContext(), query)
            webView.loadUrl(destinationUrl)
        }
        etAddressInput.clearFocus()
        hideKeyboard(etAddressInput)
    }

    private fun updateProgressBar(progress: Int, animate: Boolean = true) {
        if (::progressBar.isInitialized) {
            val targetProgress = progress.coerceIn(0, 100)
            val allowAnim = animate && context?.let { !com.messenger.prime.PrimeTransitions.areAnimationsDisabled(it) } == true
            if (allowAnim) {
                progressBar.setProgress(targetProgress, true)
            } else {
                progressBar.progress = targetProgress
            }
        }
    }

    private fun collapseBottomBar() {
        if (isBottomBarCollapsed || (::etAddressInput.isInitialized && etAddressInput.hasFocus()) ||
            (::layoutFindInPage.isInitialized && layoutFindInPage.visibility == View.VISIBLE)
        ) return
        isBottomBarCollapsed = true

        inactivityHandler.removeCallbacks(expandRunnable)
        inactivityHandler.postDelayed(expandRunnable, 3500L)

        val container = layoutBottomBarContainer as? ViewGroup ?: return
        val transition = androidx.transition.TransitionSet().apply {
            addTransition(androidx.transition.Fade())
            addTransition(androidx.transition.ChangeBounds())
            duration = 200
            interpolator = androidx.interpolator.view.animation.FastOutSlowInInterpolator()
        }
        androidx.transition.TransitionManager.beginDelayedTransition(container, transition)
        layoutControlsRow.visibility = View.GONE
    }

    private fun expandBottomBar() {
        inactivityHandler.removeCallbacks(expandRunnable)
        if (!isBottomBarCollapsed) return
        isBottomBarCollapsed = false

        val container = layoutBottomBarContainer as? ViewGroup ?: return
        val transition = androidx.transition.TransitionSet().apply {
            addTransition(androidx.transition.Fade())
            addTransition(androidx.transition.ChangeBounds())
            duration = 200
            interpolator = androidx.interpolator.view.animation.FastOutSlowInInterpolator()
        }
        androidx.transition.TransitionManager.beginDelayedTransition(container, transition)
        layoutControlsRow.visibility = View.VISIBLE
    }

    private fun isLowEndBrowserMode(): Boolean {
        val ctx = context ?: return false
        if (com.messenger.prime.PrimeTransitions.areAnimationsDisabled(ctx)) return true
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        if (am?.isLowRamDevice == true) return true
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        return pm?.isPowerSaveMode == true
    }

    private fun setupBlurView(view: View) {
        try {
            val dialog = dialog as? BottomSheetDialog ?: return
            val targetRootView = dialog.findViewById<ViewGroup>(com.google.android.material.R.id.design_bottom_sheet)
                ?: (view.rootView as? ViewGroup)
                ?: (view as? ViewGroup)

            if (targetRootView != null) {
                val ctx = requireContext()
                val overlayColor = com.messenger.prime.getDefaultBlurOverlayColor(ctx)
                val radius = if (isLowEndBrowserMode()) 0f else 12f

                (layoutBottomBarContainer as? eightbitlab.com.blurview.BlurView)?.setupBlur(
                    rootView = targetRootView,
                    blurRadius = radius,
                    tintColor = overlayColor
                )

                (btnRestorePanel as? eightbitlab.com.blurview.BlurView)?.setupBlur(
                    rootView = targetRootView,
                    blurRadius = radius,
                    tintColor = overlayColor
                )

                (layoutFindInPage as? eightbitlab.com.blurview.BlurView)?.setupBlur(
                    rootView = targetRootView,
                    blurRadius = radius,
                    tintColor = overlayColor
                )
            }
        } catch (e: Exception) {
            Log.e("BrowserDebug", "Error setting up BlurView", e)
        }
    }

    private fun hidePanelCompletely() {
        if (isPanelHiddenCompletely) return
        isPanelHiddenCompletely = true
        inactivityHandler.removeCallbacks(expandRunnable)

        val rootContainer = view as? ViewGroup ?: return
        val transition = androidx.transition.TransitionSet().apply {
            addTransition(androidx.transition.Fade())
            addTransition(androidx.transition.ChangeBounds())
            duration = 200
            interpolator = androidx.interpolator.view.animation.FastOutSlowInInterpolator()
        }
        androidx.transition.TransitionManager.beginDelayedTransition(rootContainer, transition)
        layoutBottomBarContainer.visibility = View.GONE
        btnRestorePanel.visibility = View.VISIBLE
    }

    private fun restorePanelCompletely() {
        if (!isPanelHiddenCompletely) return
        isPanelHiddenCompletely = false
        isBottomBarCollapsed = false

        val rootContainer = view as? ViewGroup ?: return
        val transition = androidx.transition.TransitionSet().apply {
            addTransition(androidx.transition.Fade())
            addTransition(androidx.transition.ChangeBounds())
            duration = 200
            interpolator = androidx.interpolator.view.animation.FastOutSlowInInterpolator()
        }
        androidx.transition.TransitionManager.beginDelayedTransition(rootContainer, transition)
        btnRestorePanel.visibility = View.GONE
        btnRestorePanel.translationX = 0f
        btnRestorePanel.translationY = 0f
        layoutBottomBarContainer.visibility = View.VISIBLE
        layoutControlsRow.visibility = View.VISIBLE
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupDraggableRestoreButton() {
        val touchSlop = android.view.ViewConfiguration.get(requireContext()).scaledTouchSlop
        var downRawX = 0f
        var downRawY = 0f
        var initialX = 0f
        var initialY = 0f
        var isDragging = false

        btnRestorePanel.setOnTouchListener { v, event ->
            val parent = v.parent as? ViewGroup ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    initialX = v.x
                    initialY = v.y
                    isDragging = false
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!isDragging && Math.hypot(dx.toDouble(), dy.toDouble()) > touchSlop) {
                        isDragging = true
                    }
                    if (isDragging) {
                        val newX = (initialX + dx).coerceIn(0f, (parent.width - v.width).toFloat())
                        val newY = (initialY + dy).coerceIn(0f, (parent.height - v.height).toFloat())
                        v.x = newX
                        v.y = newY
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                    if (!isDragging) {
                        v.performClick()
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                    true
                }
                else -> false
            }
        }
    }

    private fun updateNavigationState(currentUrl: String? = webView.url) {
        val canGoBack = webView.canGoBack()
        val canGoForward = webView.canGoForward()
        updateBackButtonEnabled()

        btnBackClose.setImageResource(R.drawable.ic_arrow_back)
        btnBackClose.alpha = if (canGoBack) 1.0f else 0.5f

        if (canGoForward) {
            btnForward.isEnabled = true
            btnForward.alpha = 1.0f
        } else {
            btnForward.isEnabled = false
            btnForward.alpha = 0.4f
        }

        if (!etAddressInput.hasFocus()) {
            if (!currentUrl.isNullOrEmpty()) {
                etAddressInput.setText(currentUrl)
            }
            btnGoOrRefresh.setImageResource(if (isLoadingPage) R.drawable.ic_close else R.drawable.ic_refresh)
        }

        val host = if (!currentUrl.isNullOrEmpty()) Uri.parse(currentUrl).host ?: currentUrl else ""
        val isHttps = currentUrl?.startsWith("https://", ignoreCase = true) == true

        if (isHttps) {
            ivSecurityStatus.setImageResource(R.drawable.ic_lock_closed)
            ivSecurityStatus.setColorFilter(ContextCompat.getColor(requireContext(), R.color.prime_brand))
            val title = webView.title
            tvPageTitle.text = if (!title.isNullOrEmpty() && title != currentUrl) {
                "$title ($host)"
            } else {
                if (host.isNotEmpty()) "$host — Защищенное соединение" else "Загрузка..."
            }
        } else {
            ivSecurityStatus.setImageResource(R.drawable.ic_globe)
            ivSecurityStatus.setColorFilter(ContextCompat.getColor(requireContext(), R.color.prime_text_secondary))
            val title = webView.title
            tvPageTitle.text = if (!title.isNullOrEmpty() && title != currentUrl) {
                "$title ($host)"
            } else {
                if (host.isNotEmpty()) "$host — Незащищенное соединение" else "Загрузка..."
            }
        }
    }

    private fun showBrowserOptionsMenu(anchorView: View) {
        val desktopTitle = if (isDesktopUserAgent) "Мобильная версия" else "Версия для ПК"
        PrimePopupMenu.create(requireContext(), anchorView)
            .addItem(1, "Поиск на странице", R.drawable.ic_search) {
                setFindInPageVisible(true)
                etFindQuery.requestFocus()
                showKeyboard(etFindQuery)
            }
            .addItem(11, "Открыть в плеере", R.drawable.ic_video) {
                val url = webView.url ?: etAddressInput.text.toString()
                if (url.isNotBlank()) {
                    MediaPlayerActivity.openExternalVideo(requireContext(), url, webView.title)
                }
            }
            .addItem(2, "Обновить страницу", R.drawable.ic_refresh) {
                webView.reload()
            }
            .addItem(3, desktopTitle, R.drawable.ic_desktop) {
                toggleDesktopMode()
            }
            .addItem(4, "Скопировать ссылку", R.drawable.ic_copy) {
                copyCurrentUrl()
            }
            .addItem(5, "Поделиться", R.drawable.ic_share) {
                shareCurrentUrl()
            }
            .addItem(10, "Загрузки", R.drawable.ic_download) {
                val hostActivity = activity
                dismissAllowingStateLoss()
                if (hostActivity != null && !hostActivity.isFinishing && !hostActivity.isDestroyed) {
                    SearchHubActivity.openWithPermissionCheck(hostActivity, initialTab = "files")
                }
            }
            .addItem(6, "Открыть в браузере", R.drawable.ic_globe) {
                openExternalBrowser()
            }
            .addItem(7, "Настройки браузера", R.drawable.ic_settings) {
                openBrowserSettings()
            }
            .addItem(8, "Очистить кэш сайта", R.drawable.ic_trash) {
                clearSiteData()
            }
            .addItem(9, "Скрыть панель полностью", R.drawable.ic_hide_panel) {
                hidePanelCompletely()
            }
            .show()
    }

    private fun toggleDesktopMode() {
        isDesktopUserAgent = !isDesktopUserAgent
        BrowserPreferences.setDesktopModeEnabled(requireContext(), isDesktopUserAgent)
        if (isDesktopUserAgent) {
            webView.settings.userAgentString = desktopUserAgent
            PrimeNotification.show(requireContext(), "Включена версия для ПК")
        } else {
            webView.settings.userAgentString = defaultMobileUserAgent
            PrimeNotification.show(requireContext(), "Включена мобильная версия")
        }
        webView.reload()
    }

    private fun copyCurrentUrl() {
        val url = webView.url ?: etAddressInput.text.toString()
        val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("URL", url)
        clipboard.setPrimaryClip(clip)
        PrimeNotification.show(requireContext(), "Ссылка скопирована")
    }

    private fun shareCurrentUrl() {
        val url = webView.url ?: etAddressInput.text.toString()
        try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_TEXT, url)
                type = "text/plain"
            }
            val shareIntent = Intent.createChooser(sendIntent, "Поделиться ссылкой")
            startActivity(shareIntent)
        } catch (_: Exception) {
            PrimeNotification.show(requireContext(), "Не удалось поделиться")
        }
    }

    private fun openExternalBrowser() {
        val url = webView.url ?: etAddressInput.text.toString()
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(intent)
        } catch (_: Exception) {
            PrimeNotification.show(requireContext(), "Не удалось открыть браузер")
        }
    }

    private fun openBrowserSettings() {
        try {
            val intent = Intent(requireContext(), SettingsActivity::class.java)
            startActivity(intent)
        } catch (_: Exception) {
            // Ignore
        }
    }

    private fun clearSiteData() {
        webView.clearCache(true)
        webView.clearHistory()
        PrimeNotification.show(requireContext(), "Кэш браузера очищен")
    }

    private fun showKeyboard(view: View) {
        view.requestFocus()
        view.post {
            if (!isAdded) return@post
            dialog?.window?.let { w ->
                w.clearFlags(
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
                )
                WindowCompat.getInsetsController(w, view).show(WindowInsetsCompat.Type.ime())
            }
            val imm = context?.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun hideKeyboard(view: View) {
        dialog?.window?.let { w ->
            WindowCompat.getInsetsController(w, view).hide(WindowInsetsCompat.Type.ime())
        }
        val imm = context?.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
    }
}
