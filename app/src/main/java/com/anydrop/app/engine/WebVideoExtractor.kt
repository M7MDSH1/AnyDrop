package com.anydrop.app.engine

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.anydrop.app.data.repository.FileNameHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.util.Collections
import kotlin.coroutines.resume

/** A media URL found on a web page, with a confidence score (higher = more likely the real one). */
data class MediaCandidate(
    val url: String,
    val score: Int,
    val source: String,
    val width: Int = 0,
    val height: Int = 0,
    val code: String? = null,
    val quality: String? = null,
    /** Position in a multi-photo/video post (carousel), or -1. */
    val slide: Int = -1,
    /** Cover picture of a video slide, for previews. */
    val cover: String? = null,
    /** Length in seconds, 0 when unknown. */
    val duration: Int = 0,
    /** The video's own title, when the page names it. */
    val title: String? = null,
    val referer: String = "",
    val origin: String = "",
) {
    val pixels: Int get() = width * height
    val isHls: Boolean get() = url.substringBefore('?').lowercase().endsWith(".m3u8")
    val isDash: Boolean get() = url.substringBefore('?').lowercase().endsWith(".mpd")
}

data class PageScan(
    val pageUrl: String,
    val title: String,
    val uploader: String,
    val thumbnail: String?,
    val videos: List<MediaCandidate>,
    val images: List<MediaCandidate>,
    val userAgent: String,
    /** Videos the page links to (suggestions, playlists); only collected in whole-page scans. */
    val links: List<PageLink> = emptyList(),
)

/** A video the page links to, with what the page shows of it. */
data class PageLink(val url: String, val thumb: String?, val duration: Int, val title: String)

/**
 * Finds media the way a browser sees it. This is what lets Instagram (and any other site)
 * work without logging in: a real browser engine loads the page anonymously, then the media
 * URLs are read out of the page's data, its network traffic and its <video> tags.
 *
 * Verified 2026-09: logged-out Instagram serves `video_versions` (progressive MP4 with audio)
 * only to a *desktop* browser; the mobile page is an "open in app" wall with no media data.
 */
object MediaSniffer {

    private const val TAG = "MediaSniffer"

    /**
     * Injected into every page. Hooks fetch/XHR so JSON the page downloads is scanned too, and
     * exposes window.__ad.collect(). ES5 only; `$` written as ${'$'} for the Kotlin raw string.
     */
    val CORE_JS = """
(function () {
  if (window.__ad) return;
  var ad = window.__ad = { hits: [], seen: {}, imgs: [], seenImg: {}, scanned: (typeof WeakSet !== 'undefined') ? new WeakSet() : null };
  var MEDIA_PATH = /\.(mp4|m3u8|webm|mov|m4v|mkv|mpd)${'$'}/i;
  function clean(u) {
    if (typeof u !== 'string') return null;
    u = u.replace(/\\u0026/gi, '&').replace(/\\u003d/gi, '=').replace(/\\u002f/gi, '/')
         .replace(/\\\//g, '/').replace(/&amp;/g, '&').replace(/\\+${'$'}/, '').trim();
    if (u.indexOf('//') === 0) u = location.protocol + u;
    if (!/^https?:\/\//i.test(u)) return null;
    return u;
  }
  function pathOf(u) { return u.split('#')[0].split('?')[0]; }
  function isMedia(u) { return !!u && MEDIA_PATH.test(pathOf(u)); }
  function junk(u) {
    return /[?&](bytestart|byteend|range)=/i.test(u) || /\.(m4s|ts)${'$'}/i.test(pathOf(u)) ||
      /googlevideo\.com|doubleclick|googlesyndication|googleads|adservice|imasdk|adnxs|moatads|\/ads\//i.test(u);
  }
  function add(u, score, src, meta) {
    u = clean(u);
    if (!u || junk(u)) return;
    var k, prev = ad.seen[u];
    if (prev) {
      if (score > prev.score) prev.score = score;
      if (meta) for (k in meta) if (meta[k] != null && prev[k] == null) prev[k] = meta[k];
      return;
    }
    var c = { url: u, score: score, src: src };
    if (meta) for (k in meta) if (meta[k] != null) c[k] = meta[k];
    ad.seen[u] = c;
    ad.hits.push(c);
  }
  function addImg(u, meta) {
    u = clean(u);
    if (!u || ad.seenImg[u]) return;
    var c = { url: u, score: 100, src: 'ig' };
    for (var k in meta) if (meta[k] != null) c[k] = meta[k];
    ad.seenImg[u] = c;
    ad.imgs.push(c);
  }
  function largest(list) {
    var best = null;
    for (var i = 0; i < list.length; i++) {
      var v = list[i];
      if (v && v.url && (!best || (v.width || 0) * (v.height || 0) > (best.width || 0) * (best.height || 0))) best = v;
    }
    return best;
  }
  // What a page's data says about a video next to its address: cover, length, title.
  function urlOf(v) { return typeof v === 'string' ? v : (v && typeof v === 'object' ? (v.url || v.uri || v.src || null) : null); }
  var THUMB_KEYS = ['thumbnailUrl', 'thumbnail_url', 'thumbnail', 'poster', 'poster_url', 'posterUrl', 'cover', 'coverUrl',
    'cover_url', 'preview_image', 'previewImage', 'image', 'display_url', 'thumb', 'preferred_thumbnail'];
  function thumbOf(o) {
    for (var i = 0; i < THUMB_KEYS.length; i++) {
      var v = o[THUMB_KEYS[i]];
      if (Array.isArray(v)) v = v[0];
      if (v && typeof v === 'object' && v.image) v = v.image;
      var s = clean(urlOf(v));
      if (s && !isMedia(s)) return s;
    }
    return null;
  }
  function secs(v) {
    if (typeof v === 'number') return isFinite(v) && v > 0 ? (v > 86400 ? v / 1000 : v) : 0;
    if (typeof v !== 'string' || !v) return 0;
    var m = /^P(?:\d+D)?T?(?:(\d+)H)?(?:(\d+)M)?(?:([\d.]+)S)?${'$'}/i.exec(v);
    if (m && (m[1] || m[2] || m[3])) return (+m[1] || 0) * 3600 + (+m[2] || 0) * 60 + (+m[3] || 0);
    m = /^(?:(\d+):)?(\d{1,2}):(\d{2})${'$'}/.exec(v);
    if (m) return (+m[1] || 0) * 3600 + (+m[2]) * 60 + (+m[3]);
    return /^\d+(\.\d+)?${'$'}/.test(v) ? secs(parseFloat(v)) : 0;
  }
  function durOf(o) {
    var d = secs(o.duration) || secs(o.video_duration) || secs(o.length_seconds) || secs(o.lengthSeconds) ||
      secs(o.length_in_second) || secs(o.durationSeconds) || secs(o.duration_seconds);
    if (!d) { var ms = o.playable_duration_in_ms || o.duration_ms || o.durationMs; if (typeof ms === 'number' && ms > 0) d = ms / 1000; }
    return d ? Math.round(d) : null;
  }
  function titleOf(o) {
    var t = o.title || o.name || o.headline;
    return typeof t === 'string' && t.length > 1 && t.length < 300 ? t : null;
  }
  var HD = { browser_native_hd_url: 1, playable_url_quality_hd: 1, hd_src: 1, hd_src_no_ratelimit: 1 };
  var SD = { browser_native_sd_url: 1, playable_url: 1, sd_src: 1, sd_src_no_ratelimit: 1 };
  var KEYS = { video_url: 1, videoUrl: 1, contentUrl: 1, content_url: 1, download_url: 1, downloadUrl: 1,
    playback_url: 1, playbackUrl: 1, stream_url: 1, hls_url: 1, hlsUrl: 1, hls: 1, mp4: 1, mp4_url: 1,
    file: 1, src: 1, url: 1, source: 1, video: 1, play_addr: 1, playAddr: 1, downloadAddr: 1 };
  // `inherit`: carousel slides carry their own `code`, but belong to the parent post.
  // `slide`: position in the post's carousel, so slides keep their order and identity.
  function walk(o, ctx, depth, inherit, slide) {
    if (!o || depth > 60) return;
    var i;
    if (Array.isArray(o)) { for (i = 0; i < o.length; i++) walk(o[i], ctx, depth + 1, inherit, slide); return; }
    if (typeof o !== 'object') return;
    var code = ctx;
    if (!inherit) {
      if (typeof o.code === 'string' && /^[A-Za-z0-9_-]{5,40}${'$'}/.test(o.code)) code = o.code;
      else if (typeof o.shortcode === 'string') code = o.shortcode;
    }
    if (Array.isArray(o.carousel_media)) {
      for (i = 0; i < o.carousel_media.length; i++) walk(o.carousel_media[i], code, depth + 1, true, i);
    }
    var sidecar = o.edge_sidecar_to_children && o.edge_sidecar_to_children.edges;
    if (Array.isArray(sidecar)) {
      for (i = 0; i < sidecar.length; i++) walk(sidecar[i] && sidecar[i].node, code, depth + 1, true, i);
    }
    var vv = o.video_versions;
    if (vv && vv.length) {
      var best = largest(vv);
      var cover = o.image_versions2 && o.image_versions2.candidates ? largest(o.image_versions2.candidates) : null;
      if (best) add(best.url, 100, 'ig', { code: code, w: best.width || o.original_width, h: best.height || o.original_height,
        slide: slide, cover: cover && cover.url, dur: durOf(o) });
    } else if (o.image_versions2 && o.image_versions2.candidates && !o.carousel_media) {
      // Instagram/Threads photo (or one photo slide of a carousel).
      var img = largest(o.image_versions2.candidates);
      if (img) addImg(img.url, { code: code, w: img.width, h: img.height, slide: slide });
    }
    if (typeof o.video_url === 'string' && (o.is_video === true || /Video/.test(o.__typename || ''))) {
      var d = o.dimensions || {};
      add(o.video_url, 98, 'ig', { code: code, w: d.width, h: d.height, slide: slide, cover: o.display_url, dur: durOf(o) });
    } else if (typeof o.display_url === 'string' && o.is_video === false && !o.edge_sidecar_to_children) {
      var dd = o.dimensions || {};
      addImg(o.display_url, { code: code, w: dd.width, h: dd.height, slide: slide });
    }
    if (o['@type'] === 'VideoObject' && typeof o.contentUrl === 'string') {
      add(o.contentUrl, 82, 'ld', { cover: thumbOf(o), dur: durOf(o), title: titleOf(o) });
    }
    for (var k in o) {
      if (!Object.prototype.hasOwnProperty.call(o, k)) continue;
      if (k === 'carousel_media' || k === 'edge_sidecar_to_children') continue; // walked above
      var val = o[k];
      if (typeof val === 'string') {
        if (val.length < 10 || val.length > 5000) continue;
        if (HD[k]) add(val, 95, 'fb', { q: 'HD', code: code, cover: thumbOf(o), dur: durOf(o) });
        else if (SD[k]) add(val, 88, 'fb', { q: 'SD', code: code, cover: thumbOf(o), dur: durOf(o) });
        else if (KEYS[k] && isMedia(clean(val))) add(val, 70, 'json', { code: code, cover: thumbOf(o), dur: durOf(o), title: titleOf(o) });
      } else if (val && typeof val === 'object') {
        walk(val, code, depth + 1, inherit, slide);
      }
    }
  }
  function scanText(t, src) {
    if (!t || t.length < 20 || t.length > 8000000) return;
    var s = t.replace(/^\s*for\s*\(;;\);/, '');
    var c = s.charAt(0);
    if (c === '{' || c === '[') {
      try { walk(JSON.parse(s), null, 0); }
      catch (e) {
        var lines = s.split('\n');
        for (var i = 0; i < lines.length && i < 400; i++) {
          var l = lines[i].trim();
          if (l.charAt(0) === '{') { try { walk(JSON.parse(l), null, 0); } catch (e2) {} }
        }
      }
    }
    // Raw text may contain BBCode: [url=page]filename.mp4[/url]. Brackets delimit
    // markup here; structured JSON and DOM media URLs are collected separately.
    var re = /https?:(?:\\?\/){2}[^"'\s<>\[\]]+?\.(?:mp4|m3u8|webm|mov|m4v)(?:[?#][^"'\s<>\[\]]*)?/gi, m, n = 0;
    while ((m = re.exec(s)) && n++ < 150) add(m[0], 40, src);
  }
  function meta(p) {
    var m = document.querySelector('meta[property="' + p + '"],meta[name="' + p + '"]');
    return m ? m.getAttribute('content') : null;
  }
  // Videos the page links to (the suggestions under a player, a channel's grid): a link with
  // a thumbnail that looks like a video page or shows a length like "12:34".
  var VIDEO_LINK = /\/watch\b|[?&]v=|\/shorts\/|\/videos?\/|\/reels?\/|\/embed\/|\/clips?\/|\/tv\/|\/p\/[\w-]+|youtu\.be\/|vimeo\.com\/\d+|\/status\/\d+|\/movies?\/|\/episodes?\/|\/play\//i;
  var CLOCK = /(?:^|[^\d:])((?:\d{1,2}:)?\d{1,2}:\d{2})(?![\d:])/;
  var CLOCKS = /(?:\d{1,2}:)?\d{1,2}:\d{2}/g;
  function imgSrc(img) {
    var s = img.currentSrc || img.src || '';
    if (!s || s.indexOf('data:') === 0) {
      s = img.getAttribute('data-src') || img.getAttribute('data-thumb') || img.getAttribute('data-original') ||
        img.getAttribute('data-lazy-src') || '';
    }
    return clean(s);
  }
  function thumbIn(a) {
    var imgs = a.querySelectorAll('img'), i, r, s;
    for (i = 0; i < imgs.length && i < 4; i++) {
      r = imgs[i].getBoundingClientRect();
      s = imgSrc(imgs[i]);
      if (s && r.width >= 60 && r.height >= 34) return { url: s, alt: imgs[i].alt || '' };
    }
    var bg = a.querySelectorAll('[style*="background-image"]');
    for (i = 0; i < bg.length && i < 4; i++) {
      var m = /url\(["']?([^"')]+)["']?\)/.exec(bg[i].getAttribute('style') || '');
      r = bg[i].getBoundingClientRect();
      s = m && clean(m[1]);
      if (s && r.width >= 60 && r.height >= 34) return { url: s, alt: '' };
    }
    return null;
  }
  // The length shown on the link's own card: the link, or a wrapper around it alone.
  function clockIn(el) {
    for (var k = 0; el && k < 3; k++, el = el.parentElement) {
      if (k > 0 && el.querySelectorAll('a[href]').length > 1) break;
      var t = el.innerText || '';
      if (t.length > 600) break;
      var m = CLOCK.exec(t);
      if (m) return secs(m[1]);
    }
    return 0;
  }
  function titleIn(a, alt) {
    var t = a.getAttribute('title') || a.getAttribute('aria-label') || '';
    if (!t) {
      var card = (a.closest && a.closest('article,li,[class*="item"],[class*="card"],[class*="renderer"]')) || a.parentElement;
      var h = card && card.querySelector('h1,h2,h3,h4,[class*="title"],[id*="title"]');
      t = (h && (h.getAttribute('title') || h.innerText)) || alt || a.innerText || '';
    }
    t = t.replace(CLOCKS, ' ').replace(/\s+/g, ' ').trim();
    return t.length > 140 ? t.substring(0, 140) : t;
  }
  ad.links = function () {
    var out = [], seen = {}, here = location.href.split('#')[0];
    var as = document.querySelectorAll('a[href]');
    for (var i = 0; i < as.length && out.length < 60; i++) {
      var a = as[i], href = clean(a.href);
      if (!href) continue;
      href = href.split('#')[0];
      if (href === here || seen[href] || junk(href)) continue;
      var th = thumbIn(a);
      if (isMedia(href)) { add(href, 66, 'link', { cover: th && th.url, title: th ? titleIn(a, th.alt) : null }); continue; }
      if (!th) continue;
      var dur = clockIn(a);
      if (!dur && !VIDEO_LINK.test(href)) continue;
      seen[href] = 1;
      out.push({ url: href, thumb: th.url, dur: dur ? Math.round(dur) : null, title: titleIn(a, th.alt) });
    }
    return out;
  };
  ad.scroll = function () {
    try { window.scrollBy(0, Math.max(600, (window.innerHeight || 800) * 0.9)); } catch (e) {}
  };
  ad.collect = function (whole) {
    try {
      var scripts = document.querySelectorAll('script[type="application/json"],script[type="application/ld+json"],script#__NEXT_DATA__');
      for (var i = 0; i < scripts.length; i++) {
        var sc = scripts[i];
        if (ad.scanned) { if (ad.scanned.has(sc)) continue; ad.scanned.add(sc); }
        var t = sc.textContent;
        if (t && t.length < 8000000) { try { walk(JSON.parse(t), null, 0); } catch (e) { scanText(t, 'script'); } }
      }
      ['og:video:secure_url', 'og:video:url', 'og:video', 'twitter:player:stream'].forEach(function (p) {
        var v = meta(p);
        if (v && isMedia(clean(v))) add(v, 85, 'og');
      });
      var vids = document.querySelectorAll('video,video source');
      for (var j = 0; j < vids.length; j++) {
        var el = vids[j];
        var v = el.tagName === 'VIDEO' ? el : el.parentElement;
        var s = el.currentSrc || el.src || el.getAttribute('src') || el.getAttribute('data-src');
        if (s && s.indexOf('blob:') !== 0) {
          add(s, 78, 'video', {
            w: (v && v.videoWidth) || null, h: (v && v.videoHeight) || null,
            cover: v && v.poster ? clean(v.poster) : null,
            dur: v && isFinite(v.duration) && v.duration > 0 ? Math.round(v.duration) : null
          });
        }
      }
      if (ad.hits.length === 0 && !ad.htmlScanned && document.readyState === 'complete') {
        ad.htmlScanned = true;
        scanText(document.documentElement.innerHTML, 'html');
      }
    } catch (e) {}
    var links = [];
    if (whole) { try { links = ad.links(); } catch (e) {} }
    var hits = ad.hits.slice().sort(function (a, b) { return b.score - a.score; }).slice(0, 150);
    return JSON.stringify({
      links: links,
      title: meta('og:title') || document.title || '',
      thumb: meta('og:image') || meta('twitter:image') || null,
      url: location.href,
      hits: hits,
      imgs: ad.imgs.slice(0, 60)
    });
  };
  ad.kick = function () {
    var vids = document.querySelectorAll('video');
    for (var i = 0; i < vids.length; i++) {
      try { vids[i].muted = true; var p = vids[i].play(); if (p && p.catch) p.catch(function () {}); } catch (e) {}
    }
  };
  try {
    var origFetch = window.fetch;
    if (origFetch) window.fetch = function () {
      var p = origFetch.apply(this, arguments);
      try {
        p.then(function (r) {
          try {
            var ct = (r.headers.get('content-type') || '').toLowerCase();
            if (/video\/|mpegurl|dash\+xml/.test(ct)) { add(r.url, 64, 'net'); return; }
            if (ct !== '' && !/json|javascript|text|html/.test(ct)) return;
            if (+(r.headers.get('content-length') || 0) > 8000000) return;
            r.clone().text().then(function (t) { scanText(t, 'fetch'); }).catch(function () {});
          } catch (e) {}
        }).catch(function () {});
      } catch (e) {}
      return p;
    };
  } catch (e) {}
  try {
    var origSend = XMLHttpRequest.prototype.send;
    XMLHttpRequest.prototype.send = function () {
      var x = this;
      try {
        x.addEventListener('load', function () {
          try {
            var rt = x.responseType;
            if (rt === '' || rt === 'text') scanText(x.responseText, 'xhr');
            else if (rt === 'json' && x.response) walk(x.response, null, 0);
          } catch (e) {}
        });
      } catch (e) {}
      return origSend.apply(this, arguments);
    };
  } catch (e) {}
})();
""".trimIndent()

    val COLLECT_JS = "$CORE_JS\nwindow.__ad.collect();"
    /** Also collects the videos the page links to. */
    val COLLECT_PAGE_JS = "$CORE_JS\nwindow.__ad.collect(true);"
    val KICK_JS = "$CORE_JS\nwindow.__ad.kick(); true;"
    /** Scrolls down a screen, so pages that load their lists lazily show more. */
    val SCROLL_JS = "$CORE_JS\nwindow.__ad.scroll(); true;"

    private val JUNK = Regex("""googlevideo\.com|doubleclick|googlesyndication|googleads|adservice|imasdk|adnxs|moatads|/ads/|[?&](bytestart|byteend|range)=""")
    private val IG_CODE = Regex("""(?:instagram\.com|threads\.(?:net|com))/(?:[^/?#]+/)?(?:p|reel|reels|tv|post)/([A-Za-z0-9_-]+)""")

    fun shortcodeOf(url: String): String? = IG_CODE.find(url)?.groupValues?.get(1)

    /** Media requests seen on the wire (from WebViewClient.shouldInterceptRequest). */
    fun classifyNetworkUrl(url: String, requestHeaders: Map<String, String> = emptyMap()): MediaCandidate? {
        if (!url.startsWith("http")) return null
        val lower = url.lowercase()
        if (JUNK.containsMatchIn(lower)) return null
        val path = lower.substringBefore('#').substringBefore('?')
        return when {
            path.endsWith(".m3u8") -> MediaCandidate(url, if ("master" in path || "playlist" in path) 74 else 70, "hls")
            path.endsWith(".mpd") -> MediaCandidate(url, 55, "dash")
            path.endsWith(".mp4") || path.endsWith(".webm") || path.endsWith(".mov") || path.endsWith(".m4v") ->
                MediaCandidate(url, 62, "net")
            else -> null
        }?.copy(
            referer = browserRequestHeader(requestHeaders, "Referer"),
            origin = browserRequestHeader(requestHeaders, "Origin")
        )
    }

    /**
     * Parses what COLLECT_JS (or COLLECT_PAGE_JS, [wholePage]) returned and merges it with
     * network hits. A whole-page scan keeps every video file instead of only the best guesses.
     */
    fun parse(
        raw: String?,
        network: List<MediaCandidate>,
        fallbackUrl: String,
        userAgent: String,
        wholePage: Boolean = false
    ): PageScan {
        var title = ""
        var thumb: String? = null
        var url = fallbackUrl
        val videos = mutableListOf<MediaCandidate>()
        val images = mutableListOf<MediaCandidate>()
        val links = mutableListOf<PageLink>()
        try {
            val obj = when (val decoded = raw?.let { JSONTokener(it).nextValue() }) {
                is String -> JSONObject(decoded)
                is JSONObject -> decoded
                else -> null
            }
            if (obj != null) {
                title = obj.optString("title")
                thumb = obj.optString("thumb").takeIf { it.startsWith("http") }
                url = obj.optString("url").takeIf { it.startsWith("http") } ?: fallbackUrl
                obj.optJSONArray("hits")?.let { videos += it.toCandidates() }
                obj.optJSONArray("imgs")?.let { images += it.toCandidates() }
                obj.optJSONArray("links")?.let { links += it.toLinks() }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not parse page scan: ${e.message}")
        }
        videos += network
        val (cleanTitle, uploader) = cleanTitle(title, url)
        val postImages = rankImages(url, images)
        var ranked = if (wholePage) rankAll(videos) else rank(url, videos)
        // A photo post: any video found belongs to the other posts the page shows.
        val code = shortcodeOf(url)
        if (!wholePage && code != null && postImages.isNotEmpty() && ranked.none { it.code == code }) ranked = emptyList()
        return PageScan(url, cleanTitle, uploader, thumb, ranked, postImages, userAgent, links)
    }

    private fun JSONArray.toLinks(): List<PageLink> = (0 until length()).mapNotNull { i ->
        val o = optJSONObject(i) ?: return@mapNotNull null
        val url = o.optString("url").takeIf { it.startsWith("http") } ?: return@mapNotNull null
        PageLink(
            url = url,
            thumb = o.optString("thumb").takeIf { it.startsWith("http") },
            duration = o.optInt("dur", 0).coerceAtLeast(0),
            title = o.optString("title").takeIf { it != "null" }.orEmpty().trim()
        )
    }.distinctBy { it.url }.take(40)

    private fun JSONArray.toCandidates(): List<MediaCandidate> = (0 until length()).mapNotNull { i ->
        val h = optJSONObject(i) ?: return@mapNotNull null
        MediaCandidate(
            url = h.optString("url"),
            score = h.optInt("score"),
            source = h.optString("src"),
            width = h.optInt("w", 0),
            height = h.optInt("h", 0),
            code = h.optString("code").takeIf { it.isNotEmpty() && it != "null" },
            quality = h.optString("q").takeIf { it.isNotEmpty() && it != "null" },
            slide = h.optInt("slide", -1),
            cover = h.optString("cover").takeIf { it.startsWith("http") },
            duration = h.optInt("dur", 0).coerceAtLeast(0),
            title = h.optString("title").takeIf { it.isNotBlank() && it != "null" }?.trim(),
        )
    }

    /**
     * Whole-page ranking: every distinct video file, best first. Weak guesses (addresses spotted
     * in raw text) only stay when nothing better was found.
     */
    fun rankAll(all: List<MediaCandidate>): List<MediaCandidate> {
        var list = all.filter { it.url.startsWith("http") }
            .groupBy { it.url }
            .map { (_, same) -> mergeRequestContext(same) }
            .sortedWith(compareByDescending<MediaCandidate> { it.score }.thenByDescending { it.duration }.thenByDescending { it.pixels })
        val strong = list.filter { it.score >= 60 }
        if (strong.isNotEmpty()) list = strong
        return list.take(30)
    }

    // DOM/JSON can rank above the network hit for the same URL. Keep the richer metadata
    // without discarding the headers observed on the actual browser request.
    private fun mergeRequestContext(same: List<MediaCandidate>): MediaCandidate {
        val best = same.maxBy { it.score }
        val context = same.lastOrNull { it.referer.isNotBlank() || it.origin.isNotBlank() }
        return if (context == null) best else best.copy(referer = context.referer, origin = context.origin)
    }

    /** Best candidates first; drops weak guesses when a strong match exists. */
    fun rank(pageUrl: String, all: List<MediaCandidate>): List<MediaCandidate> {
        var list = all.filter { it.url.startsWith("http") }
            .groupBy { it.url }
            .map { (_, same) -> mergeRequestContext(same) }
        val code = shortcodeOf(pageUrl)
        if (code != null) {
            // Instagram pages also carry "more reels" data; keep only this post's media. When none
            // carries the post's code, other posts' media still goes (unlabelled files may be it).
            val matched = list.filter { it.code == code }
            list = matched.ifEmpty { list.filter { it.code == null } }
        }
        // Among equally likely files the longer one wins: an ad or a preview is a short clip.
        list = list.sortedWith(compareByDescending<MediaCandidate> { it.score }.thenByDescending { it.duration }.thenByDescending { it.pixels })
        // A post's video listed twice under two addresses of the same file (Threads does this).
        list = list.distinctBy { c -> if (c.code != null) c.code + "/" + c.url.substringBefore('?').substringAfterLast('/') else c.url }
        val top = list.firstOrNull()?.score ?: return emptyList()
        if (top >= 85) list = list.filter { it.score >= 70 }
        // Every slide of a carousel stays; other guesses are capped.
        return list.filterIndexed { i, c -> c.slide >= 0 || i < 8 }
    }

    private fun rankImages(pageUrl: String, all: List<MediaCandidate>): List<MediaCandidate> {
        val code = shortcodeOf(pageUrl) ?: return emptyList() // only trust images on post pages
        val own = all.filter { it.code == code }
        // One picture per slide (a plain photo post is one "slide" -1): the page lists the same
        // photo at several sizes and addresses, the biggest is kept.
        val slides = if (own.any { it.slide >= 0 }) own.filter { it.slide >= 0 } else own
        return slides.groupBy { it.slide }.map { (_, same) -> same.maxBy { it.pixels } }.take(20)
    }

    /** Returns (title, uploader). */
    fun cleanTitle(raw: String, url: String): Pair<String, String> {
        var t = raw.replace(Regex("[\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069]"), "").replace(Regex("\\s+"), " ").trim()
        var uploader = ""
        // Instagram: `Name on Instagram: "caption..."` (the "on" is localized, e.g. "على" in Arabic).
        Regex("""^(.*?)\s+\S+\s+(Instagram|Threads)\s*:\s*["“](.*)""").find(t)?.let { m ->
            uploader = m.groupValues[1].trim()
            val caption = m.groupValues[3].trimEnd('"', '”').trim()
            t = caption.ifEmpty { uploader }
        }
        t = t.replace(Regex("""\s*[|•·\-–]\s*(Instagram|Facebook|TikTok|X|Twitter|YouTube|Threads|Reddit|Vimeo)\s*$""", RegexOption.IGNORE_CASE), "")
        if (t.length > 90) t = FileNameHelper.takeWhole(t, 90).trimEnd() + "…"
        if (t.isBlank() || t.equals("Instagram", true)) {
            val host = runCatching { Uri.parse(url).host?.removePrefix("www.") }.getOrNull() ?: "video"
            t = shortcodeOf(url)?.let { "$host $it" } ?: host
        }
        return t to uploader
    }

    // ── User agents ──────────────────────────────────────────────────────────

    @Volatile private var chromeMajor: String? = null

    private fun chromeVersion(context: Context): String {
        chromeMajor?.let { return it }
        val v = runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull()
            ?.let { Regex("""Chrome/(\d+)""").find(it)?.groupValues?.get(1) } ?: "131"
        chromeMajor = v
        return v
    }

    fun desktopUserAgent(context: Context) =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/${chromeVersion(context)}.0.0.0 Safari/537.36"

    /** Regular Chrome for Android, without the "; wv" marker some sites block. */
    fun mobileUserAgent(context: Context): String {
        val default = runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull()
            ?: return "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/${chromeVersion(context)}.0.0.0 Mobile Safari/537.36"
        return default.replace("; wv", "").replace(Regex("""Version/\d+(\.\d+)* """), "")
    }

    /**
     * The newer form of the browser's identity (the "Sec-CH-UA" headers) names the engine
     * "Android WebView" next to "Chromium", and some sites' firewalls turn that name away, as
     * others do the "; wv" of the user agent. The name is left out; the rest stays as the
     * engine reports it. It holds when the user agent is changed later (desktop site).
     */
    private fun dropWebViewBrand(settings: WebSettings) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) return
        // Never worth a browser that won't open: an engine that fails here keeps its own identity.
        runCatching {
            withoutWebViewBrand(WebSettingsCompat.getUserAgentMetadata(settings))
                ?.let { WebSettingsCompat.setUserAgentMetadata(settings, it) }
        }
    }

    /** [own] without the brand that says the engine is a WebView; null when that changes nothing. */
    internal fun withoutWebViewBrand(own: UserAgentMetadata): UserAgentMetadata? {
        val brands = own.brandVersionList.filterNot { it.brand.contains("WebView", ignoreCase = true) }
        if (brands.isEmpty() || brands.size == own.brandVersionList.size) return null
        return UserAgentMetadata.Builder(own).setBrandVersionList(brands).build()
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun configure(webView: WebView, userAgent: String) {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            loadWithOverviewMode = true
            useWideViewPort = true
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = userAgent
        }
        dropWebViewBrand(webView.settings)
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(webView, CORE_JS, setOf("*"))
        }
    }

    val documentStartSupported: Boolean
        get() = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)

    /** Cookies the browser engine holds for [url] (anonymous session cookies unless the user signed in). */
    fun cookieHeaderFor(url: String): String? =
        runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()?.takeIf { it.isNotBlank() }
}

/** What was found on a page, in the same shape as yt-dlp's formats (used by the deck and the browser). */
fun PageScan.toFormatInfos(): List<YtDlpEngine.FormatInfo> {
    val several = videos.count { it.score >= 95 } > 1
    // The page's picture (og:image) is only trusted as a cover when the page has one video.
    val pageCover = thumbnail.takeIf { videos.size == 1 }.orEmpty()
    val used = mutableMapOf<String, Int>()
    val videoFormats = videos.mapIndexed { i, c ->
        val short = minOf(c.width, c.height).takeIf { it > 0 } ?: maxOf(c.width, c.height)
        var label = when {
            short > 0 -> "${short}p"
            c.quality != null -> c.quality
            c.isHls -> "Auto"
            else -> "Original"
        }
        if (several && c.score >= 95) label = "Video ${(if (c.slide >= 0) c.slide else i) + 1} · $label"
        val n = (used[label] ?: 0) + 1
        used[label] = n
        if (n > 1) label = "$label ($n)"
        YtDlpEngine.FormatInfo(
            id = "web:$i",
            extension = if (c.isHls || c.isDash) "mp4" else YtDlpFormatParser.videoExtFromUrl(c.url),
            resolution = label,
            filesize = 0L,
            vcodec = "page",
            acodec = "page",
            directUrl = c.url,
            referer = c.referer,
            origin = c.origin,
            userAgent = userAgent,
            slide = if (c.score >= 95) c.slide else -1,
            previewUrl = c.cover ?: pageCover,
            durationSec = c.duration,
            title = c.title.orEmpty()
        )
    }
    val audio = videos.firstOrNull()?.let { first ->
        YtDlpEngine.FormatInfo(
            id = "web:audio",
            extension = "m4a",
            resolution = "Audio",
            filesize = 0L,
            vcodec = "none",
            acodec = "page",
            isAudioOnly = true,
            directUrl = first.url,
            referer = first.referer,
            origin = first.origin,
            userAgent = userAgent
        )
    }
    val imageFormats = images.mapIndexed { i, c ->
        YtDlpEngine.FormatInfo(
            id = "",
            extension = YtDlpFormatParser.imageExtFromUrl(c.url),
            resolution = if (images.size > 1) "Image ${i + 1}/${images.size}" else "Image (photo)",
            filesize = 0L,
            vcodec = "none",
            acodec = "none",
            isImage = true,
            imageUrl = c.url,
            slide = c.slide,
            previewUrl = c.url
        )
    }
    return videoFormats + listOfNotNull(audio) + imageFormats
}

/** Loads a page in an invisible WebView and returns the media it finds. */
class WebVideoExtractor(context: Context) {

    private val appContext = context.applicationContext

    /**
     * [wholePage] keeps every video file and also collects the videos the page links to. The page
     * is scrolled a few screens down first, so lists that load as you scroll show up.
     */
    suspend fun extract(pageUrl: String, desktop: Boolean, timeoutMs: Long = 25_000, wholePage: Boolean = false): PageScan =
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                val ua = if (desktop) MediaSniffer.desktopUserAgent(appContext) else MediaSniffer.mobileUserAgent(appContext)
                val session = HeadlessSession(appContext, pageUrl, ua, timeoutMs, wholePage) { scan ->
                    if (cont.isActive) cont.resume(scan)
                }
                cont.invokeOnCancellation { Handler(Looper.getMainLooper()).post { session.finish(null) } }
                session.start()
            }
        }
}

/** Screens a whole-page scan scrolls down before it reads the page for the last time. */
private const val MAX_SCROLLS = 5

private class HeadlessSession(
    private val context: Context,
    private val pageUrl: String,
    private val userAgent: String,
    private val timeoutMs: Long,
    private val wholePage: Boolean,
    private val onDone: (PageScan) -> Unit,
) {
    private var scrolls = 0
    private val handler = Handler(Looper.getMainLooper())
    private val network = Collections.synchronizedList(mutableListOf<MediaCandidate>())
    private var webView: WebView? = null
    private val startedAt = SystemClock.elapsedRealtime()
    private var pageFinishedAt = 0L
    private var kicked = false
    private var finished = false
    private var lastScan: PageScan? = null

    fun start() {
        val wv = try {
            WebView(context)
        } catch (e: Exception) {
            Log.e("WebVideoExtractor", "WebView unavailable", e)
            finish(null)
            return
        }
        MediaSniffer.configure(wv, userAgent)
        wv.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                MediaSniffer.classifyNetworkUrl(request.url.toString(), request.requestHeaders)?.let { network.add(it) }
                return null
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val scheme = request.url.scheme
                return scheme != "http" && scheme != "https"
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                if (!MediaSniffer.documentStartSupported) view.evaluateJavascript(MediaSniffer.CORE_JS, null)
            }

            override fun onPageFinished(view: WebView, url: String?) {
                if (pageFinishedAt == 0L) pageFinishedAt = SystemClock.elapsedRealtime()
            }
        }
        // Give the page a real viewport; responsive sites don't render their player at 0x0.
        wv.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
        )
        wv.layout(0, 0, 1080, 1920)
        webView = wv
        wv.loadUrl(pageUrl)
        handler.postDelayed(poll, 1200)
    }

    private val poll: Runnable = object : Runnable {
        override fun run() {
            val wv = webView ?: return
            wv.evaluateJavascript(if (wholePage) MediaSniffer.COLLECT_PAGE_JS else MediaSniffer.COLLECT_JS) { raw ->
                if (finished) return@evaluateJavascript
                val snapshot = synchronized(network) { network.toList() }
                val scan = MediaSniffer.parse(raw, snapshot, pageUrl, userAgent, wholePage)
                lastScan = scan
                val now = SystemClock.elapsedRealtime()
                val elapsed = now - startedAt
                val sinceFinish = if (pageFinishedAt > 0) now - pageFinishedAt else 0L
                val best = scan.videos.firstOrNull()?.score ?: 0
                if (wholePage) {
                    // Let the player start, then scroll a few screens so lazy lists load, then stop.
                    when {
                        elapsed > timeoutMs -> finish(scan)
                        pageFinishedAt > 0 && scrolls >= MAX_SCROLLS && sinceFinish > 7000 -> finish(scan)
                        else -> {
                            if (!kicked && pageFinishedAt > 0 && sinceFinish > 1500) {
                                kicked = true
                                wv.evaluateJavascript(MediaSniffer.KICK_JS, null)
                            } else if (kicked && scrolls < MAX_SCROLLS) {
                                scrolls++
                                wv.evaluateJavascript(MediaSniffer.SCROLL_JS, null)
                            }
                            handler.postDelayed(this, 900)
                        }
                    }
                    return@evaluateJavascript
                }
                when {
                    best >= 95 && elapsed > 1500 -> finish(scan)
                    scan.images.isNotEmpty() && pageFinishedAt > 0 && sinceFinish > 2500 -> finish(scan)
                    best >= 60 && pageFinishedAt > 0 && sinceFinish > 3500 -> finish(scan)
                    elapsed > timeoutMs -> finish(scan)
                    else -> {
                        if (!kicked && pageFinishedAt > 0 && sinceFinish > 1500) {
                            kicked = true
                            wv.evaluateJavascript(MediaSniffer.KICK_JS, null)
                        }
                        handler.postDelayed(this, 900)
                    }
                }
            }
        }
    }

    fun finish(scan: PageScan?) {
        if (finished) return
        finished = true
        handler.removeCallbacksAndMessages(null)
        webView?.let {
            it.stopLoading()
            it.destroy()
        }
        webView = null
        onDone(
            scan ?: lastScan ?: PageScan(
                pageUrl, MediaSniffer.cleanTitle("", pageUrl).first, "", null, emptyList(), emptyList(), userAgent
            )
        )
    }
}
