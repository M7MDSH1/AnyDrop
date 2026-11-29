package com.anydrop.app.ui.browser

import android.content.Intent
import android.net.Uri
import java.util.Locale

/**
 * Small fixes the in-app browser applies to every page (injected at document start):
 *
 *  - Pop-ups pushing the app. TikTok's mobile site covers the feed with "Get the
 *    full app experience", and its desktop site with a "What do you want to watch"
 *    picker. Both are closed automatically (their own "Not now" / X is pressed) and
 *    hidden so they never flash. Rules are per site and keyed on the site's test
 *    hooks and component names, which change far less often than its class hashes.
 *  - Desktop mode. Desktop pages that declare `width=device-width` get laid out at
 *    phone width and come out cut off. As in Chrome's "Desktop site", the layout is
 *    pinned to [DESKTOP_WIDTH] and zoomed out to fit the screen (pinch to zoom in).
 *    Only active while the desktop user agent is set.
 *
 * TikTok's mobile site also stops loading new videos for visitors without the app and
 * turns swipes into app-install redirects ([isAppInstallRedirect] refuses those, so
 * the page at least stays put); its desktop site has no such limit, so desktop mode
 * is the way to scroll TikTok.
 */
object PageTweaks {

    const val DESKTOP_WIDTH = 1024

    val JS = """
(() => {
  if (window.__anydropTweaks) return;
  // Not enumerable, so pages listing the window's keys don't see it.
  Object.defineProperty(window, '__anydropTweaks', { value: true });

  const NAGS = [
    {
      host: /(^|\.)tiktok\.com$/,
      hide: [
        '[class*="DivModalContainer"]:has([data-e2e="middle-cta-container"])',
        '[role="dialog"]:has([class*="DivInterestSelectorContainer"])'
      ],
      dismiss: [
        '[data-e2e="alt-middle-cta-cancel-btn"]',
        '[role="dialog"]:has([class*="DivInterestSelectorContainer"]) [class*="DivCloseButtonWrapper"]'
      ]
    }
  ];
  const nag = NAGS.find((r) => r.host.test(location.hostname));
  if (nag) {
    const css = document.createElement('style');
    css.textContent = nag.hide.join(',') + '{display:none!important}';
    const addCss = () => (document.head || document.documentElement).appendChild(css);
    if (document.documentElement) addCss(); else document.addEventListener('DOMContentLoaded', addCss);
    let queued = false;
    const sweep = () => {
      queued = false;
      for (const selector of nag.dismiss) {
        const button = document.querySelector(selector);
        if (button) button.click();
      }
    };
    new MutationObserver(() => {
      if (!queued) { queued = true; requestAnimationFrame(sweep); }
    }).observe(document, { childList: true, subtree: true });
  }

  if (/Windows NT|Macintosh/.test(navigator.userAgent)) {
    // Fit the desktop layout to the screen; the user can still pinch to zoom in.
    const viewport = () => {
      const fit = Math.min(1, screen.width / $DESKTOP_WIDTH).toFixed(3);
      return 'width=$DESKTOP_WIDTH, initial-scale=' + fit + ', minimum-scale=' + fit;
    };
    const pin = () => {
      const head = document.head;
      if (!head) return;
      let meta = head.querySelector('meta[name="viewport"]');
      if (!meta) {
        meta = document.createElement('meta');
        meta.name = 'viewport';
        head.prepend(meta);
      }
      const want = viewport();
      if (meta.content !== want) meta.content = want;
    };
    const watchHead = () => {
      pin();
      new MutationObserver(pin).observe(document.head, {
        childList: true, subtree: true, attributes: true, attributeFilter: ['content', 'name']
      });
    };
    if (document.head) watchHead();
    else {
      const wait = new MutationObserver(() => {
        if (document.head) { wait.disconnect(); watchHead(); }
      });
      wait.observe(document, { childList: true, subtree: true });
    }
    // Rotating the phone changes the screen width: refit.
    addEventListener('orientationchange', () => setTimeout(pin, 300));
  }
})();
""".trimIndent()

    /**
     * "Translate page": Google's website translator, loaded into the page on screen, turns its
     * text into [language] in place (the text goes to Google for that). The page stays on its own
     * address, so sign-ins, the ad rules and the media scan carry on as before. The translator
     * reads the language from the site's `googtrans` cookie as it starts. What it draws itself
     * (a bar across the top that pushes the page down, a spinner, a pop-up with the original
     * text) is hidden: the browser shows its own message, which names Google Translate.
     *
     * shortcut: sites whose security policy refuses outside scripts (GitHub, X) can't be
     * translated this way and are reported by [TRANSLATE_STATE_JS]; an on-device translator
     * would reach them, at the price of a download per language.
     */
    fun translateJs(language: String) = """
(() => {
  if (window.__anydropTranslate) return;
  Object.defineProperty(window, '__anydropTranslate', { value: { failed: false } });
  $CLEAR_TRANSLATE_COOKIES_JS
  document.cookie = 'googtrans=/auto/$language; path=/';
  const css = document.createElement('style');
  // The frames carry the class in every version of the translator; the spinner only has a made-up one.
  css.textContent = 'iframe.skiptranslate,#goog-gt-tt,.VIpgJd-ZVi9od-aZ2wEe-wOHMyf,.goog-te-spinner-pos{display:none!important}' +
    'body{top:0!important}' +
    '.VIpgJd-yAWNEb-VIpgJd-fmcmS-sn54Q,.goog-text-highlight{background:none!important;box-shadow:none!important}';
  (document.head || document.documentElement).appendChild(css);
  window.__anydropTranslateStart = () => {
    // The translator wants a place for its language menu, which the browser doesn't show.
    const box = document.body.appendChild(document.createElement('div'));
    box.style.display = 'none';
    new google.translate.TranslateElement({ pageLanguage: 'auto', autoDisplay: false }, box);
  };
  const script = document.createElement('script');
  script.src = 'https://translate.google.com/translate_a/element.js?cb=__anydropTranslateStart&hl=$language';
  script.onerror = () => {
    window.__anydropTranslate.failed = true;
    $CLEAR_TRANSLATE_COOKIES_JS
  };
  (document.head || document.documentElement).appendChild(script);
})();
""".trimIndent()

    // The translator copies its cookie to the site's parent domains (".wikipedia.org"), and
    // reads those first: a language left there would win over the one asked for, and would
    // outlive "Show original". So the cookie is cleared at every level.
    private const val CLEAR_TRANSLATE_COOKIES_JS =
        "for (let host = location.hostname.split('.'), gone = 'googtrans=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/'; " +
            "host.length; host.shift()) { document.cookie = gone; document.cookie = gone + '; domain=.' + host.join('.'); }"

    /** How the translation is going: "done", "failed" (the page refused the translator's script) or "" (not yet). */
    const val TRANSLATE_STATE_JS = "(()=>{const t=window.__anydropTranslate;return !t?'':t.failed?'failed':" +
        "/(^| )translated-(ltr|rtl)( |${'$'})/.test(document.documentElement.className)?'done':''})()"

    /**
     * Whether the page on screen is in another language than each of [languages] (tags like
     * "ar-SA": the phone's, and the one pages are translated into when that is another): the
     * cue for offering to translate it. Worked out on the phone from the page's own text;
     * nothing is sent anywhere.
     *
     * A page that says it is in the phone's language is taken at its word: its menus are, even
     * when the names and titles it lists are not (Instagram's Arabic sign-in page is one fifth
     * Arabic letters, the rest a list of language names). Otherwise the letters decide: a page
     * with under a fifth of them in the phone's script is foreign (an Arabic shop full of
     * English product names still has three fifths). Another language a page names for itself
     * counts only when it is written in the same script, because templates leave `lang="en"`
     * on Arabic pages.
     */
    fun foreignPageJs(languages: Collection<String>) =
        languages.joinToString(",", "[", "]") { "'$it'" } + ".every($FOREIGN_PAGE_JS)"

    private val FOREIGN_PAGE_JS = """
((phone) => {
  const text = ((document.body && document.body.innerText) || '').slice(0, 4000);
  const letters = (text.match(/\p{L}/gu) || []).length;
  if (letters < 40) return false;
  try {
    const own = new Intl.Locale(phone).maximize();
    let page = null;
    // A page that names no language, or a broken one, throws here.
    try { page = new Intl.Locale(document.documentElement.lang).maximize(); } catch (e) {}
    if (page && page.language === own.language) return false;
    // Chinese, Japanese and Korean use several scripts; one of them is enough to tell their text.
    const script = { Hans: 'Hani', Hant: 'Hani', Jpan: 'Hira', Kore: 'Hang' }[own.script] || own.script;
    const mine = (text.match(new RegExp('\\p{Script=' + script + '}', 'gu')) || []).length;
    if (mine * 5 < letters) return true;
    return !!page && page.script === own.script;
  } catch (e) {
    return false;
  }
})
""".trimIndent()

    /**
     * Forgets the language on the page and loads it again: as its site wrote it when the site
     * is no longer translated, in the newly picked language when it still is.
     */
    const val TRANSLATE_RESET_JS = "$CLEAR_TRANSLATE_COOKIES_JS location.reload();"

    /**
     * The languages the translate message lets you pick, as Google's translator names them;
     * the phone's own is added when it isn't one of them.
     *
     * shortcut: the most spoken of the translator's 240 or so; add a code here when one is missed.
     */
    val TRANSLATE_LANGUAGES = listOf(
        "ar", "bn", "zh-CN", "zh-TW", "cs", "nl", "en", "tl", "fr", "de", "el", "iw", "hi", "hu", "id", "it", "ja",
        "ko", "ku", "ms", "fa", "pl", "pt", "ro", "ru", "es", "sw", "sv", "th", "tr", "uk", "ur", "vi"
    )

    /** [locale]'s language as Google's translator names it. */
    fun translateLanguage(locale: Locale): String = when (locale.language) {
        "zh" -> if (locale.script == "Hant" || locale.country in setOf("TW", "HK", "MO")) "zh-TW" else "zh-CN"
        // Google knows Hebrew by its old code and Indonesian by its new one; Android may report either.
        "he" -> "iw"
        "in" -> "id"
        // Its own names for Filipino, Norwegian and Javanese (checked against its list of 249).
        "fil" -> "tl"
        "nb" -> "no"
        "jv" -> "jw"
        else -> locale.language
    }

    /**
     * App-install redirect services (AppsFlyer OneLink, Adjust). Pages send you through
     * them to reach the Play Store; TikTok does it on a swipe in its feed. They never
     * lead to web content, so the browser just stays on the page instead.
     */
    fun isAppInstallRedirect(uri: Uri): Boolean {
        val host = uri.host?.lowercase() ?: return false
        return host == "onelink.me" || host.endsWith(".onelink.me") ||
            host == "app.adjust.com" || host == "adj.st" || host.endsWith(".adj.st")
    }

    /**
     * Where to go for an `intent://` link a page opens. Sites use these to push you
     * into their app; only a web fallback is followed. App-store fallbacks (market://,
     * Play Store pages) are dropped, so the page simply stays where it is.
     */
    fun webFallbackFor(intentUri: String): String? {
        val fallback = runCatching { Intent.parseUri(intentUri, Intent.URI_INTENT_SCHEME) }.getOrNull()
            ?.getStringExtra("browser_fallback_url") ?: return null
        val uri = Uri.parse(fallback)
        if (uri.scheme != "https" && uri.scheme != "http") return null
        val host = uri.host.orEmpty()
        if (host == "play.google.com" || host == "apps.apple.com" || host == "itunes.apple.com") return null
        return fallback
    }
}
