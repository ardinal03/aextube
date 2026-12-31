package com.aextube.tv.data.lan

import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.security.MessageDigest

data class LanActionResult(
    val success: Boolean,
    val message: String,
    val playlistImported: Boolean = false,
)

/**
 * Ephemeral LAN-only HTTP server powered by NanoHTTPD (~50KB).
 * Strictly bound to the LAN IPv4 address with a per-session random token.
 */
class LanUploadServer(
    hostname: String,
    port: Int,
    val sessionToken: String,
    private val onImportUrl: suspend (type: String, name: String, url: String) -> LanActionResult,
    private val onUploadM3u: suspend (name: String, stream: InputStream) -> LanActionResult,
    private val onUploadEpg: suspend (stream: InputStream) -> LanActionResult,
    private val onActivity: () -> Unit = {},
    tempDir: File? = null,
) : NanoHTTPD(hostname, port) {

    init {
        if (tempDir != null) {
            tempDir.mkdirs()
            setTempFileManagerFactory(ScopedTempFileManagerFactory(tempDir))
        }
    }

    private class ScopedTempFileManagerFactory(private val dir: File) : TempFileManagerFactory {
        override fun create(): TempFileManager = ScopedTempFileManager(dir)
    }

    private class ScopedTempFileManager(private val dir: File) : TempFileManager {
        private val created = ArrayList<TempFile>()

        override fun createTempFile(filenameHint: String?): TempFile {
            dir.mkdirs()
            val tf = DefaultTempFile(dir)
            created.add(tf)
            return tf
        }

        override fun clear() {
            for (tf in created) {
                runCatching { tf.delete() }
            }
            created.clear()
        }
    }

    @Volatile
    var lastActivityEpochMs: Long = System.currentTimeMillis()
        private set

    override fun serve(session: IHTTPSession): Response {
        lastActivityEpochMs = System.currentTimeMillis()
        onActivity()

        if (!isAuthorized(session)) {
            return jsonResponse(Response.Status.FORBIDDEN, false, "Forbidden: invalid or missing session token")
        }

        val uri = session.uri.orEmpty()
        val response = when {
            session.method == Method.GET && (uri == "/" || uri.isEmpty()) -> {
                newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", buildUploadHtml(sessionToken))
            }
            session.method == Method.POST && uri == "/import/url" -> handleImportUrl(session)
            session.method == Method.POST && uri == "/upload/m3u" -> handleFileUpload(session, isEpg = false)
            session.method == Method.POST && uri == "/upload/epg" -> handleFileUpload(session, isEpg = true)
            else -> jsonResponse(Response.Status.NOT_FOUND, false, "Endpoint not found")
        }
        return response.apply {
            addHeader("X-Content-Type-Options", "nosniff")
            addHeader("X-Frame-Options", "DENY")
            addHeader("Cache-Control", "no-store")
        }
    }

    internal fun isAuthorized(session: IHTTPSession): Boolean {
        val queryToken = session.parameters["token"]?.firstOrNull()
        val headerToken = session.headers["x-aextube-token"]
        return constantTimeMatch(queryToken, sessionToken) ||
            constantTimeMatch(headerToken, sessionToken)
    }

    private fun constantTimeMatch(candidate: String?, expected: String): Boolean {
        if (candidate.isNullOrEmpty()) return false
        return MessageDigest.isEqual(
            candidate.toByteArray(Charsets.UTF_8),
            expected.toByteArray(Charsets.UTF_8),
        )
    }

    private fun handleImportUrl(session: IHTTPSession): Response {
        val contentLength = session.headers["content-length"]?.toLongOrNull() ?: -1L
        if (contentLength > MAX_JSON_BYTES) {
            return jsonResponse(Response.Status.BAD_REQUEST, false, "Request payload too large")
        }
        val bodyMap = HashMap<String, String>()
        return try {
            session.parseBody(bodyMap)
            val rawJson = bodyMap["postData"].orEmpty()
            if (rawJson.length > MAX_JSON_BYTES) {
                return jsonResponse(Response.Status.BAD_REQUEST, false, "Request payload too large")
            }
            val json = JSONObject(rawJson)
            val type = json.optString("type", "m3u").lowercase()
            val name = json.optString("name", "").trim()
            val url = json.optString("url", "").trim()

            if (url.isBlank()) {
                return jsonResponse(Response.Status.BAD_REQUEST, false, "URL cannot be empty")
            }
            if (!url.startsWith("http://", ignoreCase = true) &&
                !url.startsWith("https://", ignoreCase = true)
            ) {
                return jsonResponse(Response.Status.BAD_REQUEST, false, "Only http:// and https:// URLs are allowed")
            }

            val result = runBlocking(Dispatchers.IO) { onImportUrl(type, name, url) }
            val status = if (result.success) Response.Status.OK else Response.Status.BAD_REQUEST
            jsonResponse(status, result.success, result.message)
        } catch (e: Exception) {
            jsonResponse(Response.Status.BAD_REQUEST, false, "Invalid request: ${e.message}")
        }
    }

    private fun handleFileUpload(session: IHTTPSession, isEpg: Boolean): Response {
        val maxBytes = if (isEpg) MAX_EPG_BYTES else MAX_M3U_BYTES
        val contentLength = session.headers["content-length"]?.toLongOrNull() ?: -1L
        if (contentLength > maxBytes + 1024L * 1024L) {
            return jsonResponse(
                Response.Status.BAD_REQUEST,
                false,
                "File exceeds max size limit (${maxBytes / (1024 * 1024)} MB)",
            )
        }
        val files = HashMap<String, String>()
        return try {
            session.parseBody(files)
            val tempPath = files["file"]
                ?: return jsonResponse(Response.Status.BAD_REQUEST, false, "Missing 'file' upload field")

            val tempFile = File(tempPath)
            try {
                if (!tempFile.exists() || tempFile.length() == 0L) {
                    return jsonResponse(Response.Status.BAD_REQUEST, false, "Uploaded file is empty")
                }

                if (tempFile.length() > maxBytes) {
                    return jsonResponse(
                        Response.Status.BAD_REQUEST,
                        false,
                        "File exceeds max size limit (${maxBytes / (1024 * 1024)} MB)",
                    )
                }

                val originalName = session.parameters["name"]?.firstOrNull()?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: session.parameters["file"]?.firstOrNull()?.substringAfterLast('/')
                    ?: "Uploaded Playlist"

                val result = runBlocking(Dispatchers.IO) {
                    FileInputStream(tempFile).use { stream ->
                        if (isEpg) onUploadEpg(stream) else onUploadM3u(originalName, stream)
                    }
                }
                val status = if (result.success) Response.Status.OK else Response.Status.BAD_REQUEST
                jsonResponse(status, result.success, result.message)
            } finally {
                runCatching { tempFile.delete() }
            }
        } catch (e: Exception) {
            jsonResponse(Response.Status.INTERNAL_ERROR, false, "Upload failed: ${e.message}")
        }
    }

    private fun jsonResponse(status: Response.Status, ok: Boolean, message: String): Response {
        val payload = JSONObject()
            .put("ok", ok)
            .put("message", message)
            .toString()
        return newFixedLengthResponse(status, "application/json; charset=utf-8", payload)
    }

    companion object {
        private const val MAX_JSON_BYTES = 64L * 1024L
        private const val MAX_M3U_BYTES = 50L * 1024L * 1024L
        private const val MAX_EPG_BYTES = 50L * 1024L * 1024L

        fun buildUploadHtml(token: String): String = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width,initial-scale=1" />
<title>AEXTube — LAN Upload</title>
<style>
  body{font-family:Ubuntu,system-ui,-apple-system,sans-serif;background:#0d1017;color:#f3f5f9;margin:0;padding:18px}
  .wrap{max-width:480px;margin:0 auto}
  h1{font-size:22px;color:#82b6ff;margin:0 0 6px;letter-spacing:-0.02em}
  p.sub{color:#9aa5b8;font-size:14px;margin:0 0 18px}
  .card{background:linear-gradient(145deg,#1d2433,#151a24);border:1px solid #283142;border-radius:16px;padding:16px;margin-bottom:14px}
  h2{font-size:16px;margin:0 0 10px;color:#f3f5f9}
  label{display:block;font-size:13px;color:#9aa5b8;margin:8px 0 4px}
  input,select,button{width:100%;box-sizing:border-box;border-radius:12px;font-size:15px;padding:11px 12px}
  input,select{background:#0d1017;border:1px solid #283142;color:#f3f5f9;margin-bottom:8px}
  button{background:linear-gradient(135deg,#38bdf8,#4f8cff);border:none;color:#ffffff;font-weight:600;cursor:pointer;margin-top:4px}
  button:disabled{opacity:.5}
  .status{margin-top:12px;padding:12px;border-radius:12px;font-size:14px;display:none}
  .ok{background:rgba(16,185,129,0.16);border:1px solid rgba(16,185,129,0.35);color:#a7f3d0;display:block}
  .err{background:#3b1519;border:1px solid rgba(239,68,68,0.4);color:#fca5a5;display:block}
</style>
</head>
<body>
<div class="wrap">
  <h1>AEXTube LAN Companion</h1>
  <p class="sub">Send an M3U playlist or XMLTV EPG directly to your TV over local Wi-Fi.</p>
  <div id="status" class="status"></div>

  <div class="card">
    <h2>1. Push M3U or EPG URL</h2>
    <label>Type</label>
    <select id="urlType">
      <option value="m3u">M3U / M3U8 Playlist URL</option>
      <option value="epg">XMLTV EPG URL (.xml / .xml.gz)</option>
      <option value="hub">Playlist Hub Catalog JSON URL</option>
    </select>
    <label>Playlist Name (optional)</label>
    <input id="urlName" type="text" placeholder="e.g. Living Room TV" />
    <label>URL</label>
    <input id="urlValue" type="url" placeholder="https://example.com/playlist.m3u8" />
    <button id="btnUrl" onclick="sendUrl()">Send URL to TV</button>
  </div>

  <div class="card">
    <h2>2. Upload Local M3U / M3U8 File</h2>
    <label>Playlist Name (optional)</label>
    <input id="m3uName" type="text" placeholder="e.g. My Custom M3U" />
    <input id="m3uFile" type="file" accept=".m3u,.m3u8,text/plain,*/*" />
    <button id="btnM3u" onclick="uploadFile('m3u')">Upload Playlist to TV</button>
  </div>

  <div class="card">
    <h2>3. Upload XMLTV EPG File (.xml / .xml.gz)</h2>
    <input id="epgFile" type="file" accept=".xml,.gz,application/gzip,text/xml,*/*" />
    <button id="btnEpg" onclick="uploadFile('epg')">Upload EPG to TV</button>
  </div>
</div>
<script>
const TOKEN = "$token";
function showStatus(ok, msg){
  const el = document.getElementById('status');
  el.className = 'status ' + (ok ? 'ok' : 'err');
  el.textContent = msg;
}
async function sendUrl(){
  const type = document.getElementById('urlType').value;
  const name = document.getElementById('urlName').value;
  const url = document.getElementById('urlValue').value.trim();
  if(!url){ showStatus(false,'Please paste a valid URL first.'); return; }
  const btn = document.getElementById('btnUrl');
  btn.disabled = true; showStatus(true,'Sending URL to TV...');
  try {
    const res = await fetch('/import/url?token=' + encodeURIComponent(TOKEN), {
      method: 'POST',
      headers: {'Content-Type':'application/json','X-AEXTube-Token':TOKEN},
      body: JSON.stringify({type, name, url})
    });
    const data = await res.json();
    showStatus(data.ok, data.message);
  } catch(e){ showStatus(false,'Connection error: ' + e.message); }
  btn.disabled = false;
}
async function uploadFile(kind){
  const fileEl = document.getElementById(kind === 'm3u' ? 'm3uFile' : 'epgFile');
  const btn = document.getElementById(kind === 'm3u' ? 'btnM3u' : 'btnEpg');
  if(!fileEl.files.length){ showStatus(false,'Please select a file first.'); return; }
  const fd = new FormData();
  fd.append('file', fileEl.files[0]);
  if(kind === 'm3u'){
    const nm = document.getElementById('m3uName').value.trim();
    if(nm) fd.append('name', nm);
  }
  btn.disabled = true; showStatus(true,'Uploading to TV...');
  try {
    const res = await fetch('/upload/' + kind + '?token=' + encodeURIComponent(TOKEN), {
      method: 'POST',
      headers: {'X-AEXTube-Token':TOKEN},
      body: fd
    });
    const data = await res.json();
    showStatus(data.ok, data.message);
  } catch(e){ showStatus(false,'Upload error: ' + e.message); }
  btn.disabled = false;
}
</script>
</body>
</html>
        """.trimIndent()
    }
}
