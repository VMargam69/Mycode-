package com.example.patchforge.plugins

import java.nio.charset.StandardCharsets
import java.util.Base64

/**
 * Pure-Kotlin generator for the isolated HTTPS Pyodide WebView runner console.
 * Security invariants:
 * - Strictly loads Pyodide from `https://cdn.jsdelivr.net/pyodide/v0.27.4/full/pyodide.js` (never HTTP).
 * - User Python source is Base64-encoded as UTF-8 bytes so `</script>`, quotes, backticks, and Odia text
 *   cannot cause HTML/JS script injection.
 * - Zero raw Unicode emojis, zero arbitrary filesystem JS bridges.
 */
object PythonPyodideRunnerHtml {

    const val PYODIDE_VERSION = "0.27.4"
    const val PYODIDE_INDEX_URL = "https://cdn.jsdelivr.net/pyodide/v$PYODIDE_VERSION/full/"
    const val PYODIDE_SCRIPT_URL = "${PYODIDE_INDEX_URL}pyodide.js"

    /**
     * Escapes text safely for inclusion inside an HTML text node or `<script>` literal.
     */
    fun escapeScriptSafe(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    fun buildRunnerHtml(
        pythonCode: String,
        scriptName: String = "main.py",
        autoRun: Boolean = true,
        lineWrap: Boolean = true
    ): String {
        val codeBase64 = Base64.getEncoder().encodeToString(pythonCode.toByteArray(StandardCharsets.UTF_8))
        val safeName = escapeScriptSafe(scriptName.ifBlank { "main.py" })
        val wrapCss = if (lineWrap) "pre-wrap;word-break:break-word;" else "pre;overflow-x:auto;"

        return """<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0"/>
<title>$safeName</title>
<style>
  :root {
    color-scheme: dark;
    --bg: #0b101b;
    --surface: #121a2b;
    --border: #22304c;
    --text: #e2e8f0;
    --muted: #94a3b8;
    --accent: #38bdf8;
    --ok: #34d399;
    --err: #fb7185;
    --warn: #fbbf24;
  }
  * { box-sizing: border-box; }
  html, body {
    margin: 0; padding: 0; height: 100%;
    background: var(--bg); color: var(--text);
    font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
    font-size: 13px;
  }
  .shell { display: flex; flex-direction: column; height: 100%; }
  .status-bar {
    padding: 8px 12px;
    background: var(--surface);
    border-bottom: 1px solid var(--border);
    display: flex; align-items: center; gap: 10px;
    font-size: 12px;
  }
  .dot {
    width: 8px; height: 8px; border-radius: 99px;
    background: var(--warn); flex-shrink: 0;
  }
  .dot.ready { background: var(--ok); }
  .dot.error { background: var(--err); }
  .progress-track {
    height: 3px; width: 100%; background: var(--surface); overflow: hidden;
  }
  .progress-fill {
    height: 100%; width: 12%; background: linear-gradient(90deg, #3776ab, #38bdf8, #ffd43b);
    transition: width 0.25s ease;
  }
  #output {
    flex: 1; overflow-y: auto; padding: 12px;
    white-space: $wrapCss
    line-height: 1.5;
  }
  .line-out { color: var(--text); }
  .line-err { color: var(--err); }
  .line-sys { color: var(--muted); }
  .line-in  { color: var(--accent); }
  .plot-card {
    margin: 8px 0; padding: 8px;
    background: #ffffff; border-radius: 8px;
    display: inline-block; max-width: 100%;
  }
  .plot-card img { max-width: 100%; height: auto; display: block; border-radius: 4px; }
  .prompt-bar {
    display: flex; align-items: center; gap: 8px;
    padding: 8px 10px;
    background: var(--surface);
    border-top: 1px solid var(--border);
  }
  .prompt-prefix { color: var(--accent); font-weight: 700; flex-shrink: 0; }
  #replInput {
    flex: 1; min-width: 0;
    background: var(--bg); color: var(--text);
    border: 1px solid var(--border); border-radius: 8px;
    padding: 8px 10px; font-family: inherit; font-size: 13px;
    outline: none;
  }
  #replInput:focus { border-color: var(--accent); }
  #sendBtn {
    background: #2563eb; color: #ffffff;
    border: none; border-radius: 8px;
    padding: 8px 14px; font-weight: 600; font-size: 12px;
  }
</style>
</head>
<body>
<div class="shell">
  <div class="status-bar">
    <span id="statusDot" class="dot"></span>
    <span id="statusText">Loading Pyodide runtime over HTTPS...</span>
  </div>
  <div class="progress-track"><div id="progressFill" class="progress-fill"></div></div>
  <div id="output"></div>
  <form id="promptForm" class="prompt-bar" autocomplete="off">
    <span id="promptPrefix" class="prompt-prefix">&gt;&gt;&gt;</span>
    <input id="replInput" type="text" placeholder="Enter Python REPL command or input() value..."/>
    <button id="sendBtn" type="submit">Send</button>
  </form>
</div>

<script src="$PYODIDE_SCRIPT_URL" crossorigin="anonymous"></script>
<script>
(function() {
  const CODE_B64 = "$codeBase64";
  const AUTO_RUN = ${if (autoRun) "true" else "false"};
  const SCRIPT_NAME = "$safeName";

  const outEl = document.getElementById("output");
  const statusDot = document.getElementById("statusDot");
  const statusText = document.getElementById("statusText");
  const progressFill = document.getElementById("progressFill");
  const promptPrefix = document.getElementById("promptPrefix");
  const replInput = document.getElementById("replInput");
  const promptForm = document.getElementById("promptForm");

  let pyodide = null;
  let stopRequested = false;
  let plainOutputLog = [];
  let waitingForInput = null;

  function decodeBase64Utf8(b64) {
    const bin = atob(b64);
    const bytes = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
    return new TextDecoder("utf-8").decode(bytes);
  }

  function appendLine(text, cls) {
    const div = document.createElement("div");
    div.className = cls || "line-out";
    div.textContent = text;
    outEl.appendChild(div);
    plainOutputLog.push(text);
    outEl.scrollTop = outEl.scrollHeight;
  }

  function appendPlot(base64Png) {
    const card = document.createElement("div");
    card.className = "plot-card";
    const img = document.createElement("img");
    img.src = "data:image/png;base64," + base64Png;
    img.alt = "Python plot output";
    card.appendChild(img);
    outEl.appendChild(card);
    plainOutputLog.push("[Inline PNG Plot rendered]");
    outEl.scrollTop = outEl.scrollHeight;
  }

  function setStatus(label, state, pct) {
    statusText.textContent = label;
    statusDot.className = "dot " + (state || "");
    if (typeof pct === "number") progressFill.style.width = pct + "%";
  }

  function requestConsoleInput(promptLabel) {
    return new Promise((resolve) => {
      if (promptLabel) appendLine(String(promptLabel), "line-in");
      promptPrefix.textContent = "in>";
      replInput.placeholder = "Type input() value and tap Send...";
      replInput.focus();
      waitingForInput = resolve;
    });
  }

  window.__codeforgeGetOutput = function() {
    return plainOutputLog.join("\n");
  };

  window.__codeforgeClear = function() {
    outEl.innerHTML = "";
    plainOutputLog = [];
  };

  window.__codeforgeSetWrap = function(enabled) {
    outEl.style.whiteSpace = enabled ? "pre-wrap" : "pre";
    outEl.style.wordBreak = enabled ? "break-word" : "normal";
    outEl.style.overflowX = enabled ? "hidden" : "auto";
  };

  window.__codeforgeStop = function() {
    stopRequested = true;
    if (waitingForInput) {
      const done = waitingForInput;
      waitingForInput = null;
      promptPrefix.textContent = ">>>";
      done("");
    }
    setStatus("Stop requested", "", 100);
    appendLine("[Execution stopped by user]", "line-sys");
  };

  window.__codeforgeRun = async function(customCodeB64) {
    if (!pyodide) {
      appendLine("Pyodide is not ready yet. Check HTTPS internet connection for initial download.", "line-err");
      return;
    }
    stopRequested = false;
    const src = decodeBase64Utf8(customCodeB64 || CODE_B64);
    setStatus("Running " + SCRIPT_NAME + "...", "ready", 100);
    appendLine("--- Running " + SCRIPT_NAME + " ---", "line-sys");
    try {
      await pyodide.loadPackagesFromImports(src);
      if (stopRequested) return;
      const result = await pyodide.runPythonAsync(src);
      if (result !== undefined && result !== null) {
        appendLine(String(result), "line-out");
      }
      setStatus("Ready (REPL active)", "ready", 100);
    } catch (err) {
      appendLine(String(err), "line-err");
      setStatus("Finished with error", "error", 100);
    }
  };

  promptForm.addEventListener("submit", async function(ev) {
    ev.preventDefault();
    const val = replInput.value;
    replInput.value = "";
    if (waitingForInput) {
      appendLine(val, "line-in");
      const done = waitingForInput;
      waitingForInput = null;
      promptPrefix.textContent = ">>>";
      replInput.placeholder = "Enter Python REPL command...";
      done(val);
      return;
    }
    if (!val.trim()) return;
    appendLine(">>> " + val, "line-in");
    if (!pyodide) {
      appendLine("Runtime still loading...", "line-sys");
      return;
    }
    try {
      const res = await pyodide.runPythonAsync(val);
      if (res !== undefined && res !== null) {
        appendLine(String(res), "line-out");
      }
    } catch (err) {
      appendLine(String(err), "line-err");
    }
  });

  async function initPyodide() {
    if (typeof loadPyodide !== "function") {
      setStatus("Offline: cannot reach Pyodide HTTPS CDN", "error", 100);
      appendLine("Could not load Pyodide from $PYODIDE_SCRIPT_URL.", "line-err");
      appendLine("Connect to the internet once to download and cache the Python WASM runtime, or use Alpine Linux terminal offline.", "line-sys");
      return;
    }
    try {
      setStatus("Initializing Python $PYODIDE_VERSION (on-demand)...", "", 40);
      pyodide = await loadPyodide({
        indexURL: "$PYODIDE_INDEX_URL",
        stdout: (msg) => appendLine(String(msg), "line-out"),
        stderr: (msg) => appendLine(String(msg), "line-err")
      });
      setStatus("Installing console & matplotlib hooks...", "", 80);
      window.__cfPlotCallback = (b64) => appendPlot(b64);
      window.__cfInputCallback = (prompt) => requestConsoleInput(prompt);

      await pyodide.runPythonAsync([
        "import builtins, io, base64, sys",
        "try:",
        "    import js",
        "    def _cf_show(*args, **kwargs):",
        "        import matplotlib.pyplot as plt",
        "        buf = io.BytesIO()",
        "        plt.savefig(buf, format='png', bbox_inches='tight')",
        "        buf.seek(0)",
        "        js.__cfPlotCallback(base64.b64encode(buf.read()).decode('ascii'))",
        "        plt.close('all')",
        "    builtins._cf_show = _cf_show",
        "    try:",
        "        import matplotlib",
        "        matplotlib.use('AGG')",
        "        import matplotlib.pyplot as _plt",
        "        _plt.show = _cf_show",
        "    except Exception:",
        "        pass",
        "    def _cf_show_pil(img):",
        "        buf = io.BytesIO()",
        "        img.save(buf, format='PNG')",
        "        js.__cfPlotCallback(base64.b64encode(buf.getvalue()).decode('ascii'))",
        "    builtins.show_image = _cf_show_pil",
        "except Exception:",
        "    pass"
      ].join("\n"));

      appendLine("Pyodide $PYODIDE_VERSION ready. Tip: use `import micropip; await micropip.install('pkg')` for pure-Python packages.", "line-sys");
      setStatus("Ready (Pyodide $PYODIDE_VERSION)", "ready", 100);
      if (AUTO_RUN) {
        await window.__codeforgeRun(CODE_B64);
      }
    } catch (err) {
      setStatus("Pyodide load error", "error", 100);
      appendLine(String(err), "line-err");
    }
  }

  initPyodide();
})();
</script>
</body>
</html>"""
    }
}
