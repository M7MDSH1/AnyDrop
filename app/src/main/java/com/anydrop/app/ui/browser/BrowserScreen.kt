package com.anydrop.app.ui.browser

import com.anydrop.app.ui.theme.AccentText
import android.view.GestureDetector
import androidx.compose.runtime.saveable.rememberSaveable
import android.os.Parcel
import android.os.Bundle
import android.os.Looper
import android.os.Handler
import android.view.MotionEvent
import android.os.SystemClock
import com.anydrop.app.engine.YouTubeAds
import androidx.webkit.ScriptHandler
import com.anydrop.app.ui.components.PillStyle
import com.anydrop.app.ui.components.PillButton
import com.anydrop.app.data.repository.SettingsRepository
import androidx.compose.material.icons.filled.Shield
import com.anydrop.app.engine.AdBlocker
import java.util.concurrent.atomic.AtomicInteger
import android.os.Message
import com.anydrop.app.ui.theme.AppFont
import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.view.View
import androidx.compose.animation.core.VectorConverter
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.core.view.doOnAttach
import kotlin.math.sign
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.CoroutineScope
import kotlin.math.abs
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import com.anydrop.app.ui.player.FullScreen
import kotlinx.coroutines.launch
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.webkit.WebViewCompat
import com.anydrop.app.R
import com.anydrop.app.data.repository.BrowserSite
import com.anydrop.app.data.repository.BrowserSitesRepository
import com.anydrop.app.data.repository.BrowserHistoryRepository
import com.anydrop.app.data.repository.DownloadRepository
import com.anydrop.app.data.repository.HistoryEntry
import com.anydrop.app.data.repository.HistoryList
import com.anydrop.app.data.repository.DownloadQueue
import com.anydrop.app.data.repository.DownloadRequest
import com.anydrop.app.data.repository.LibraryRepository
import com.anydrop.app.engine.Magnet
import com.anydrop.app.engine.MediaCandidate
import com.anydrop.app.engine.MediaProbe
import com.anydrop.app.engine.MediaSniffer
import com.anydrop.app.engine.PageScan
import com.anydrop.app.engine.YtDlpEngine.FormatInfo
import com.anydrop.app.engine.toFormatInfos
import com.anydrop.app.ui.components.MediaThumb
import com.anydrop.app.ui.theme.TextMuted
import com.anydrop.app.ui.components.AppMark
import com.anydrop.app.ui.theme.TextFaint
import com.anydrop.app.ui.theme.Amber
import com.anydrop.app.ui.theme.Black
import com.anydrop.app.ui.theme.DarkGray
import com.anydrop.app.ui.theme.Hairline
import com.anydrop.app.ui.theme.LedRed
import com.anydrop.app.ui.theme.LightGray
import com.anydrop.app.ui.theme.MediumGray
import com.anydrop.app.ui.theme.OnAccent
import com.anydrop.app.ui.theme.White
import com.anydrop.app.ui.theme.tracked
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.delay
import java.net.URLEncoder
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.Collections
import javax.inject.Inject

/**
 * The in-app browser (Snaptube-style): browse any site; every page is watched for media
 * with the same sniffer the deck's no-login extractor uses. Held above the nav graph so
 * switching tabs keeps the page and its history.
 */
@Stable
class BrowserState(private val appContext: Context) {

    var webView: WebView? = null
        private set
    var currentUrl by mutableStateOf<String?>(null)
        private set
    var pageTitle by mutableStateOf("")
        private set
    var progress by mutableIntStateOf(0)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var canGoBack by mutableStateOf(false)
        private set
    var canGoForward by mutableStateOf(false)
        private set

    /** The site's little picture once the page gives it, for the tab list. */
    var icon by mutableStateOf<Bitmap?>(null)
        private set

    /** A small picture of the page as it last was on screen, for the grid of tabs. */
    var preview by mutableStateOf<Bitmap?>(null)
        internal set

    /**
     * The tab's picture is over its page until the page has drawn: a page coming back in a new
     * WebView (the tab had let go of its own), or a WebView just put back on screen (a black frame).
     */
    var covered by mutableStateOf(false)
        internal set

    /** Takes [preview] from the page on screen; the start page has none. */
    fun capturePreview() {
        val wv = webView ?: return
        if (covered) return // nothing drawn yet (it came out black): the picture it had stays
        if (currentUrl == null) {
            preview = null
            return
        }
        if (wv.width == 0 || wv.height == 0) return
        val ratio = PREVIEW_WIDTH.toFloat() / wv.width
        runCatching {
            val picture = Bitmap.createBitmap(PREVIEW_WIDTH, (wv.height * ratio).toInt().coerceAtLeast(1), Bitmap.Config.RGB_565)
            android.graphics.Canvas(picture).apply {
                scale(ratio, ratio)
                translate(-wv.scrollX.toFloat(), -wv.scrollY.toFloat())
                wv.draw(this)
            }
            picture
        }.onSuccess { preview = it }
    }

    /** A link a finger was held on: the screen offers to open it in a new tab. */
    var heldLink by mutableStateOf<String?>(null)

    /** The page (address and title) this tab last put in the history: showing the tab again doesn't move it up. */
    var recordedVisit: String? = null

    // Desktop mode is remembered per site (like Chrome's "Desktop site"). Bumped on every
    // change so [desktopMode] is re-read.
    private val desktopPrefs = appContext.getSharedPreferences("anydrop_browser_desktop", Context.MODE_PRIVATE)
    private var desktopPrefsVersion by mutableIntStateOf(0)

    /** Whether the page on screen is shown as the desktop site. */
    val desktopMode: Boolean
        get() {
            desktopPrefsVersion
            return wantsDesktop(currentUrl)
        }
    var scan by mutableStateOf<PageScan?>(null)
        private set

    // "Translate page" is remembered per site too.
    private val translatePrefs = appContext.getSharedPreferences("anydrop_browser_translate", Context.MODE_PRIVATE)
    private var translatePrefsVersion by mutableIntStateOf(0)

    /** Whether the site on screen is shown in the phone's language (see [PageTweaks.translateJs]). */
    val translating: Boolean
        get() {
            translatePrefsVersion
            return translates(currentUrl)
        }

    private fun translates(url: String?): Boolean = siteKey(url)?.let { translatePrefs.getBoolean(it, false) } == true

    private val phoneLocale: Locale get() = appContext.resources.configuration.locales[0]

    /** The language pages are translated into: the one picked on the message, else the phone's. */
    val translateTarget: String
        get() {
            translatePrefsVersion
            return translatePrefs.getString(KEY_TRANSLATE_TARGET, null) ?: PageTweaks.translateLanguage(phoneLocale)
        }

    /**
     * Another language, picked on the message: kept for every site, and the page on screen
     * follows at once (translated now, or again if it already was).
     */
    fun translateTo(language: String) {
        translatePrefs.edit().putString(KEY_TRANSLATE_TARGET, language).apply()
        translatePrefsVersion++
        if (!translating) return toggleTranslate()
        translatePrompt = null
        // Still ticked, so the page comes back in the new language.
        webView?.evaluateJavascript(PageTweaks.TRANSLATE_RESET_JS, null)
    }

    private fun translate(view: WebView) = view.evaluateJavascript(PageTweaks.translateJs(translateTarget), null)

    /** The message over the page about translating it: an offer, or word that it's done. */
    var translatePrompt by mutableStateOf<TranslatePrompt?>(null)
        private set

    // Sites that had their offer since the app started: one is enough.
    private val offeredSites = mutableSetOf<String>()

    fun dismissTranslatePrompt() {
        translatePrompt = null
    }

    /**
     * Offers to translate a page that is neither in the phone's language nor in the one pages
     * are translated into, once per site.
     */
    private fun offerTranslation(view: WebView, url: String?) {
        val key = siteKey(url) ?: return
        if (key in offeredSites || translatePrompt != null) return
        view.evaluateJavascript(PageTweaks.foreignPageJs(setOf(phoneLocale.toLanguageTag(), translateTarget))) { foreign ->
            // The answer can come after the page was left, or after the menu was used.
            if (foreign == "true" && siteKey(currentUrl) == key && !translates(currentUrl) && offeredSites.add(key)) {
                translatePrompt = TranslatePrompt.OFFER
            }
        }
    }

    /** Translates the site on screen, or shows it as written again, and remembers it. */
    fun toggleTranslate() {
        val key = siteKey(currentUrl) ?: return
        val wv = webView ?: return
        val on = !translatePrefs.getBoolean(key, false)
        translatePrefs.edit().apply { if (on) putBoolean(key, true) else remove(key) }.apply()
        translatePrefsVersion++
        translatePrompt = null
        // The choice is made here: no offer when the page comes back as written.
        offeredSites += key
        if (on) {
            translate(wv)
            awaitTranslation(wv, key)
        } else {
            wv.evaluateJavascript(PageTweaks.TRANSLATE_RESET_JS, null)
        }
    }

    /**
     * Asks the page how the translation went until it knows: done brings the message with
     * "Show original"; a site that refuses the translator is told so and unticked.
     */
    private fun awaitTranslation(view: WebView, key: String, tries: Int = 20) {
        view.postDelayed({
            view.evaluateJavascript(PageTweaks.TRANSLATE_STATE_JS) { state ->
                if (siteKey(currentUrl) != key || !translatePrefs.getBoolean(key, false)) return@evaluateJavascript
                when (state) {
                    "\"done\"" -> translatePrompt = TranslatePrompt.DONE
                    "\"failed\"" -> {
                        translatePrefs.edit().remove(key).apply()
                        translatePrefsVersion++
                        Toast.makeText(appContext, R.string.browser_translate_failed, Toast.LENGTH_LONG).show()
                    }
                    else -> if (tries > 0) awaitTranslation(view, key, tries - 1)
                }
            }
        }, 500)
    }

    // Ad blocker: the Settings switch, minus the sites the user allowed ads on.
    private val adsAllowedPrefs = appContext.getSharedPreferences("anydrop_browser_ads_allowed", Context.MODE_PRIVATE)
    private var adPrefsVersion by mutableIntStateOf(0)

    // Read on the network thread for every request, so plain fields, not Compose state.
    @Volatile private var pageHost: String? = null
    @Volatile private var blockingAds = false

    /** Requests answered by the ad blocker on this page. */
    val adsBlocked = AtomicInteger()

    /** The ad blocker is switched on in Settings. */
    val adBlockAvailable: Boolean get() = SettingsRepository.blockAds(appContext)

    /** Whether ads are blocked on the site on screen. */
    val adBlockOn: Boolean
        get() {
            adPrefsVersion
            return blocksAds(currentUrl)
        }

    /** A pop-up or ad page that was just refused; the screen offers to open it anyway. */
    var blockedPage by mutableStateOf<String?>(null)

    /** The page's video while its own full-screen button has it filling the screen. */
    var fullScreenView by mutableStateOf<View?>(null)
        private set

    /** That video is wider than tall: the screen turns for it, as in other browsers. */
    var fullScreenWide by mutableStateOf(false)
        private set
    private var fullScreenCallback: WebChromeClient.CustomViewCallback? = null

    /**
     * Finds out whether the video in full screen is wide. The page learns that it is in full
     * screen a moment after the browser does, so the question is asked again until it knows.
     * Getting a tall video wrong costs more than a late turn: turned sideways, it leaves full screen.
     *
     * shortcut: a player the page can't measure (a frame from another site) counts as wide, like
     * nearly all of them; ask the frame itself if tall ones turn up sideways.
     */
    private fun measureFullScreen(view: View, tries: Int = 10) {
        webView?.evaluateJavascript(WIDE_VIDEO_JS) { wide ->
            if (fullScreenView !== view) return@evaluateJavascript
            if (wide == "null" && tries > 0) view.postDelayed({ measureFullScreen(view, tries - 1) }, 100)
            else fullScreenWide = wide == "true"
        }
    }

    // The page whose video went to full screen, and how far down it was: WebView sends the
    // page to its top for full screen and leaves it there.
    private var pageInFullScreen: String? = null
    private var scrollBeforeFullScreen = 0

    /**
     * Puts [page] back where it was before full screen, unless another page took its place
     * meanwhile. Asked again for a moment: until the screen has turned back, the page is laid
     * out shorter and can't scroll that far yet.
     */
    private fun scrollBackTo(view: WebView, page: String?, y: Int, tries: Int = 20) {
        view.postDelayed({
            if (view.scrollY != y && fullScreenView == null && currentUrl == page) {
                view.scrollTo(view.scrollX, y)
                if (tries > 0) scrollBackTo(view, page, y, tries - 1)
            }
        }, 100)
    }

    /** Back to the page: its own exit button, Back, or the browser leaving the screen. */
    fun exitFullScreen() {
        val callback = fullScreenCallback ?: return
        fullScreenCallback = null
        fullScreenView = null
        fullScreenWide = false
        callback.onCustomViewHidden()
    }

    // Set by "Open" on a refused page: its redirects may pass through ad servers once.
    private var adPassOnce = false

    // YouTube's video ads need a script on its pages (see [YouTubeAds]); it's there only
    // while ads are blocked on YouTube.
    private var youTubeScript: ScriptHandler? = null

    private fun youTubeAdsBlocked(): Boolean = blocksAds("https://www.youtube.com/")

    /** Adds or removes the YouTube script to match the settings; pages loaded afterwards follow. */
    private fun syncYouTubeScript() {
        val wv = webView ?: return
        if (!MediaSniffer.documentStartSupported) return
        val wanted = youTubeAdsBlocked()
        if (wanted && youTubeScript == null) {
            youTubeScript = runCatching { WebViewCompat.addDocumentStartJavaScript(wv, YouTubeAds.JS, YouTubeAds.ORIGINS) }.getOrNull()
        } else if (!wanted) {
            youTubeScript?.let { runCatching { it.remove() } }
            youTubeScript = null
        }
    }

    /** Called when a page starts a file download itself (e.g. a "download video" link). */
    var onPageDownload: ((url: String, mime: String?, contentDisposition: String?) -> Unit)? = null

    /** Called when the page opens a magnet link. */
    var onTorrentLink: ((String) -> Unit)? = null

    private val network = Collections.synchronizedList(mutableListOf<MediaCandidate>())
    private var pendingUrl: String? = null
    private var clearHistoryOnBlank = false

    val showingStart: Boolean get() = currentUrl == null
    val foundCount: Int get() = scan?.let { it.videos.size + it.images.size } ?: 0

    val userAgent: String
        get() = webView?.settings?.userAgentString ?: MediaSniffer.mobileUserAgent(appContext)

    fun obtainWebView(context: Context): WebView {
        webView?.let { existing ->
            (existing.parent as? ViewGroup)?.removeView(existing)
            // Back on screen: the picture goes once the page is ready to draw there.
            existing.doOnAttach {
                existing.postVisualStateCallback(0, object : WebView.VisualStateCallback() {
                    override fun onComplete(requestId: Long) {
                        covered = false
                    }
                })
            }
            return existing
        }
        val wv = WebView(context)
        MediaSniffer.configure(wv, MediaSniffer.mobileUserAgent(context))
        // Pinch to zoom (desktop pages are shown zoomed out), without the old +/- buttons.
        wv.settings.builtInZoomControls = true
        wv.settings.displayZoomControls = false
        if (MediaSniffer.documentStartSupported) {
            WebViewCompat.addDocumentStartJavaScript(wv, PageTweaks.JS, setOf("*"))
        }
        // New windows come to onCreateWindow, where pop-ups are told apart from links.
        wv.settings.setSupportMultipleWindows(true)
        applyUserAgent(wv, pendingUrl)
        wv.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                val uri = request.url
                if (request.isForMainFrame) {
                    trackPage(uri.toString())
                } else if (blockingAds && AdBlocker.isAd(uri.host, pageHost)) {
                    adsBlocked.incrementAndGet()
                    return AdBlocker.blockedResponse(request)
                }
                MediaSniffer.classifyNetworkUrl(uri.toString(), request.requestHeaders)?.let { network.add(it) }
                return null
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url
                // The page starts another navigation: the window it opened before is out of the picture.
                if (request.isForMainFrame && !request.isRedirect) windowJump = null
                return when (uri.scheme) {
                    "http", "https" -> when {
                        PageTweaks.isAppInstallRedirect(uri) -> true
                        // A tap or a redirect that leads to an ad server: stay on the page.
                        request.isForMainFrame && blockingAds && !adPassOnce && AdBlocker.isAd(uri.host, pageHost) -> {
                            adsBlocked.incrementAndGet()
                            if (request.hasGesture()) blockedPage = uri.toString()
                            true
                        }
                        // A window the page opened on its own site forwards to another one without
                        // saying so: the site's own ad links, which no list of ad servers can know.
                        request.isForMainFrame && request.isRedirect && blockingAds && !adPassOnce &&
                            AdBlocker.hiddenForward(currentUrl, windowJump, uri.toString()) -> {
                            adsBlocked.incrementAndGet()
                            blockedPage = uri.toString()
                            windowJump = null
                            true
                        }
                        // Just after a touch, the page goes to another site, but not by the link tapped:
                        // a pop-under ad's redirect, from ad servers no list knows yet.
                        request.isForMainFrame && blockingAds && !adPassOnce && touchedRecently() &&
                            !request.isRedirect && AdBlocker.leavesSite(pageHost, uri.host, tappedLinkHost(view)) -> {
                            adsBlocked.incrementAndGet()
                            blockedPage = uri.toString()
                            followTappedLink(view)
                            true
                        }
                        // Moving to a site shown the other way (desktop/mobile): reload it with
                        // the matching browser identity.
                        request.isForMainFrame && applyUserAgent(view, uri.toString()) -> {
                            view.loadUrl(uri.toString())
                            true
                        }
                        else -> false
                    }
                    "magnet" -> {
                        onTorrentLink?.invoke(uri.toString())
                        true
                    }
                    "intent" -> {
                        // Sites try to bounce you into their app; stay here and follow only a
                        // web fallback (never an app-store one, which would just dead-end).
                        PageTweaks.webFallbackFor(uri.toString())?.let { view.loadUrl(it) }
                        true
                    }
                    else -> true
                }
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                // A new page: touches on the one before can't explain where this one goes.
                lastTouchAt = 0L
                tapped = false
                windowJump = null
                translatePrompt = null
                if (url == null || url == "about:blank") return
                // Back/forward into a site shown the other way: fetch it again as that.
                if (applyUserAgent(view, url)) {
                    view.reload()
                    return
                }
                if (url != currentUrl) {
                    resetFindings()
                    pageTitle = ""
                    icon = null
                }
                currentUrl = url
                // Judged by where it landed: a redirect may have taken it to another site.
                pageHost = runCatching { Uri.parse(url).host }.getOrNull()?.lowercase()
                blockingAds = blocksAds(url)
                isLoading = true
                if (!MediaSniffer.documentStartSupported) {
                    view.evaluateJavascript(MediaSniffer.CORE_JS, null)
                    view.evaluateJavascript(PageTweaks.JS, null)
                    // Older WebViews: later than the page's first scripts, so only the skipping works.
                    if (YouTubeAds.appliesTo(Uri.parse(url).host) && youTubeAdsBlocked()) {
                        view.evaluateJavascript(YouTubeAds.JS, null)
                    }
                }
            }

            // As soon as the page shows, and again once it's whole: the translator runs only
            // once, and a page too empty to judge at first gets its offer the second time.
            override fun onPageCommitVisible(view: WebView, url: String?) {
                covered = false
                if (translates(url)) translate(view) else offerTranslation(view, url)
            }

            override fun onPageFinished(view: WebView, url: String?) {
                covered = false
                if (translates(url)) translate(view) else offerTranslation(view, url)
                isLoading = false
                adPassOnce = false
                if (url == "about:blank" && clearHistoryOnBlank) {
                    clearHistoryOnBlank = false
                    view.clearHistory()
                }
                updateNav(view)
                rescan()
            }

            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                if (url != null && url != "about:blank" && currentUrl != null) currentUrl = url
                updateNav(view)
            }
        }
        wv.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progress = newProgress
            }

            override fun onReceivedTitle(view: WebView, title: String?) {
                pageTitle = title.orEmpty()
            }

            override fun onReceivedIcon(view: WebView, picture: Bitmap?) {
                icon = picture
            }

            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                exitFullScreen()
                // The ad rules go by the touches, and in full screen those reach neither the
                // page's listener nor one set on WebView's view: they are noted on their way in.
                val screen = object : FrameLayout(view.context) {
                    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                        touchNotes?.onTouch(this, event)
                        return super.dispatchTouchEvent(event)
                    }
                }
                screen.setBackgroundColor(android.graphics.Color.BLACK)
                screen.addView(view)
                fullScreenCallback = callback
                fullScreenView = screen
                measureFullScreen(screen)
                pageInFullScreen = currentUrl
                scrollBeforeFullScreen = wv.scrollY
            }

            override fun onHideCustomView() {
                exitFullScreen()
                scrollBackTo(wv, pageInFullScreen, scrollBeforeFullScreen)
            }

            override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
                // The link under the finger, if any: a "new tab" link is followed, while a
                // window the page opens by itself on that tap is a pop-up.
                val hit = view.hitTestResult
                val tappedLink = hit.extra.takeIf { hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE }
                // The window's address only shows up once it starts loading: catch it in a
                // throwaway view, which also lets the page believe its window opened.
                val probe = WebView(view.context)
                var done = false
                val finish = {
                    if (!done) {
                        done = true
                        probe.destroy()
                    }
                }
                probe.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(popup: WebView, request: WebResourceRequest): Boolean {
                        openedWindow(view, request.url, tappedLink)
                        popup.post(finish)
                        return true
                    }
                }
                (resultMsg.obj as WebView.WebViewTransport).webView = probe
                resultMsg.sendToTarget()
                view.postDelayed(finish, 10_000)
                return true
            }
        }
        val taps = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapUp(e: MotionEvent): Boolean {
                tapped = true
                return false
            }
        }).apply { setOnDoubleTapListener(null) } // each tap of a double tap is a tap too
        touchNotes = View.OnTouchListener { _, event ->
            // From the moment the finger lands: some ad scripts redirect then, not when it lifts.
            lastTouchAt = SystemClock.uptimeMillis()
            if (event.actionMasked == MotionEvent.ACTION_DOWN) tapped = false
            taps.onTouchEvent(event)
            false
        }
        @Suppress("ClickableViewAccessibility") // only takes notes; the touch goes on to the page
        wv.setOnTouchListener(touchNotes)
        // A finger held on a link offers it for a new tab; anywhere else WebView does as usual (selects text).
        wv.setOnLongClickListener {
            val hit = wv.hitTestResult
            when (hit.type) {
                WebView.HitTestResult.SRC_ANCHOR_TYPE -> hit.extra?.let(::holdLink) == true
                // A picture link reports its picture; the link's own address comes separately.
                WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                    wv.requestFocusNodeHref(
                        Handler(Looper.getMainLooper()) { msg ->
                            msg.data.getString("url")?.let(::holdLink)
                            true
                        }.obtainMessage()
                    )
                    true
                }
                else -> false
            }
        }
        wv.setDownloadListener { url, _, contentDisposition, mimeType, _ ->
            windowJump = null // it became a file: no page will follow
            onPageDownload?.invoke(url, mimeType, contentDisposition)
        }
        webView = wv
        syncYouTubeScript()
        restoreFrom?.let { saved ->
            restoreFrom = null
            val url = saved.getString(KEY_URL)
            applyUserAgent(wv, url)
            // Its history too, so Back still walks the pages; just the page when that wasn't kept.
            if (wv.restoreState(saved) == null) url?.let(wv::loadUrl)
        }
        pendingUrl?.let {
            pendingUrl = null
            wv.loadUrl(it)
        }
        return wv
    }

    // The page to bring back once the new screen's WebView exists (see [restore]).
    private var restoreFrom: Bundle? = null

    /**
     * The page on screen and its history, for when Android rebuilds the screen (a dark-mode
     * switch, the app reclaimed in the background). Null on the start page: nothing to bring back.
     */
    fun saveState(withHistory: Boolean = true): Bundle? {
        val url = currentUrl ?: return null
        val state = Bundle()
        if (withHistory) {
            // A tab whose WebView was let go still holds what it kept then.
            val wv = webView
            if (wv != null) wv.saveState(state) else restoreFrom?.let(state::putAll)
        }
        // shortcut: a history too big for Android's saved state brings back only the page; fine
        // unless hundreds of pages were open, upgrade to a file if that ever matters.
        if (sizeOf(state) > MAX_SAVED_STATE) state.clear()
        return state.apply {
            putString(KEY_URL, url)
            putString(KEY_TITLE, pageTitle)
        }
    }

    /** A rebuilt screen starts on the page [saveState] kept instead of the start page. */
    fun restore(state: Bundle) {
        currentUrl = state.getString(KEY_URL) ?: return
        pageTitle = state.getString(KEY_TITLE).orEmpty()
        restoreFrom = state
        // Set here, not as the WebView is made: by then the tab's first frame had shown it bare (a black flash).
        covered = true
    }

    /**
     * Lets the WebView go to free memory, keeping the page and its history: the tab loads
     * them again when it is shown.
     */
    fun release() {
        if (webView == null) return
        val kept = saveState()
        destroy()
        kept?.let(::restore)
    }

    /** The tab is closed: its WebView goes for good. */
    fun destroy() {
        exitFullScreen()
        val wv = webView ?: return
        webView = null
        youTubeScript = null
        isLoading = false
        covered = false
        (wv.parent as? ViewGroup)?.removeView(wv)
        wv.stopLoading()
        wv.destroy()
    }

    /** Another tab comes on screen: this one's videos and sounds stop. */
    fun pauseMedia() = webView?.evaluateJavascript(PAUSE_MEDIA_JS, null)

    private fun resetFindings() {
        network.clear()
        scan = null
    }

    private fun blocksAds(url: String?): Boolean =
        adBlockAvailable && siteKey(url)?.let { !adsAllowedPrefs.getBoolean(it, false) } != false

    /** A new page is loading in the main frame: decide once whether its ads are blocked. */
    private fun trackPage(url: String) {
        pageHost = runCatching { Uri.parse(url).host }.getOrNull()?.lowercase()
        blockingAds = blocksAds(url)
        adsBlocked.set(0)
    }

    /** Turns the ad blocker off (or back on) for the site on screen, and remembers it. */
    fun toggleAdBlock() {
        val url = currentUrl ?: return
        val key = siteKey(url) ?: return
        adsAllowedPrefs.edit().putBoolean(key, blocksAds(url)).apply()
        adPrefsVersion++
        syncYouTubeScript()
        webView?.reload()
    }

    /** Opens the page the ad blocker just refused. */
    fun openBlockedPage() {
        val url = blockedPage ?: return
        blockedPage = null
        adPassOnce = true
        windowJump = null
        webView?.let {
            applyUserAgent(it, url)
            it.loadUrl(url)
        }
    }

    // Notes every touch for the rules below: on the page, and on its video in full screen.
    private var touchNotes: View.OnTouchListener? = null

    // When the page on screen was last touched (0 = not since it loaded).
    @Volatile private var lastTouchAt = 0L

    // The last touch was a tap that hasn't been answered yet: the finger lifted where it
    // landed. False while a finger is down, and after a scroll or a long press.
    private var tapped = false

    // The address of a window the page opened, or of a picture link followed for the page,
    // while it loads here; where it forwards to is judged against it (see
    // AdBlocker.hiddenForward). Null for everything else: links followed in place (downloads
    // forward to file servers that way), addresses typed, Back.
    private var windowJump: String? = null

    /**
     * The page was touched in the last few seconds. Pop-unders redirect a moment after the
     * touch, which WebView no longer counts as the touch's doing (hasGesture is false then).
     */
    private fun touchedRecently(): Boolean =
        lastTouchAt > 0 && SystemClock.uptimeMillis() - lastTouchAt < TAP_WINDOW_MS

    /**
     * A pop-under's redirect was refused: if a tap was on a link, go there, once. The redirect
     * replaced that link's page while it was still loading, so it would otherwise be lost.
     * A scroll that began on a link was going nowhere, and a finger still down hasn't tapped yet.
     */
    private fun followTappedLink(view: WebView) {
        if (!tapped) return
        tapped = false
        val hit = view.hitTestResult
        when (hit.type) {
            WebView.HitTestResult.SRC_ANCHOR_TYPE -> hit.extra?.let { openTapped(view, it) }
            // A picture link reports its picture; the link's own address comes separately.
            WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> view.requestFocusNodeHref(
                Handler(Looper.getMainLooper()) { msg ->
                    msg.data.getString("url")?.let { openTapped(view, it, picture = true) }
                    true
                }.obtainMessage()
            )
        }
    }

    private fun openTapped(view: WebView, url: String, picture: Boolean = false) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return
        // "#" links and the like: there's nowhere to go.
        if (url.substringBefore('#') == currentUrl?.substringBefore('#')) return
        applyUserAgent(view, url)
        // A picture is how sites dress their own ad links, so where this one forwards to is
        // judged, as if the page had opened it in a window.
        windowJump = url.takeIf { picture }
        view.loadUrl(url)
    }

    /** The host of the text link the last tap was on (null: it wasn't on one). */
    private fun tappedLinkHost(view: WebView): String? {
        val hit = view.hitTestResult
        // A picture link only gives its picture's address, which can't vouch for where it leads.
        if (hit.type != WebView.HitTestResult.SRC_ANCHOR_TYPE) return null
        return hit.extra?.let { runCatching { Uri.parse(it).host }.getOrNull() }
    }

    /** The page opened a window to [uri]: it either loads in this tab or is refused. */
    private fun openedWindow(view: WebView, uri: Uri, tappedLink: String?) {
        val url = uri.toString()
        if (uri.scheme != "http" && uri.scheme != "https") return
        // The page opening itself again: the "new tab" half of a pop-under. Loading it here
        // would only cut off where the tap was going.
        if (blockingAds && url.substringBefore('#') == currentUrl?.substringBefore('#')) {
            adsBlocked.incrementAndGet()
            return
        }
        val host = uri.host?.lowercase().orEmpty()
        val page = pageHost
        val wanted = !blockingAds ||
            (!AdBlocker.isAd(host, page) &&
                (tappedLink == url || (page != null && AdBlocker.siteOf(host) == AdBlocker.siteOf(page))))
        if (wanted) {
            applyUserAgent(view, url)
            windowJump = url
            view.loadUrl(url)
        } else {
            adsBlocked.incrementAndGet()
            blockedPage = url
        }
    }

    private fun holdLink(url: String): Boolean {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return false
        heldLink = url
        return true
    }

    private fun updateNav(view: WebView) {
        canGoBack = view.canGoBack() && currentUrl != null
        canGoForward = view.canGoForward()
    }

    fun load(input: String) {
        if (Magnet.isMagnet(input.trim())) {
            onTorrentLink?.invoke(input.trim())
            return
        }
        val url = toUrl(input)
        resetFindings()
        pageTitle = ""
        icon = null
        currentUrl = url
        windowJump = null
        val wv = webView
        if (wv == null) {
            pendingUrl = url
        } else {
            applyUserAgent(wv, url)
            wv.loadUrl(url)
        }
    }

    fun goBack() = webView?.also { windowJump = null }?.goBack()
    fun goForward() = webView?.also { windowJump = null }?.goForward()
    fun reload() = webView?.also { windowJump = null }?.reload()
    fun stop() = webView?.also { windowJump = null }?.stopLoading()

    fun goHome() {
        currentUrl = null
        pageTitle = ""
        icon = null
        preview = null
        resetFindings()
        isLoading = false
        clearHistoryOnBlank = true
        webView?.let {
            it.stopLoading()
            it.loadUrl("about:blank")
        }
        canGoBack = false
        canGoForward = false
    }

    /** Switches the current site between its desktop and mobile versions, and remembers it. */
    fun toggleDesktop() {
        val url = currentUrl ?: return
        val key = siteKey(url) ?: return
        desktopPrefs.edit().putBoolean(key, !wantsDesktop(url)).apply()
        desktopPrefsVersion++
        webView?.let {
            applyUserAgent(it, url)
            it.reload()
        }
    }

    private fun wantsDesktop(url: String?): Boolean {
        val host = siteKey(url) ?: return false
        // The user's choice for this site (or a parent domain) wins over the defaults.
        var domain = host
        while (true) {
            if (desktopPrefs.contains(domain)) return desktopPrefs.getBoolean(domain, false)
            val dot = domain.indexOf('.')
            if (dot < 0 || domain.indexOf('.', dot + 1) < 0) break
            domain = domain.substring(dot + 1)
        }
        return DESKTOP_BY_DEFAULT.any { host == it || host.endsWith(".$it") }
    }

    /** Sets the browser identity [url] should get; true when it changed. */
    private fun applyUserAgent(view: WebView, url: String?): Boolean {
        val want = if (wantsDesktop(url)) MediaSniffer.desktopUserAgent(appContext) else MediaSniffer.mobileUserAgent(appContext)
        if (view.settings.userAgentString == want) return false
        view.settings.userAgentString = want
        return true
    }

    fun pause() = webView?.onPause()
    fun resume() {
        webView?.onResume()
        syncYouTubeScript()
    }

    /** Reads the page for media. Cheap enough to run every couple of seconds. */
    fun rescan() {
        val wv = webView ?: return
        val pageUrl = currentUrl ?: return
        wv.evaluateJavascript(MediaSniffer.COLLECT_JS) { raw ->
            if (currentUrl == null) return@evaluateJavascript
            val snapshot = synchronized(network) { network.toList() }
            scan = MediaSniffer.parse(raw, snapshot, pageUrl, userAgent)
        }
    }

    companion object {
        /**
         * Sites opened as their desktop version until the user says otherwise. TikTok's
         * mobile site stops loading videos for visitors without the app and sends swipes
         * to the Play Store; its desktop site scrolls freely.
         */
        private val DESKTOP_BY_DEFAULT = setOf("tiktok.com")

        /** How long after a touch a jump to another site is taken as the touch's (like a browser's user activation). */
        private const val TAP_WINDOW_MS = 5_000L

        // Whether the video in full screen is wider than tall: true when it can't be measured,
        // null while the page doesn't know yet that it is in full screen.
        private const val WIDE_VIDEO_JS =
            "(()=>{const e=document.fullscreenElement;if(!e)return null;" +
                "const v=e.matches('video')?e:e.querySelector('video');" +
                "return !v||!v.videoWidth||v.videoWidth>=v.videoHeight})()"

        // Beside the sites in the translate settings; the space keeps it from being one.
        private const val KEY_TRANSLATE_TARGET = "target language"

        private const val KEY_URL = "anydrop.browser.url"
        private const val KEY_TITLE = "anydrop.browser.title"
        // Well under Android's limit for everything an app saves when it goes to the background.
        private const val MAX_SAVED_STATE = 200_000

        // Pixels across a tab's picture in the grid (two cards side by side).
        private const val PREVIEW_WIDTH = 360

        private const val PAUSE_MEDIA_JS = "document.querySelectorAll('video,audio').forEach(m=>m.pause())"

        /** What [restore] needs to show [url] when the tab is shown, without its history. */
        fun pageOnly(url: String, title: String): Bundle = Bundle().apply {
            putString(KEY_URL, url)
            putString(KEY_TITLE, title)
        }

        fun sizeOf(bundle: Bundle): Int {
            val parcel = Parcel.obtain()
            return try {
                parcel.writeBundle(bundle)
                parcel.dataSize()
            } finally {
                parcel.recycle()
            }
        }

        private fun siteKey(url: String?): String? =
            url?.let { runCatching { Uri.parse(it).host }.getOrNull() }
                ?.lowercase()?.removePrefix("www.")?.removePrefix("m.")?.takeIf { it.isNotEmpty() }

        fun toUrl(input: String): String {
            val t = input.trim()
            Regex("""https?://\S+""").find(t)?.value?.let { return it }
            if (!t.contains(' ') && Regex("""^(localhost|127\.0\.0\.1)(:\d+)?(/.*)?$""").matches(t)) return "http://$t"
            if (!t.contains(' ') && Regex("""^[\w-]+(\.[\w-]+)+(:\d+)?(/.*)?$""").matches(t)) return "https://$t"
            return "https://www.google.com/search?q=" + URLEncoder.encode(t, "UTF-8")
        }
    }
}

@HiltViewModel
class BrowserViewModel @Inject constructor(
    private val downloadQueue: DownloadQueue,
    private val libraryRepository: LibraryRepository,
    private val sitesRepository: BrowserSitesRepository,
    private val historyRepository: BrowserHistoryRepository,
    private val downloadRepository: DownloadRepository
) : ViewModel() {

    val sites: StateFlow<List<BrowserSite>> = sitesRepository.sites

    /** Pages visited, newest first. */
    val history: StateFlow<List<HistoryEntry>> = historyRepository.entries

    fun recordVisit(url: String, title: String) = historyRepository.record(url, title)
    fun removeHistory(entry: HistoryEntry) = historyRepository.remove(entry)
    fun clearHistory() = historyRepository.clear()

    /** Length, real resolution and a cover for the video files found on the page. */
    suspend fun probe(formats: List<FormatInfo>, pageUrl: String): List<FormatInfo> =
        runCatching { downloadRepository.probePageMedia(formats, pageUrl) }.getOrDefault(formats)

    fun addSite(name: String, url: String) = sitesRepository.add(name, url)
    fun updateSite(old: BrowserSite, name: String, url: String) = sitesRepository.update(old, name, url)
    fun removeSite(site: BrowserSite) = sitesRepository.remove(site)
    fun moveSiteToTop(site: BrowserSite) = sitesRepository.moveToTop(site)
    fun restoreDefaultSites() = sitesRepository.restoreDefaults()

    /** Queues media found on the page. The browser's session cookies go along with it. */
    fun download(pageUrl: String, title: String, format: FormatInfo) {
        val request = DownloadRequest(
            url = pageUrl,
            format = format,
            title = title,
            webpageUrl = pageUrl,
            cookieHeader = format.directUrl.takeIf { it.isNotBlank() }?.let(MediaSniffer::cookieHeaderFor)
        )
        val path = when {
            format.isImage -> libraryRepository.getImageOutputPath(pageUrl, title, "image")
            format.isAudioOnly -> libraryRepository.getAudioOutputPath(pageUrl, title, "audio")
            else -> {
                val quality = format.resolution.ifBlank { "video" }
                val copies = libraryRepository.findVideoCopies(pageUrl, title, quality)
                if (copies.isEmpty()) libraryRepository.getOutputPath(pageUrl, title, quality)
                else libraryRepository.getSuffixedVideoOutputPath(pageUrl, title, quality, copies)
            }
        }
        downloadQueue.launch(request, path)
    }
}

/** The browser: the tab on screen, and over it the list of every tab when asked for. */
@Composable
fun BrowserScreen(
    tabs: BrowserTabs,
    onAnalyze: (String) -> Unit,
    viewModel: BrowserViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    var tabsOpen by rememberSaveable { mutableStateOf(false) }
    val slideScope = rememberCoroutineScope()
    val slide = remember { TabSlide(slideScope) }

    // Pages that hand over a file directly (a "Download" link to an .mp4, say).
    fun pageDownload(state: BrowserState, url: String, mime: String?, disposition: String?) {
        val torrent = mime.equals("application/x-bittorrent", ignoreCase = true) || Magnet.isTorrentFileUrl(url) ||
            URLUtil.guessFileName(url, disposition, mime).endsWith(".torrent", ignoreCase = true)
        if (torrent) {
            onAnalyze(url)
            return
        }
        val isMedia = mime?.startsWith("video/") == true || mime?.startsWith("audio/") == true ||
            MediaSniffer.classifyNetworkUrl(url) != null
        if (isMedia) {
            val name = URLUtil.guessFileName(url, disposition, mime).substringBeforeLast('.')
            val audio = mime?.startsWith("audio/") == true
            val format = FormatInfo(
                id = "web:file",
                extension = if (audio) "m4a" else "mp4",
                resolution = "Original",
                filesize = 0L,
                vcodec = if (audio) "none" else "page",
                acodec = "page",
                isAudioOnly = audio,
                directUrl = url,
                userAgent = state.userAgent
            )
            viewModel.download(state.currentUrl ?: url, name, format)
            Toast.makeText(context, R.string.browser_added, Toast.LENGTH_SHORT).show()
        }
    }

    // Every tab, not only the one on screen: a link opened behind may lead to a file.
    tabs.tabs.forEach { tab ->
        val state = tab.page
        // Torrents open on the deck, where their files can be picked.
        state.onTorrentLink = onAnalyze
        state.onPageDownload = { url, mime, disposition -> pageDownload(state, url, mime, disposition) }
    }

    // The group bar, kept across the group's tabs: the group whose bar went up behind the
    // address bar (the page was used; null: shown), and how far its tabs are scrolled.
    val groupId = tabs.current.groupId
    var barHiddenFor by rememberSaveable { mutableStateOf<Long?>(null) }
    val barScroll = rememberSaveable(groupId, saver = ScrollState.Saver) { ScrollState(0) }
    // Another group on screen (or none): its bar shows again.
    LaunchedEffect(groupId) { if (barHiddenFor != groupId) barHiddenFor = null }

    Box(Modifier.fillMaxSize()) {
        val tab = tabs.current
        // A fresh page for each tab: its WebView, effects and messages are that tab's.
        key(tab.id) {
            // Under the list of tabs, the page is out of reach for screen readers too.
            Box(if (tabsOpen) Modifier.clearAndSetSemantics {} else Modifier) {
                BrowserPage(
                tab,
                tabs,
                slide,
                barHidden = groupId != null && barHiddenFor == groupId,
                onBarHidden = { hide -> barHiddenFor = if (hide) tabs.current.groupId else null },
                barScroll = barScroll,
                onShowTabs = {
                    tabs.capture(tab)
                    tabsOpen = true
                },
                onAnalyze = onAnalyze,
                viewModel = viewModel
            )
            }
        }
        if (tabsOpen) {
            TabsOverview(
                tabs = tabs,
                onPick = { picked ->
                    tabs.select(picked)
                    tabsOpen = false
                },
                onNewTab = { groupId ->
                    tabs.open(groupId = groupId)
                    tabsOpen = false
                },
                onDismiss = { tabsOpen = false }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserPage(
    tab: BrowserTab,
    tabs: BrowserTabs,
    slide: TabSlide,
    barHidden: Boolean,
    onBarHidden: (Boolean) -> Unit,
    barScroll: ScrollState,
    onShowTabs: () -> Unit,
    onAnalyze: (String) -> Unit,
    viewModel: BrowserViewModel
) {
    val state = tab.page
    val context = LocalContext.current
    var sheetOpen by remember { mutableStateOf(false) }
    val group = tabs.group(tab.groupId)
    var closingGroup by remember { mutableStateOf<TabGroup?>(null) }
    // Using the page sends the group bar up behind the address bar.
    val setBarHidden by rememberUpdatedState(onBarHidden)
    val onPageUse = { setBarHidden(true) }
    val sites by viewModel.sites.collectAsState()
    // Start page editing: the site being added/edited (null = closed) and the one to remove.
    var siteEditor by remember { mutableStateOf<SiteEditor?>(null) }
    var siteToRemove by remember { mutableStateOf<BrowserSite?>(null) }
    val history by viewModel.history.collectAsState()
    var historyOpen by remember { mutableStateOf(false) }
    val address = remember { AddressBarState() }
    val focusManager = LocalFocusManager.current
    val clipboard = LocalClipboardManager.current
    val openAddress: (String) -> Unit = { target ->
        focusManager.clearFocus()
        state.load(target)
    }
    val tabBeside: (Int) -> BrowserTab? = { step ->
        TabList.neighbour(tabs.tabs.map { it.id to it.groupId }, tabs.groups, tab.id, step)
            ?.let { id -> tabs.tabs.firstOrNull { it.id == id } }
    }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // While the page slides: the side it moves to (-1 left, 1 right) and the tab coming in from the other side.
    val sliding by remember { derivedStateOf { sign(slide.offset.value) } }
    val incoming = if (sliding == 0f) null else tabBeside(tabStep(sliding, rtl))
    // A tab just opened behind this one from a held link; the message offers to switch to it.
    var openedBehind by remember { mutableStateOf<BrowserTab?>(null) }

    DisposableEffect(state) {
        state.resume()
        onDispose { state.pause() }
    }

    // System back walks the page history before leaving the tab.
    BackHandler(enabled = state.canGoBack && !state.showingStart) { state.goBack() }
    // ...but first closes the address bar's suggestions.
    BackHandler(enabled = address.editing) { focusManager.clearFocus() }

    // A video the page put in full screen covers the whole window, the tabs and the phone's
    // bars included; Back returns to the page.
    val activity = context as? Activity
    val video = state.fullScreenView
    if (video != null && activity != null) {
        FullScreen(activity)
        DisposableEffect(video) {
            val window = activity.window.decorView as ViewGroup
            window.addView(video, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            onDispose {
                window.removeView(video)
                state.exitFullScreen()
            }
        }
        DisposableEffect(state.fullScreenWide) {
            if (state.fullScreenWide) activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            onDispose { activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
        }
        BackHandler { state.exitFullScreen() }
    }

    // Every page that stays open a moment goes into the history (redirect hops don't), and
    // gets its title once the page names itself. Showing a tab again isn't a visit.
    LaunchedEffect(state.currentUrl, state.pageTitle) {
        val visited = state.currentUrl ?: return@LaunchedEffect
        val visit = visited + "\n" + state.pageTitle
        if (state.recordedVisit == visit) return@LaunchedEffect
        delay(800)
        viewModel.recordVisit(visited, state.pageTitle)
        state.recordedVisit = visit
    }

    // Keep looking while the page plays: many sites only fetch the video when it starts.
    LaunchedEffect(state.currentUrl) {
        while (state.currentUrl != null) {
            delay(1500)
            state.rescan()
        }
    }

    Column(Modifier.fillMaxSize().background(DarkGray)) {
        BrowserBar(
            state = state,
            address = address,
            tabCount = tabs.tabs.size,
            onShowTabs = onShowTabs,
            slide = slide,
            tabBeside = tabBeside,
            onPickTab = tabs::select,
            onNewTab = { tabs.open() },
            onHistory = { historyOpen = true },
            onAddToStart = {
                val url = state.currentUrl ?: return@BrowserBar
                siteEditor = SiteEditor(
                    original = null,
                    name = BrowserSitesRepository.suggestName(state.pageTitle, url),
                    url = url
                )
            }
        )
        // Under the address bar: the page, and over its top edge the group bar or, gone up behind
        // the address bar, its thin edge. The page is resized once per change and moved meanwhile:
        // a page lays itself out again on every resize, which every frame of the move would cost.
        val barTop = when {
            group == null -> 0.dp
            barHidden -> GROUP_HANDLE_HEIGHT
            else -> GROUP_STRIP_HEIGHT
        }
        var pageTop by remember { mutableStateOf(barTop) }
        val pageShift = remember { Animatable(0f) }
        val density = LocalDensity.current
        LaunchedEffect(barTop) {
            // More room: the page takes it at once and slides up into it. Less: it slides down first.
            val more = with(density) { (pageTop - barTop).toPx() }
            if (more > 0f) {
                pageTop = barTop
                pageShift.snapTo(pageShift.value + more)
            }
            if (more >= 0f) {
                pageShift.animateTo(0f, tween(BAR_MS))
            } else {
                pageShift.animateTo(-more, tween(BAR_MS))
                pageTop = barTop
                pageShift.snapTo(0f)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().background(Black)) {
            Column(Modifier.fillMaxSize().padding(top = pageTop).graphicsLayer { translationY = pageShift.value }) {
                Box(Modifier.fillMaxWidth().height(2.dp)) {
                    if (state.isLoading) {
                        LinearProgressIndicator(
                            progress = { state.progress / 100f },
                            modifier = Modifier.fillMaxSize(),
                            color = AccentText,
                            trackColor = Color.Transparent
                        )
                    }
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onSizeChanged { slide.width = it.width.toFloat() }
                        .graphicsLayer { translationX = slide.offset.value }
                ) {
                    incoming?.let {
                        val beside = Modifier.fillMaxSize().graphicsLayer { translationX = -sliding * size.width }
                        if (it.page.showingStart) {
                            // As it will look once shown (only a picture of it here: nothing in it answers).
                            Box(beside) {
                                StartPage(
                                    sites = sites,
                                    recent = history.take(5),
                                    onOpenHistory = {},
                                    showRestore = sites != BrowserSitesRepository.DEFAULT_SITES,
                                    onOpen = {},
                                    onAdd = {},
                                    onEdit = {},
                                    onMoveToTop = {},
                                    onRemove = {},
                                    onRestore = {}
                                )
                            }
                        } else {
                            TabPreview(it.page, beside)
                        }
                    }
                    AndroidView(
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                addView(
                                    state.obtainWebView(ctx),
                                    FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize().onPageUse(onPageUse)
                    )
                    // Until the page shows, its picture rather than a blank page (3 s at most).
                    if (state.covered) {
                        LaunchedEffect(Unit) {
                            delay(3000)
                            state.covered = false
                        }
                        if (state.preview != null) TabPreview(state, Modifier.fillMaxSize())
                    }
                    if (state.showingStart) {
                        Box(Modifier.fillMaxSize().onPageUse(onPageUse)) {
                            StartPage(
                                sites = sites,
                                recent = history.take(5),
                                onOpenHistory = { historyOpen = true },
                                showRestore = sites != BrowserSitesRepository.DEFAULT_SITES,
                                onOpen = state::load,
                                onAdd = { siteEditor = SiteEditor(original = null, name = "", url = "") },
                                onEdit = { site -> siteEditor = SiteEditor(original = site, name = site.name, url = site.url) },
                                onMoveToTop = viewModel::moveSiteToTop,
                                onRemove = { site -> siteToRemove = site },
                                onRestore = viewModel::restoreDefaultSites
                            )
                        }
                    } else {
                        DownloadFab(
                            count = state.foundCount,
                            onClick = {
                                state.rescan()
                                sheetOpen = true
                            },
                            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
                        )
                    }
                    Column(
                        Modifier.align(Alignment.TopCenter).padding(top = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Closed from the group bar a moment ago (the start page shows it too).
                        tabs.closed.firstOrNull()?.let { first ->
                            PageMessage(key = first, onGone = tabs::forgetClosed) {
                                Icon(Icons.Filled.Tab, null, tint = AccentText, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (tabs.closed.size > 1) stringResource(R.string.browser_tabs_closed, tabs.closed.size)
                                    else stringResource(R.string.browser_tab_closed),
                                    color = White,
                                    fontSize = 14.sp
                                )
                                Spacer(Modifier.width(10.dp))
                                PillButton(text = stringResource(R.string.undo), onClick = tabs::undoClose, style = PillStyle.Ghost, small = true)
                            }
                        }
                        if (!state.showingStart) {
                            // First, so a pop-up refused meanwhile doesn't push it from under the finger.
                            state.translatePrompt?.let { prompt ->
                                TranslateMessage(
                                    prompt = prompt,
                                    language = state.translateTarget,
                                    onAct = state::toggleTranslate,
                                    onPick = state::translateTo,
                                    onHide = state::dismissTranslatePrompt
                                )
                            }
                            state.blockedPage?.let { blocked ->
                                val gone = { if (state.blockedPage == blocked) state.blockedPage = null }
                                // Gone by itself after a few seconds; "Open" is for the rare wanted one.
                                LaunchedEffect(blocked) {
                                    delay(6000)
                                    gone()
                                }
                                PageMessage(key = blocked, onGone = gone) {
                                    Icon(Icons.Filled.Shield, null, tint = AccentText, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.browser_popup_blocked), color = White, fontSize = 14.sp)
                                    Spacer(Modifier.width(10.dp))
                                    PillButton(
                                        text = stringResource(R.string.browser_popup_open),
                                        onClick = { state.openBlockedPage() },
                                        style = PillStyle.Ghost,
                                        small = true
                                    )
                                }
                            }
                            openedBehind?.let { opened ->
                                val gone = { if (openedBehind === opened) openedBehind = null }
                                LaunchedEffect(opened) {
                                    delay(6000)
                                    gone()
                                }
                                PageMessage(key = opened, onGone = gone) {
                                    Icon(Icons.Filled.Tab, null, tint = AccentText, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.browser_tab_opened), color = White, fontSize = 14.sp)
                                    Spacer(Modifier.width(10.dp))
                                    PillButton(
                                        text = stringResource(R.string.browser_tab_switch),
                                        onClick = {
                                            openedBehind = null
                                            if (opened in tabs.tabs) tabs.select(opened)
                                        },
                                        style = PillStyle.Ghost,
                                        small = true
                                    )
                                }
                            }
                        }
                    }
                    if (address.editing) {
                        AddressSuggestions(
                            query = if (address.typed) address.field.text else "",
                            clip = address.clip,
                            history = history,
                            onOpen = openAddress,
                            onSeeAll = {
                                focusManager.clearFocus()
                                historyOpen = true
                            }
                        )
                    }
                }
            }
            group?.let { g ->
                // Named in full: the plain ones, not those for the Column around this box.
                // Gone up behind the address bar: a thin edge with an arrow brings it back.
                androidx.compose.animation.AnimatedVisibility(
                    visible = barHidden,
                    enter = slideInVertically(tween(BAR_MS)) { -it },
                    exit = slideOutVertically(tween(BAR_MS)) { -it }
                ) {
                    GroupBarHandle(g, onShow = { setBarHidden(false) })
                }
                // Over that edge, so coming down it covers it and going up it uncovers it.
                androidx.compose.animation.AnimatedVisibility(
                    visible = !barHidden,
                    enter = slideInVertically(tween(BAR_MS)) { -it },
                    exit = slideOutVertically(tween(BAR_MS)) { -it }
                ) {
                    GroupStrip(
                        group = g,
                        members = tabs.tabsIn(g.id),
                        currentId = tab.id,
                        scroll = barScroll,
                        onPick = tabs::select,
                        onClose = tabs::closeForUndo,
                        onAdd = { tabs.open(from = tabs.tabsIn(g.id).last(), groupId = g.id) },
                        onCloseGroup = { closingGroup = g }
                    )
                }
            }
        }
    }

    state.heldLink?.let { link ->
        LinkSheet(
            link = link,
            inGroup = tab.groupId != null,
            // Behind this one, as other browsers do; the message offers to switch.
            onOpenInNewTab = {
                state.heldLink = null
                openedBehind = tabs.open(link, from = tab, groupId = null, show = false)
            },
            onOpenInGroup = {
                state.heldLink = null
                openedBehind = tabs.openInGroup(link, tab)
            },
            onCopy = {
                state.heldLink = null
                clipboard.setText(AnnotatedString(link))
            },
            onDismiss = { state.heldLink = null }
        )
    }

    if (historyOpen) {
        HistorySheet(
            entries = history,
            onOpen = { target ->
                historyOpen = false
                openAddress(target)
            },
            onRemove = viewModel::removeHistory,
            onClear = viewModel::clearHistory,
            onDismiss = { historyOpen = false }
        )
    }

    siteEditor?.let { editor ->
        SiteDialog(
            editor = editor,
            onDismiss = { siteEditor = null },
            onSave = { name, url ->
                val original = editor.original
                if (original == null) {
                    viewModel.addSite(name, url)
                    if (!state.showingStart) Toast.makeText(context, R.string.browser_site_added, Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.updateSite(original, name, url)
                }
                siteEditor = null
            }
        )
    }

    siteToRemove?.let { site ->
        AlertDialog(
            onDismissRequest = { siteToRemove = null },
            containerColor = MediumGray,
            title = { Text(stringResource(R.string.browser_remove_site_title), color = LedRed, fontFamily = AppFont) },
            text = { Text(stringResource(R.string.browser_remove_site_message, site.name), color = White, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = { viewModel.removeSite(site); siteToRemove = null }) {
                    Text(stringResource(R.string.browser_remove), color = LedRed, fontFamily = AppFont)
                }
            },
            dismissButton = {
                TextButton(onClick = { siteToRemove = null }) {
                    Text(stringResource(R.string.btn_cancel), color = White.copy(alpha = 0.6f), fontFamily = AppFont)
                }
            }
        )
    }

    closingGroup?.let { g ->
        CloseGroupDialog(
            group = g,
            count = tabs.tabsIn(g.id).size,
            onClose = {
                closingGroup = null
                tabs.closeGroup(g)
            },
            onDismiss = { closingGroup = null }
        )
    }

    if (sheetOpen) {
        val scan = state.scan
        val found = remember(scan) { scan?.toFormatInfos().orEmpty() }
        // The page is re-read while it plays; only look inside the files again when they change.
        val files = found.map { it.id + it.directUrl + it.imageUrl }
        var formats by remember(files) { mutableStateOf(found) }
        LaunchedEffect(files) {
            if (found.any(MediaProbe::needsProbe)) {
                formats = viewModel.probe(found, scan?.pageUrl ?: state.currentUrl.orEmpty())
            }
        }
        ModalBottomSheet(
            onDismissRequest = { sheetOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = DarkGray
        ) {
            MediaSheet(
                title = scan?.title?.takeIf { it.isNotBlank() } ?: state.pageTitle,
                formats = formats,
                onSave = { format ->
                    val pageUrl = scan?.pageUrl ?: state.currentUrl.orEmpty()
                    viewModel.download(pageUrl, scan?.title?.ifBlank { null } ?: state.pageTitle, format)
                    Toast.makeText(context, R.string.browser_added, Toast.LENGTH_SHORT).show()
                    sheetOpen = false
                },
                onAnalyze = {
                    sheetOpen = false
                    state.currentUrl?.let(onAnalyze)
                }
            )
        }
    }
}

// How long the group bar takes to go up behind the address bar or come back.
private const val BAR_MS = 220

/**
 * Calls [onUse] once a finger on the page lifts or starts to scroll: the page is being used.
 * Seen before the page sees it, but never as the finger lands, so a change of layout it causes
 * can't move the page under a tap.
 */
private fun Modifier.onPageUse(onUse: () -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                onUse()
                break
            }
        }
    }
}

/**
 * A message floating over the page. Dragged far enough, any way, it flies off the screen; let
 * go sooner and it comes back.
 */
@Composable
private fun PageMessage(
    key: Any,
    onGone: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    content: @Composable RowScope.() -> Unit
) {
    val drag = remember(key) { Animatable(Offset.Zero, Offset.VectorConverter) }
    val scope = rememberCoroutineScope()
    val gone by rememberUpdatedState(onGone)
    // While it's in the hand it passes over its neighbour, not under.
    val lifted by remember(key) { derivedStateOf { drag.value != Offset.Zero } }
    Row(
        modifier
            .zIndex(if (lifted) 1f else 0f)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            // Not offset(): that is mirrored in Arabic, away from the finger.
            .graphicsLayer {
                translationX = drag.value.x
                translationY = drag.value.y
            }
            .pointerInput(key) {
                val release: () -> Unit = {
                    scope.launch {
                        if (drag.value.getDistance() > 56.dp.toPx()) {
                            drag.animateTo(drag.value * 10f, tween(180))
                            gone()
                        } else {
                            drag.animateTo(Offset.Zero)
                        }
                    }
                }
                detectDragGestures(onDragEnd = release, onDragCancel = release) { change, amount ->
                    change.consume()
                    scope.launch { drag.snapTo(drag.value + amount) }
                }
            }
            .clip(shape)
            .background(MediumGray)
            // An edge, so it doesn't melt into a dark page.
            .border(1.dp, Hairline, shape)
            .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/** What [TranslateMessage] says: an offer to translate the page, or that it's done. */
enum class TranslatePrompt { OFFER, DONE }

/**
 * The browser's own word on translating the page, in place of the bar Google's translator
 * draws: an offer on a page in another language, then "translated" with the way back. Its
 * second line names the [language] and opens the list to pick another. Both can be closed or
 * dragged away; the ⋮ menu keeps the switch.
 */
@Composable
private fun TranslateMessage(
    prompt: TranslatePrompt,
    language: String,
    onAct: () -> Unit,
    onPick: (String) -> Unit,
    onHide: () -> Unit
) {
    val locale = LocalConfiguration.current.locales[0]
    val offer = prompt == TranslatePrompt.OFFER
    var picking by remember(prompt) { mutableStateOf(false) }
    // Left alone it goes by itself, like the browsers' own; not while a language is being picked.
    LaunchedEffect(prompt, picking) {
        if (!picking) {
            delay(if (offer) 12_000 else 6_000)
            onHide()
        }
    }
    PageMessage(key = prompt, onGone = onHide, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Icon(Icons.Filled.Translate, null, tint = AccentText, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(top = 4.dp)) {
            Text(
                stringResource(if (offer) R.string.browser_translate_offer else R.string.browser_translate_done),
                color = White, fontSize = 14.sp, fontWeight = FontWeight.Medium
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClickLabel = stringResource(R.string.browser_translate_language)) { picking = true }
                            .heightIn(min = 32.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(languageName(language, locale), color = AccentText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Icon(Icons.Filled.ArrowDropDown, null, tint = AccentText, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = picking, onDismissRequest = { picking = false }) {
                        val choices = remember(language, locale) {
                            (PageTweaks.TRANSLATE_LANGUAGES + PageTweaks.translateLanguage(locale) + language)
                                .distinct().sortedBy { languageName(it, locale) }
                        }
                        choices.forEach { code ->
                            DropdownMenuItem(
                                text = { Text(languageName(code, locale)) },
                                trailingIcon = { if (code == language) Icon(Icons.Filled.Check, null, tint = AccentText) },
                                onClick = {
                                    picking = false
                                    onPick(code)
                                }
                            )
                        }
                    }
                }
                Text(
                    " · " + stringResource(R.string.browser_translate_by),
                    color = TextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        PillButton(
            text = stringResource(if (offer) R.string.browser_translate_do else R.string.browser_translate_original),
            onClick = onAct,
            style = if (offer) PillStyle.Primary else PillStyle.Ghost,
            small = true
        )
        IconButton(onClick = onHide) { Icon(Icons.Filled.Close, stringResource(R.string.btn_close), tint = TextMuted) }
    }
}

/** A language as Google's translator names it ("fr", "zh-TW"), spelled out in the app's language. */
private fun languageName(code: String, locale: Locale): String =
    Locale.forLanguageTag(code).let { if (it.country.isEmpty()) it.getDisplayLanguage(locale) else it.getDisplayName(locale) }

/** The page sliding sideways under a finger on the address bar ([offset] px), as tabs change in Brave and Chrome. */
private class TabSlide(val scope: CoroutineScope) {
    // Pixels, so done within half of one (as Compose has it for offsets), not the default hundredth: no waiting on motion nobody sees.
    val offset = Animatable(0f, visibilityThreshold = 0.5f)
    var width = 0f
}

/** The tab a slide by [dx] brings in: +1 the next, -1 the one before; mirrored in Arabic, as the grid is. */
private fun tabStep(dx: Float, rtl: Boolean) = if ((dx < 0) != rtl) 1 else -1

/**
 * Swipes on the address bar, as in Brave: sideways the page follows the finger with the tab
 * beside it coming in, and shows that tab once let go far or fast enough; down shows every tab.
 * The bar itself stays put, and a tap still reaches the field.
 */
private fun Modifier.tabSwipes(
    enabled: Boolean,
    rtl: Boolean,
    slide: TabSlide,
    tabBeside: (step: Int) -> BrowserTab?,
    onPick: (BrowserTab) -> Unit,
    onDown: () -> Unit
): Modifier = if (!enabled) this else pointerInput(rtl) {
    val far = 48.dp.toPx()
    val commit = 90.dp.toPx()
    awaitEachGesture {
        // Seen before the field sees it (Initial pass), so a swipe never turns into a tap or a scroll of the text.
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        // Every point the screen took (one per frame gave flicks the wrong speed), but not the lift: it repeats
        // the last point a moment later, which reads as the finger stopping (Android leaves it out too).
        val velocity = VelocityTracker().apply { addPointerInputChange(down) }
        var lastMove = down.uptimeMillis
        var moved = Offset.Zero
        var sideways: Boolean? = null // null until the finger has gone far enough to tell
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
            moved += change.positionChange()
            if (sideways == null && moved.getDistance() > viewConfiguration.touchSlop) sideways = abs(moved.x) > abs(moved.y)
            if (sideways != null) change.consume()
            if (!change.pressed) {
                // Held still before letting go (over 40 ms, as Android counts it): no flick.
                if (change.uptimeMillis - lastMove > 40) velocity.resetTracking()
                break
            }
            velocity.addPointerInputChange(change)
            lastMove = change.uptimeMillis
            if (sideways != true) continue
            // With no tab that way the page only gives a little.
            val x = moved.x.coerceIn(-slide.width, slide.width)
            slide.scope.launch { slide.offset.snapTo(if (tabBeside(tabStep(x, rtl)) != null) x else x / 4) }
        }
        when (sideways) {
            true -> {
                val next = tabBeside(tabStep(moved.x, rtl))
                val go = TabList.slideGoesOn(moved.x, velocity.calculateVelocity().x, slide.width, commit)
                slide.scope.launch {
                    if (next != null && go) {
                        slide.offset.animateTo(sign(moved.x) * slide.width)
                        onPick(next)
                        slide.offset.snapTo(0f)
                    } else {
                        slide.offset.animateTo(0f)
                    }
                }
            }
            false -> if (moved.y > far) onDown()
            null -> Unit
        }
    }
}

@Composable
private fun BrowserBar(
    state: BrowserState,
    address: AddressBarState,
    tabCount: Int,
    onShowTabs: () -> Unit,
    slide: TabSlide,
    tabBeside: (step: Int) -> BrowserTab?,
    onPickTab: (BrowserTab) -> Unit,
    onNewTab: () -> Unit,
    onHistory: () -> Unit,
    onAddToStart: () -> Unit
) {
    val focus = LocalFocusManager.current
    val clipboard = LocalClipboardManager.current
    val editing = address.editing
    val field = address.field
    var menu by remember { mutableStateOf(false) }
    val display = state.currentUrl?.removePrefix("https://")?.removePrefix("http://")?.removePrefix("www.")?.trimEnd('/').orEmpty()
    val beside by rememberUpdatedState(tabBeside)
    val pick by rememberUpdatedState(onPickTab)
    val showTabs by rememberUpdatedState(onShowTabs)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    Row(
        Modifier.fillMaxWidth().background(Black).padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (state.canGoBack && !state.showingStart) {
            IconButton(onClick = { state.goBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back_desc), tint = White) }
        } else {
            IconButton(onClick = { state.goHome() }, enabled = !state.showingStart) {
                Icon(Icons.Filled.Home, stringResource(R.string.browser_start_page), tint = if (state.showingStart) White.copy(alpha = 0.3f) else White)
            }
        }
        Row(
            Modifier
                .weight(1f)
                .tabSwipes(!editing, rtl, slide, tabBeside = { beside(it) }, onPick = { pick(it) }, onDown = { showTabs() })
                .height(48.dp)
                .clip(CircleShape)
                .background(MediumGray)
                .border(1.5.dp, if (editing) Amber else Color.Transparent, CircleShape)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                if (!editing && state.currentUrl?.startsWith("https://") == true) Icons.Filled.Lock else Icons.Filled.Search,
                null,
                Modifier.size(15.dp),
                tint = White.copy(alpha = 0.5f)
            )
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                BasicTextField(
                    value = if (editing) field else TextFieldValue(display),
                    onValueChange = {
                        if (editing) {
                            if (it.text != field.text) address.typed = true
                            address.field = it
                        }
                    },
                    singleLine = true,
                    textStyle = TextStyle(color = White, fontSize = 13.sp, fontFamily = AppFont, textDirection = TextDirection.Ltr),
                    cursorBrush = SolidColor(Amber),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        if (field.text.isNotBlank()) state.load(field.text)
                        focus.clearFocus()
                    }),
                    modifier = Modifier.fillMaxWidth().onFocusChanged { f ->
                        if (f.isFocused && !editing) {
                            val full = state.currentUrl.orEmpty()
                            address.field = TextFieldValue(full, TextRange(0, full.length))
                            address.typed = false
                            // Offer what was just copied (a link copied in another app, say).
                            address.clip = runCatching { clipboard.getText()?.text }.getOrNull()
                                ?.trim()?.takeIf { it.isNotEmpty() && it.length <= 2000 && it != full }
                        }
                        address.editing = f.isFocused
                    }
                )
                if (!editing && display.isEmpty()) {
                    Text(stringResource(R.string.browser_search_hint), color = White.copy(alpha = 0.4f), fontSize = 13.sp, fontFamily = AppFont)
                }
            }
            if (editing && field.text.isNotEmpty()) {
                Icon(
                    Icons.Filled.Close, null,
                    Modifier.size(18.dp).clip(CircleShape).clickable {
                        address.field = TextFieldValue("")
                        address.typed = true
                    },
                    tint = White.copy(alpha = 0.6f)
                )
            }
        }
        if (state.isLoading) {
            IconButton(onClick = { state.stop() }) { Icon(Icons.Filled.Close, stringResource(R.string.browser_stop), tint = White) }
        } else {
            IconButton(onClick = { state.reload() }, enabled = !state.showingStart) {
                Icon(Icons.Filled.Refresh, stringResource(R.string.browser_reload), tint = if (state.showingStart) White.copy(alpha = 0.3f) else White)
            }
        }
        // The number of tabs in a square, as in other browsers; opens the list of tabs.
        val tabsLabel = stringResource(R.string.browser_tabs_desc, tabCount)
        IconButton(onClick = onShowTabs, modifier = Modifier.semantics { contentDescription = tabsLabel }) {
            Box(
                Modifier.size(22.dp).border(1.8.dp, White, RoundedCornerShape(5.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (tabCount > 99) "99+" else stringResource(R.string.browser_count, tabCount),
                    color = White,
                    fontSize = if (tabCount > 9) 9.sp else 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, stringResource(R.string.menu_desc), tint = White) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.browser_new_tab)) },
                    leadingIcon = { Icon(Icons.Filled.Add, null) },
                    onClick = { menu = false; onNewTab() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.browser_forward)) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowForward, null) },
                    enabled = state.canGoForward,
                    onClick = { menu = false; state.goForward() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.browser_history)) },
                    leadingIcon = { Icon(Icons.Filled.History, null) },
                    onClick = { menu = false; onHistory() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.browser_desktop_site)) },
                    leadingIcon = { Icon(Icons.Filled.DesktopWindows, null) },
                    trailingIcon = {
                        Checkbox(
                            checked = state.desktopMode, onCheckedChange = null,
                            colors = CheckboxDefaults.colors(checkedColor = Amber, checkmarkColor = OnAccent)
                        )
                    },
                    enabled = !state.showingStart,
                    onClick = { menu = false; state.toggleDesktop() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.browser_translate)) },
                    leadingIcon = { Icon(Icons.Filled.Translate, null) },
                    trailingIcon = {
                        Checkbox(
                            checked = state.translating, onCheckedChange = null,
                            colors = CheckboxDefaults.colors(checkedColor = Amber, checkmarkColor = OnAccent)
                        )
                    },
                    enabled = !state.showingStart,
                    onClick = { menu = false; state.toggleTranslate() }
                )
                if (state.adBlockAvailable) {
                    val blocked = state.adsBlocked.get()
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (state.adBlockOn && blocked > 0) stringResource(R.string.browser_block_ads_count, blocked)
                                else stringResource(R.string.browser_block_ads)
                            )
                        },
                        leadingIcon = { Icon(Icons.Filled.Shield, null) },
                        trailingIcon = {
                            Checkbox(
                                checked = state.adBlockOn, onCheckedChange = null,
                                colors = CheckboxDefaults.colors(checkedColor = Amber, checkmarkColor = OnAccent)
                            )
                        },
                        enabled = !state.showingStart,
                        onClick = { menu = false; state.toggleAdBlock() }
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.browser_add_to_start)) },
                    leadingIcon = { Icon(Icons.Filled.BookmarkAdd, null) },
                    enabled = !state.showingStart,
                    onClick = { menu = false; onAddToStart() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.browser_copy_link)) },
                    leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                    enabled = !state.showingStart,
                    onClick = { menu = false; state.currentUrl?.let { clipboard.setText(AnnotatedString(it)) } }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.browser_start_page)) },
                    leadingIcon = { Icon(Icons.Filled.Home, null) },
                    onClick = { menu = false; state.goHome() }
                )
            }
        }
    }
}

/** The site being added ([original] == null) or edited in [SiteDialog]. */
private data class SiteEditor(val original: BrowserSite?, val name: String, val url: String)

/**
 * The user's own start page: tap a site to open it, long-press it to edit, move or
 * remove it, and use the last tile to add one. The shipped sites can be removed too,
 * and restored in one tap.
 */
@Composable
private fun StartPage(
    sites: List<BrowserSite>,
    recent: List<HistoryEntry>,
    onOpenHistory: () -> Unit,
    showRestore: Boolean,
    onOpen: (String) -> Unit,
    onAdd: () -> Unit,
    onEdit: (BrowserSite) -> Unit,
    onMoveToTop: (BrowserSite) -> Unit,
    onRemove: (BrowserSite) -> Unit,
    onRestore: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(DarkGray)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppMark(56.dp)
        Spacer(Modifier.height(14.dp))
        Text(
            stringResource(R.string.browser_title),
            color = White,
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.browser_subtitle),
            color = TextMuted,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // null stands for the trailing "add site" tile.
            (sites + listOf<BrowserSite?>(null)).chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { site ->
                        if (site == null) {
                            AddSiteTile(onClick = onAdd, modifier = Modifier.weight(1f))
                        } else {
                            SiteTile(
                                site = site,
                                canMoveToTop = site != sites.first(),
                                onOpen = { onOpen(site.url) },
                                onEdit = { onEdit(site) },
                                onMoveToTop = { onMoveToTop(site) },
                                onRemove = { onRemove(site) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.browser_sites_hint),
            color = TextFaint,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
        if (showRestore) {
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onRestore) {
                Icon(Icons.Filled.RestartAlt, null, tint = AccentText, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.browser_restore_sites), color = AccentText, fontSize = 12.sp)
            }
        }
        if (recent.isNotEmpty()) {
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.browser_recent),
                    color = White,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    stringResource(R.string.browser_see_all),
                    color = AccentText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onOpenHistory).padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Black)
                    .padding(vertical = 4.dp)
            ) {
                recent.forEach { entry -> HistoryRow(entry, onOpen = { onOpen(entry.url) }) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SiteTile(
    site: BrowserSite,
    canMoveToTop: Boolean,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onMoveToTop: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menu by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    Box(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .combinedClickable(
                    onClick = onOpen,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        menu = true
                    }
                )
                .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val color = Color(site.argb)
            Box(
                Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Black),
                contentAlignment = Alignment.Center
            ) {
                Text(site.initial(), color = TextMuted, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                site.name,
                color = TextMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.browser_edit)) },
                leadingIcon = { Icon(Icons.Filled.Edit, null) },
                onClick = { menu = false; onEdit() }
            )
            if (canMoveToTop) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.browser_move_top)) },
                    leadingIcon = { Icon(Icons.Filled.VerticalAlignTop, null) },
                    onClick = { menu = false; onMoveToTop() }
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.browser_remove), color = LedRed) },
                leadingIcon = { Icon(Icons.Filled.Delete, null, tint = LedRed) },
                onClick = { menu = false; onRemove() }
            )
        }
    }
}

@Composable
private fun AddSiteTile(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(60.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(1.5.dp, Hairline, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Add, null, tint = TextMuted)
        }
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.browser_add_site), color = TextMuted, fontSize = 12.sp, maxLines = 1)
    }
}

/** First letter (or emoji) of the site's name for its tile. */
private fun BrowserSite.initial(): String {
    val n = name.trim()
    if (n.isEmpty()) return "?"
    return String(Character.toChars(n.codePointAt(0))).uppercase()
}

/** Text fields in the browser's dialogs. */
@Composable
internal fun dialogFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Amber,
    unfocusedBorderColor = LightGray,
    errorBorderColor = LedRed,
    cursorColor = Amber,
    focusedTextColor = White,
    unfocusedTextColor = White,
    errorTextColor = White,
    focusedLabelColor = Amber,
    unfocusedLabelColor = White.copy(alpha = 0.6f),
    errorLabelColor = LedRed,
    errorSupportingTextColor = LedRed,
    focusedPlaceholderColor = White.copy(alpha = 0.35f),
    unfocusedPlaceholderColor = White.copy(alpha = 0.35f)
)

/** Add or edit a start page site: its web address (checked as you type) and a name. */
@Composable
private fun SiteDialog(
    editor: SiteEditor,
    onDismiss: () -> Unit,
    onSave: (name: String, url: String) -> Unit
) {
    var url by remember(editor) { mutableStateOf(editor.url) }
    var name by remember(editor) { mutableStateOf(editor.name) }
    var urlEdited by remember(editor) { mutableStateOf(false) }
    // A blank "add site" dialog opens ready to type the address.
    val urlFocus = remember { FocusRequester() }
    LaunchedEffect(editor) { if (editor.url.isEmpty()) urlFocus.requestFocus() }
    val normalized = BrowserSitesRepository.normalizeUrl(url)
    val showError = urlEdited && url.isNotBlank() && normalized == null
    val fieldColors = dialogFieldColors()
    // Reads the fields when tapped. (A local fun captured `normalized` and the Compose
    // compiler kept an early copy of it, which saved a half-typed address.)
    val save: () -> Unit = {
        BrowserSitesRepository.normalizeUrl(url)?.let { address ->
            onSave(name.trim().ifEmpty { BrowserSitesRepository.defaultName(address) }, address)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MediumGray,
        title = {
            Text(
                stringResource(if (editor.original == null) R.string.browser_add_site else R.string.browser_edit_site),
                color = AccentText,
                fontFamily = AppFont
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it.replace("\n", ""); urlEdited = true },
                    label = { Text(stringResource(R.string.browser_site_url)) },
                    placeholder = { Text("example.com", style = TextStyle(textDirection = TextDirection.Ltr)) },
                    singleLine = true,
                    isError = showError,
                    supportingText = if (showError) {
                        { Text(stringResource(R.string.browser_site_url_invalid)) }
                    } else null,
                    // Web addresses always read left to right, even in the Arabic UI.
                    textStyle = TextStyle(fontFamily = AppFont, fontSize = 13.sp, textDirection = TextDirection.Ltr),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().focusRequester(urlFocus)
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.replace("\n", "").take(40) },
                    label = { Text(stringResource(R.string.browser_site_name)) },
                    placeholder = normalized?.let { address ->
                        { Text(BrowserSitesRepository.defaultName(address)) }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = save, enabled = normalized != null) {
                Text(
                    stringResource(if (editor.original == null) R.string.btn_add else R.string.btn_save),
                    color = if (normalized != null) Amber else White.copy(alpha = 0.3f),
                    fontFamily = AppFont
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel), color = White.copy(alpha = 0.6f), fontFamily = AppFont)
            }
        }
    )
}

@Composable
private fun DownloadFab(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(count > 0) {
        if (count > 0) {
            scale.animateTo(1.12f, tween(140))
            scale.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMediumLow))
        }
    }
    val found = count > 0
    Row(
        modifier
            .scale(scale.value)
            .clip(CircleShape)
            .background(if (found) Amber else MediumGray)
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Download, null, tint = if (found) OnAccent else TextMuted, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            if (found) stringResource(R.string.browser_download_count, count) else stringResource(R.string.browser_find_video),
            color = if (found) OnAccent else White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp
        )
    }
}

@Composable
private fun MediaSheet(
    title: String,
    formats: List<FormatInfo>,
    onSave: (FormatInfo) -> Unit,
    onAnalyze: () -> Unit
) {
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
        Text(
            stringResource(R.string.browser_sheet_title),
            color = AccentText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = AppFont,
            letterSpacing = tracked(2f)
        )
        if (title.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(title, color = White.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(14.dp))

        if (formats.isEmpty()) {
            Text(
                stringResource(R.string.browser_nothing_found),
                color = White.copy(alpha = 0.75f),
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
            Spacer(Modifier.height(16.dp))
            SheetButton(stringResource(R.string.browser_analyze), filled = true, onClick = onAnalyze)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                formats.forEach { f ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Black)
                            .border(1.dp, Hairline, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Videos show their cover and length, so the one playing stands out from ads.
                        if (f.isAudioOnly) {
                            KindIcon(Icons.Filled.MusicNote)
                        } else {
                            MediaThumb(
                                cover = f.previewUrl.ifBlank { f.imageUrl },
                                durationSec = f.durationSec,
                                isVideo = !f.isImage,
                                modifier = Modifier.width(72.dp).aspectRatio(16f / 9f)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(f.resolution, color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont)
                            Text(f.extension.uppercase(), color = White.copy(alpha = 0.5f), fontSize = 11.sp, fontFamily = AppFont)
                        }
                        Text(
                            stringResource(R.string.browser_save),
                            color = OnAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFont,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Amber)
                                .clickable { onSave(f) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            SheetButton(stringResource(R.string.browser_more_qualities), filled = false, onClick = onAnalyze)
        }
    }
}

@Composable
private fun KindIcon(icon: ImageVector) {
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(Amber.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = AccentText, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SheetButton(label: String, filled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (filled) Amber else Color.Transparent)
            .border(1.dp, Amber, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (filled) OnAccent else Amber,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            fontFamily = AppFont,
            letterSpacing = tracked(1f)
        )
    }
}

/** The address bar's typing state, shared with the suggestions shown under it while typing. */
@Stable
private class AddressBarState {
    var editing by mutableStateOf(false)
    var field by mutableStateOf(TextFieldValue(""))
    /** False until the user changes the text (the bar opens holding the current address). */
    var typed by mutableStateOf(false)
    /** What was on the clipboard when typing started, offered as the first suggestion. */
    var clip by mutableStateOf<String?>(null)
}

/**
 * Shown over the page while typing an address: the link (or text) just copied, then history
 * matching what's typed (the most recent pages before anything is typed).
 */
@Composable
private fun AddressSuggestions(
    query: String,
    clip: String?,
    history: List<HistoryEntry>,
    onOpen: (String) -> Unit,
    onSeeAll: () -> Unit
) {
    val matches = remember(query, history) { HistoryList.search(history, query, 8) }
    Column(
        Modifier
            .fillMaxSize()
            .background(DarkGray)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp)
    ) {
        if (clip != null && query.isBlank()) {
            SuggestionLabel(stringResource(R.string.browser_copied))
            val isLink = Regex("""^(https?://)?[\w-]+(\.[\w-]+)+(/\S*)?$""", RegexOption.IGNORE_CASE).matches(clip) ||
                Regex("""https?://\S+""").containsMatchIn(clip)
            SuggestionRow(
                icon = Icons.Filled.ContentPaste,
                title = stringResource(if (isLink) R.string.browser_go_copied_link else R.string.browser_search_copied),
                subtitle = clip,
                onClick = { onOpen(clip) }
            )
        }
        if (matches.isNotEmpty()) {
            SuggestionLabel(stringResource(if (query.isBlank()) R.string.browser_recent else R.string.browser_from_history))
            matches.forEach { entry ->
                SuggestionRow(
                    icon = Icons.Filled.History,
                    title = entry.title.ifBlank { displayAddress(entry.url) },
                    subtitle = displayAddress(entry.url),
                    onClick = { onOpen(entry.url) }
                )
            }
        }
        if (history.isNotEmpty()) {
            TextButton(onClick = onSeeAll, modifier = Modifier.padding(horizontal = 8.dp)) {
                Icon(Icons.Filled.History, null, tint = AccentText, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.browser_see_all_history), color = AccentText, fontSize = 12.sp, fontFamily = AppFont)
            }
        } else if (clip == null) {
            Text(
                stringResource(R.string.browser_history_empty),
                color = White.copy(alpha = 0.5f),
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
            )
        }
    }
}

@Composable
private fun SuggestionLabel(text: String) {
    Text(
        text,
        color = White.copy(alpha = 0.5f),
        fontSize = 10.sp,
        fontFamily = AppFont,
        letterSpacing = tracked(2f),
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 4.dp)
    )
}

@Composable
private fun SuggestionRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = AccentText, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                color = White.copy(alpha = 0.5f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(textDirection = TextDirection.Ltr)
            )
        }
    }
}

/** Everything the browser visited, by day: tap to open, remove one, or clear it all. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistorySheet(
    entries: List<HistoryEntry>,
    onOpen: (String) -> Unit,
    onRemove: (HistoryEntry) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    val today = stringResource(R.string.browser_today)
    val yesterday = stringResource(R.string.browser_yesterday)
    val days = remember(entries, locale) {
        val now = System.currentTimeMillis()
        val dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM, locale)
        entries.groupBy { e ->
            when (HistoryList.daysAgo(e.visitedAt, now, TimeZone.getDefault().getOffset(now).toLong())) {
                0L -> today
                1L -> yesterday
                else -> dateFormat.format(Date(e.visitedAt))
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = DarkGray
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.browser_history_title),
                    color = AccentText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont,
                    letterSpacing = tracked(2f),
                    modifier = Modifier.weight(1f)
                )
                if (entries.isNotEmpty()) {
                    TextButton(onClick = { confirmClear = true }) {
                        Text(stringResource(R.string.browser_history_clear), color = LedRed, fontSize = 12.sp, fontFamily = AppFont)
                    }
                }
            }
            if (entries.isEmpty()) {
                Text(
                    stringResource(R.string.browser_history_empty),
                    color = White.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
                )
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 560.dp)) {
                    days.forEach { (day, list) ->
                        item(key = "day:$day") { SuggestionLabel(day) }
                        items(list, key = { it.url }) { entry ->
                            HistoryRow(entry, onOpen = { onOpen(entry.url) }, onRemove = { onRemove(entry) }, locale = locale)
                        }
                    }
                }
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = MediumGray,
            title = { Text(stringResource(R.string.browser_history_clear_title), color = LedRed, fontFamily = AppFont) },
            text = { Text(stringResource(R.string.browser_history_clear_message), color = White, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = { onClear(); confirmClear = false }) {
                    Text(stringResource(R.string.browser_history_clear), color = LedRed, fontFamily = AppFont)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.btn_cancel), color = White.copy(alpha = 0.6f), fontFamily = AppFont)
                }
            }
        )
    }
}

/** A visited page: the site's letter, its title, address and (with [locale]) the time of the visit. */
@Composable
private fun HistoryRow(
    entry: HistoryEntry,
    onOpen: () -> Unit,
    onRemove: (() -> Unit)? = null,
    locale: Locale? = null
) {
    val host = BrowserSitesRepository.hostOf(entry.url)
    val color = Color(BrowserSitesRepository.tintFor(entry.url))
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(start = 16.dp, end = if (onRemove != null) 4.dp else 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.16f))
                .border(1.dp, color.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            val letter = host.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
            Text(letter, color = color, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.title.ifBlank { displayAddress(entry.url) }, color = White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val time = locale?.let { DateFormat.getTimeInstance(DateFormat.SHORT, it).format(Date(entry.visitedAt)) }
            Text(
                // Each part keeps its own direction ("localhost", "1:26 ص") inside the Arabic layout.
                listOfNotNull(host.ifBlank { null }, time).joinToString(" · ") { "\u2068$it\u2069" },
                color = White.copy(alpha = 0.5f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onRemove != null) {
            IconButton(onClick = onRemove) {
                Icon(Icons.Filled.Close, stringResource(R.string.browser_history_remove), tint = White.copy(alpha = 0.5f), modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** "https://www.example.com/a/" → "example.com/a". */
internal fun displayAddress(url: String): String =
    url.removePrefix("https://").removePrefix("http://").removePrefix("www.").trimEnd('/')
