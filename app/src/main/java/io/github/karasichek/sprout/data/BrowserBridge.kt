package io.github.karasichek.sprout.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.webkit.WebView
import io.github.karasichek.sprout.Graph
import io.github.karasichek.sprout.api.OcJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.coroutines.resume

/**
 * The in-app browser the agent can drive. PreviewScreen attaches its WebView while it is on screen;
 * PhoneBridge exposes snapshot/click/type/eval/screenshot over it. Everything runs through
 * evaluateJavascript on the main thread, never addJavascriptInterface, so pages get no bridge.
 */
object BrowserBridge {
    private const val NO_BROWSER = "The app's browser is not open. Use browser_open to open a page (or preview for a local dev server) and try again."

    @Volatile private var web: WebView? = null

    fun attach(w: WebView) { web = w }
    fun detach(w: WebView?) { if (w != null && web === w) web = null }

    suspend fun open(raw: String): String {
        val url = raw.replace("://localhost", "://127.0.0.1").replace("://0.0.0.0", "://127.0.0.1")
        val w = web
        if (w != null) withContext(Dispatchers.Main) { w.loadUrl(url) }
        else Graph.chats.openRequest.value = "route:preview:$url"
        return "Opened in the app's browser."
    }

    suspend fun snapshot(): String {
        browser()
        repeat(40) {
            decode(evalRaw(BrowserScripts.SNAPSHOT))?.takeIf { it.startsWith("{") }?.let { return it }
            delay(250)
        }
        error("The page is still loading. Try again in a moment.")
    }

    suspend fun click(index: Int): String = result(BrowserScripts.click(index), "Clicked element $index.")

    suspend fun type(index: Int, text: String, submit: Boolean): String = result(BrowserScripts.type(index, text, submit), "Typed into element $index.")

    suspend fun evalJs(expression: String): String = decode(evalRaw(BrowserScripts.eval(expression))) ?: "undefined"

    suspend fun back(): String = withContext(Dispatchers.Main) {
        val w = browser()
        if (w.canGoBack()) { w.goBack(); "Went back." } else "No previous page."
    }

    suspend fun reload(): String = withContext(Dispatchers.Main) {
        browser().reload()
        "Reloaded."
    }

    suspend fun screenshot(): ByteArray = withContext(Dispatchers.Main) {
        val w = browser()
        if (w.width <= 0 || w.height <= 0) error("The browser has no visible size yet.")
        val full = Bitmap.createBitmap(w.width, w.height, Bitmap.Config.ARGB_8888)
        w.draw(Canvas(full))
        val scale = minOf(1f, 1280f / maxOf(full.width, full.height))
        val bmp = if (scale < 1f) Bitmap.createScaledBitmap(full, (full.width * scale).toInt().coerceAtLeast(1), (full.height * scale).toInt().coerceAtLeast(1), true) else full
        ByteArrayOutputStream().use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
        }
    }

    private suspend fun result(script: String, ok: String): String {
        val r = decode(evalRaw(script)) ?: error("The page did not answer.")
        return if (r == "OK") ok else error(r)
    }

    private fun browser(): WebView = web ?: error(NO_BROWSER)

    private suspend fun evalRaw(script: String): String? = withContext(Dispatchers.Main) {
        val w = browser()
        suspendCancellableCoroutine { c -> w.evaluateJavascript(script) { r -> if (c.isActive) c.resume(r) } }
    }

    private fun decode(r: String?): String? = when {
        r == null || r == "null" -> null
        r.length >= 2 && r.startsWith("\"") -> runCatching { OcJson.parseToJsonElement(r).jsonPrimitive.content }.getOrNull() ?: r
        else -> r
    }
}

/** Pure JS builders, kept out of WebView so the JVM tests can check the escaping. */
object BrowserScripts {
    fun jsString(s: String): String = buildString(s.length + 2) {
        append('"')
        for (ch in s) when {
            ch == '\\' -> append("\\\\")
            ch == '"' -> append("\\\"")
            ch == '\n' -> append("\\n")
            ch == '\r' -> append("\\r")
            ch == '\t' -> append("\\t")
            ch == '\u2028' -> append("\\u2028")
            ch == '\u2029' -> append("\\u2029")
            ch < ' ' -> append(String.format(Locale.ROOT, "\\u%04x", ch.code))
            else -> append(ch)
        }
        append('"')
    }

    val SNAPSHOT = """
        (() => {
          try {
            const pick = 'a,button,input,textarea,select,[role=button],[role=link],[role=checkbox],[onclick],[contenteditable=true]';
            const els = [], items = [];
            for (const el of document.querySelectorAll(pick)) {
              const r = el.getBoundingClientRect();
              const s = getComputedStyle(el);
              if (s.display === 'none' || s.visibility === 'hidden' || (r.width === 0 && r.height === 0)) continue;
              const i = els.length;
              els.push(el);
              const o = { index: i, tag: el.tagName.toLowerCase(), text: (el.innerText || el.value || el.getAttribute('aria-label') || el.getAttribute('title') || '').trim().replace(/\s+/g, ' ').slice(0, 120) };
              if (el.tagName === 'A' && el.href) o.href = el.href.slice(0, 300);
              if (el.placeholder) o.placeholder = el.placeholder;
              if (el.type && el.tagName !== 'A' && el.tagName !== 'BUTTON') o.type = el.type;
              if (el.disabled) o.disabled = true;
              items.push(o);
              if (els.length >= 150) break;
            }
            window.__oc = els;
            const bodyText = document.body ? String(document.body.innerText || '').trim().replace(/\s+/g, ' ') : '';
            return JSON.stringify({ url: location.href, title: document.title, text: bodyText.slice(0, 4000), elements: items });
          } catch (e) { return JSON.stringify({ error: String(e) }); }
        })()
    """.trimIndent()

    fun click(index: Int) = """
        (() => {
          const el = window.__oc && window.__oc[$index];
          if (!el) return 'Element not found; take a fresh snapshot first.';
          el.scrollIntoView({ block: 'center', inline: 'center' });
          if (el.focus) el.focus();
          el.click();
          return 'OK';
        })()
    """.trimIndent()

    fun type(index: Int, text: String, submit: Boolean): String {
        val enter = if (!submit) "" else """
              for (const t of ['keydown', 'keypress', 'keyup']) el.dispatchEvent(new KeyboardEvent(t, { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true }));
              if (el.form && el.form.requestSubmit) el.form.requestSubmit();
        """.trimEnd()
        return """
            (() => {
              const el = window.__oc && window.__oc[$index];
              if (!el) return 'Element not found; take a fresh snapshot first.';
              el.scrollIntoView({ block: 'center', inline: 'center' });
              if (el.focus) el.focus();
              const v = ${jsString(text)};
              if (el instanceof HTMLInputElement || el instanceof HTMLTextAreaElement) {
                const proto = el instanceof HTMLTextAreaElement ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
                Object.getOwnPropertyDescriptor(proto, 'value').set.call(el, v);
              } else if (el.isContentEditable) {
                el.textContent = v;
              } else {
                try { el.value = v; } catch (e) { return 'Cannot type into this element.'; }
              }
              el.dispatchEvent(new Event('input', { bubbles: true }));
              el.dispatchEvent(new Event('change', { bubbles: true }));
              $enter
              return 'OK';
            })()
        """.trimIndent()
    }

    fun eval(expression: String) = """
        (() => {
          try {
            const v = eval(${jsString(expression)});
            if (v === undefined) return 'undefined';
            return typeof v === 'string' ? v : JSON.stringify(v);
          } catch (e) { return 'Error: ' + (e && e.message ? e.message : String(e)); }
        })()
    """.trimIndent()
}
