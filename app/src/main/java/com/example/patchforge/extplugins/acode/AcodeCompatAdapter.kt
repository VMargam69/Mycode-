package com.example.patchforge.extplugins.acode

import com.example.patchforge.extplugins.ExternalPluginJsonHelpers
import com.example.patchforge.extplugins.SimpleJsonValue
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Stage 14 — Acode JS Plugin Compatibility Adapter (`type = "acode_compat"`).
 *
 * Recognizes standard Acode `.zip` plugin manifests (`plugin.json` containing `"main": "main.js"`
 * without CodeForge's `"type"` field) and executes them inside the exact same hardened,
 * sandboxed `PluginWebToolSheet` WebView (`allowFileAccess = false`, external origins blocked,
 * zero access to `SecureTokenStore` / GitHub PAT / FTP / SFTP credentials).
 */
object AcodeCompatAdapter {

    const val VIRTUAL_HOST_HTML = "__acode_host__.html"
    const val VIRTUAL_SHIM_JS = "__acode_compat_shim__.js"

    val DEFAULT_ACODE_PERMISSIONS: List<String> = listOf(
        "editor.read",
        "editor.write",
        "toast"
    )

    internal fun isAcodeManifestObject(obj: SimpleJsonValue.Obj): Boolean = with(ExternalPluginJsonHelpers) {
        val rawType = obj.str("type").trim()
        val rawMain = obj.str("main").trim()
        val rawEntry = obj.str("entry").trim()
        if (rawType.equals("acode_compat", ignoreCase = true)) {
            return rawMain.isNotEmpty() || rawEntry.isNotEmpty()
        }
        if (rawType.isNotEmpty()) return false
        rawMain.endsWith(".js", ignoreCase = true) || rawMain.endsWith(".mjs", ignoreCase = true)
    }

    internal fun extractEntryPath(obj: SimpleJsonValue.Obj): String = with(ExternalPluginJsonHelpers) {
        obj.str("entry").trim().ifEmpty { obj.str("main").trim() }
    }

    internal fun extractAuthor(obj: SimpleJsonValue.Obj): String = with(ExternalPluginJsonHelpers) {
        val asStr = obj.str("author").trim()
        if (asStr.isNotEmpty()) return asStr
        val authorObj = obj.obj("author")
        if (authorObj != null) {
            val authorName = authorObj.str("name").trim()
            if (authorName.isNotEmpty()) return authorName
        }
        "Acode Community"
    }

    /**
     * Generates the lightweight sandboxed `acode-compat-shim.js` runtime bridge mapping core
     * Acode plugin APIs (`acode.*`, `editorManager.activeFile`, `window.toast`) onto
     * permission-checked `window.PatchForge` methods.
     */
    fun buildAcodeCompatShimJs(pluginId: String): String {
        val escapedId = escapeJsString(pluginId)
        return """
            (function() {
              'use strict';
              const PLUGIN_ID = "$escapedId";
              const initRegistry = Object.create(null);
              const unmountRegistry = Object.create(null);
              const formatters = [];
              const logEl = function() { return document.getElementById('cf-acode-log'); };

              function appendLog(kind, msg) {
                try {
                  const el = logEl();
                  if (!el) return;
                  const line = document.createElement('div');
                  line.className = 'log-line ' + kind;
                  line.textContent = '[' + kind.toUpperCase() + '] ' + String(msg);
                  el.appendChild(line);
                  el.scrollTop = el.scrollHeight;
                } catch (_) {}
              }

              function safeToast(msg) {
                const text = String(msg == null ? '' : msg);
                appendLog('toast', text);
                if (window.PatchForge && typeof window.PatchForge.showToast === 'function') {
                  window.PatchForge.showToast(text);
                }
              }

              window.toast = safeToast;

              const activeFileProxy = {
                get filename() {
                  return (window.PatchForge && window.PatchForge.getActiveFileName)
                    ? String(window.PatchForge.getActiveFileName() || '')
                    : '';
                },
                get name() {
                  return this.filename;
                },
                session: {
                  getValue: function() {
                    return (window.PatchForge && window.PatchForge.getActiveFileContent)
                      ? String(window.PatchForge.getActiveFileContent() || '')
                      : '';
                  },
                  setValue: function(nextValue) {
                    const str = String(nextValue == null ? '' : nextValue);
                    if (window.PatchForge && typeof window.PatchForge.replaceActiveFileContent === 'function') {
                      const ok = window.PatchForge.replaceActiveFileContent(str);
                      appendLog(ok ? 'ok' : 'warn', ok ? 'Updated active file in Sora Editor (Atomic Undo ready).' : 'editor.write permission denied.');
                      return ok;
                    }
                    return false;
                  }
                }
              };

              window.editorManager = {
                activeFile: activeFileProxy,
                editor: {
                  getValue: function() { return activeFileProxy.session.getValue(); },
                  setValue: function(v) { return activeFileProxy.session.setValue(v); }
                }
              };

              window.acode = {
                setPluginInit: function(id, initFn) {
                  const key = String(id || PLUGIN_ID);
                  if (typeof initFn === 'function') {
                    initRegistry[key] = initFn;
                    appendLog('info', 'Registered init hook for ' + key);
                  }
                },
                setPluginUnmount: function(id, unmountFn) {
                  const key = String(id || PLUGIN_ID);
                  if (typeof unmountFn === 'function') {
                    unmountRegistry[key] = unmountFn;
                  }
                },
                registerFormatter: function(id, extensions, formatFn) {
                  if (typeof formatFn !== 'function') return;
                  const normExts = Array.isArray(extensions)
                    ? extensions.map(function(e) { return String(e).replace(/^\./, '').toLowerCase(); })
                    : [String(extensions || '*').replace(/^\./, '').toLowerCase()];
                  formatters.push({
                    id: String(id || PLUGIN_ID),
                    extensions: normExts,
                    format: formatFn
                  });
                  appendLog('ok', 'Registered formatter "' + String(id || PLUGIN_ID) + '" for: ' + normExts.join(', '));
                },
                unregisterFormatter: function(id) {
                  const target = String(id || '');
                  for (let i = formatters.length - 1; i >= 0; i--) {
                    if (formatters[i].id === target) formatters.splice(i, 1);
                  }
                },
                getFormatters: function() {
                  return formatters.slice();
                },
                alert: function(title, message) {
                  const combined = (title ? String(title) + ': ' : '') + String(message == null ? '' : message);
                  appendLog('alert', combined);
                  safeToast(combined);
                },
                confirm: function(title, message) {
                  const promptMsg = (title ? String(title) + '\n' : '') + String(message == null ? '' : message);
                  try { return Promise.resolve(window.confirm(promptMsg)); }
                  catch (_) { return Promise.resolve(false); }
                },
                prompt: function(title, defaultValue) {
                  try { return Promise.resolve(window.prompt(String(title || ''), String(defaultValue || ''))); }
                  catch (_) { return Promise.resolve(null); }
                }
              };

              window.__codeforgeInitAcodePlugin = function() {
                const baseUrl = window.location.origin + '/' + PLUGIN_ID + '/';
                const keys = Object.keys(initRegistry);
                if (keys.length === 0) {
                  appendLog('info', 'Plugin script loaded (no setPluginInit callback registered).');
                  return;
                }
                keys.forEach(function(k) {
                  try {
                    const res = initRegistry[k](baseUrl, document.getElementById('cf-acode-mount'), { cacheFileUrl: baseUrl });
                    if (res && typeof res.then === 'function') {
                      res.catch(function(err) { appendLog('err', 'Async init error: ' + (err && err.message ? err.message : err)); });
                    }
                    appendLog('ok', 'Initialized Acode plugin "' + k + '".');
                  } catch (err) {
                    appendLog('err', 'Init error: ' + (err && err.message ? err.message : err));
                  }
                });
              };

              window.__codeforgeRunAcodeFormatter = function() {
                const fileName = activeFileProxy.filename || '';
                const dotIdx = fileName.lastIndexOf('.');
                const ext = dotIdx >= 0 ? fileName.slice(dotIdx + 1).toLowerCase() : '';
                if (formatters.length === 0) {
                  safeToast('This Acode plugin did not register a formatter.');
                  return false;
                }
                const match = formatters.find(function(f) {
                  return f.extensions.indexOf('*') >= 0 || (ext && f.extensions.indexOf(ext) >= 0);
                }) || formatters[0];
                try {
                  const before = activeFileProxy.session.getValue();
                  const maybeOut = match.format(before, { filename: fileName, ext: ext });
                  if (typeof maybeOut === 'string') {
                    activeFileProxy.session.setValue(maybeOut);
                    safeToast('Formatted ' + (fileName || 'active file') + ' via ' + match.id);
                    return true;
                  }
                  if (maybeOut && typeof maybeOut.then === 'function') {
                    maybeOut.then(function(resolved) {
                      if (typeof resolved === 'string') {
                        activeFileProxy.session.setValue(resolved);
                        safeToast('Formatted ' + (fileName || 'active file') + ' via ' + match.id);
                      }
                    }).catch(function(err) {
                      appendLog('err', 'Formatter error: ' + (err && err.message ? err.message : err));
                    });
                    return true;
                  }
                  appendLog('ok', 'Executed formatter "' + match.id + '".');
                  return true;
                } catch (err) {
                  const msg = 'Formatter failed: ' + (err && err.message ? err.message : err);
                  appendLog('err', msg);
                  safeToast(msg);
                  return false;
                }
              };

              window.addEventListener('beforeunload', function() {
                Object.keys(unmountRegistry).forEach(function(k) {
                  try { unmountRegistry[k](); } catch (_) {}
                });
              });
            })();
        """.trimIndent()
    }

    /**
     * Generates the virtual `__acode_host__.html` runner page served inside the hardened sandboxed WebView.
     */
    fun buildAcodeHostHtml(
        pluginId: String,
        pluginName: String,
        mainEntryRelPath: String,
        autoRunFormatter: Boolean
    ): String {
        val safeName = escapeHtml(pluginName)
        val safeEntry = escapeHtml(mainEntryRelPath.trimStart('/'))
        val autoRunFlag = if (autoRunFormatter) "true" else "false"
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>$safeName</title>
              <style>
                body { margin:0; padding:12px; font-family: system-ui, -apple-system, sans-serif; background:#0B0F17; color:#E2E8F0; }
                .banner { background:#111827; border:1px solid #334155; border-radius:10px; padding:10px 12px; margin-bottom:10px; }
                .badge { display:inline-block; font-size:11px; font-weight:700; color:#FBBF24; background:rgba(251,191,36,0.14); border:1px solid rgba(251,191,36,0.4); border-radius:6px; padding:2px 8px; margin-bottom:6px; }
                .hint { font-size:12px; color:#94A3B8; line-height:1.4; }
                .actions { display:flex; gap:8px; flex-wrap:wrap; margin:10px 0; }
                button { background:#6366F1; color:#fff; border:0; border-radius:8px; padding:8px 12px; font-weight:600; font-size:12.5px; }
                button.sec { background:#1E293B; color:#CBD5E1; border:1px solid #334155; }
                #cf-acode-mount { margin-bottom:10px; }
                #cf-acode-log { background:#06090F; border:1px solid #1E293B; border-radius:8px; padding:8px; font-family:monospace; font-size:11.5px; max-height:240px; overflow-y:auto; }
                .log-line { margin:3px 0; word-break:break-word; }
                .log-line.ok { color:#34D399; }
                .log-line.info { color:#38BDF8; }
                .log-line.toast { color:#A78BFA; }
                .log-line.warn { color:#FBBF24; }
                .log-line.err { color:#FB7185; }
              </style>
            </head>
            <body>
              <div class="banner">
                <div class="badge">Acode Compat (Beta) • Sandboxed</div>
                <div class="hint">Running <b>$safeName</b> (<code>$safeEntry</code>) inside CodeForge's zero-secret WebView sandbox. Supports <code>acode.setPluginInit</code>, <code>acode.registerFormatter</code>, <code>editorManager.activeFile</code>, and <code>toast()</code>.</div>
              </div>
              <div class="actions">
                <button onclick="window.__codeforgeRunAcodeFormatter()">Run Formatter on Active File</button>
                <button class="sec" onclick="window.__codeforgeInitAcodePlugin()">Re-Run Init</button>
              </div>
              <div id="cf-acode-mount"></div>
              <div id="cf-acode-log"></div>
              <script src="./$VIRTUAL_SHIM_JS"></script>
              <script src="./$safeEntry"></script>
              <script>
                window.__codeforgeInitAcodePlugin();
                if ($autoRunFlag) {
                  setTimeout(function() { window.__codeforgeRunAcodeFormatter(); }, 60);
                }
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    /**
     * Generates a ready-to-import offline Acode-format plugin `.zip` (`sample-acode-formatter.zip`)
     * using standard Acode `plugin.json` (`"main": "main.js"`) + `acode.setPluginInit` + `acode.registerFormatter`.
     */
    fun buildSampleAcodeFormatterZipBytes(): ByteArray {
        val manifest = """
            {
              "id": "sample.acode-pretty-formatter",
              "name": "Acode Pretty Formatter (Sample)",
              "main": "main.js",
              "version": "1.0.0",
              "readme": "README.md",
              "icon": "⚡",
              "minVersionCode": 290,
              "description": "Standard Acode-format JS plugin using acode.setPluginInit & acode.registerFormatter (JSON/JS/HTML/XML cleanup preserving Odia UTF-8).",
              "author": {
                "name": "CodeForge Community"
              }
            }
        """.trimIndent()

        val mainJs = """
            (function() {
              const PLUGIN_ID = 'sample.acode-pretty-formatter';

              function formatCode(text, meta) {
                const raw = String(text == null ? '' : text);
                const ext = (meta && meta.ext) ? meta.ext.toLowerCase() : '';
                if (ext === 'json') {
                  try {
                    return JSON.stringify(JSON.parse(raw), null, 2) + '\n';
                  } catch (e) {
                    acode.alert('JSON Parse Error', e.message);
                    return raw;
                  }
                }
                // Safe whitespace cleanup preserving Odia/Indic UTF-8 NFC + ZWJ/ZWNJ
                const lines = raw.replace(/\r\n/g, '\n').split('\n').map(function(line) {
                  return line.replace(/[ \t]+$/g, '');
                });
                return lines.join('\n').replace(/\n{3,}/g, '\n\n').trimEnd() + '\n';
              }

              if (window.acode) {
                acode.setPluginInit(PLUGIN_ID, function() {
                  acode.registerFormatter(
                    PLUGIN_ID,
                    ['json', 'js', 'ts', 'html', 'css', 'xml', 'kt', 'md', '*'],
                    function(content, meta) {
                      const source = typeof content === 'string'
                        ? content
                        : editorManager.activeFile.session.getValue();
                      return formatCode(source, meta);
                    }
                  );
                  toast('Acode Pretty Formatter ready! Tap Run Formatter or Command Palette.');
                });

                acode.setPluginUnmount(PLUGIN_ID, function() {
                  acode.unregisterFormatter(PLUGIN_ID);
                });
              }
            })();
        """.trimIndent()

        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zos ->
            listOf(
                "plugin.json" to manifest,
                "main.js" to mainJs
            ).forEach { (path, content) ->
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }
        }
        return bos.toByteArray()
    }

    private fun escapeJsString(s: String): String = buildString(s.length + 8) {
        for (c in s) {
            when (c) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '<' -> append("\\u003C")
                '>' -> append("\\u003E")
                else -> append(c)
            }
        }
    }

    private fun escapeHtml(s: String): String = buildString(s.length + 8) {
        for (c in s) {
            when (c) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(c)
            }
        }
    }
}
