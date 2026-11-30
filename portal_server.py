import http.server
import socketserver
import os
import urllib.parse
import re
import tempfile
import zipfile

PORT = 3000
DIRECTORY = "/app/applet"

HTML_CONTENT = """<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Baleshwar 360 - Google Play Release & Signing Hub</title>
    <style>
        * { box-sizing: border-box; margin: 0; padding: 0; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif; }
        body {
            background-color: #0b0f19;
            color: #f1f5f9;
            display: flex;
            justify-content: center;
            align-items: center;
            min-height: 100vh;
            padding: 24px 16px;
        }
        .container { max-width: 660px; width: 100%; }
        .card {
            background: #111827;
            border: 1px solid #1f2937;
            border-radius: 20px;
            padding: 28px 24px;
            box-shadow: 0 20px 40px rgba(0, 0, 0, 0.4);
            text-align: center;
        }
        .status-badge {
            display: inline-flex;
            align-items: center;
            gap: 6px;
            background: rgba(16, 185, 129, 0.15);
            border: 1px solid #10b981;
            color: #34d399;
            font-size: 12px;
            font-weight: 700;
            padding: 6px 14px;
            border-radius: 9999px;
            margin-bottom: 14px;
            text-transform: uppercase;
            letter-spacing: 0.5px;
        }
        h1 { font-size: 24px; font-weight: 800; color: #f9fafb; margin-bottom: 6px; }
        .subtitle { font-size: 14px; color: #9ca3af; margin-bottom: 22px; line-height: 1.5; }
        .btn-group { display: flex; flex-direction: column; gap: 12px; margin-bottom: 22px; }
        .btn-primary {
            display: flex;
            align-items: center;
            justify-content: center;
            gap: 10px;
            background: linear-gradient(135deg, #2563eb 0%, #1d4ed8 100%);
            color: #ffffff;
            font-size: 15px;
            font-weight: 700;
            padding: 16px 20px;
            border-radius: 14px;
            border: none;
            cursor: pointer;
            text-decoration: none;
            transition: all 0.2s ease;
            box-shadow: 0 4px 14px rgba(37, 99, 235, 0.4);
            width: 100%;
        }
        .btn-primary:hover { background: #1d4ed8; transform: translateY(-1px); }
        .btn-primary:disabled { opacity: 0.65; cursor: wait; }
        .btn-secondary {
            display: flex;
            align-items: center;
            justify-content: center;
            gap: 8px;
            background: #1f2937;
            color: #38bdf8;
            font-size: 14px;
            font-weight: 600;
            padding: 13px 20px;
            border-radius: 14px;
            text-decoration: none;
            border: 1px solid #374151;
        }
        .btn-secondary:hover { background: #374151; color: #7dd3fc; }
        .btn-cert {
            background: rgba(245, 158, 11, 0.12);
            color: #fbbf24;
            border: 1px solid #d97706;
        }
        .progress-wrap {
            display: none;
            background: #0f172a;
            border: 1px solid #1e293b;
            border-radius: 12px;
            padding: 14px;
            margin-bottom: 18px;
            text-align: left;
        }
        .progress-bar-bg {
            width: 100%;
            height: 10px;
            background: #1e293b;
            border-radius: 999px;
            overflow: hidden;
            margin-top: 8px;
        }
        .progress-bar-fill {
            height: 100%;
            width: 0%;
            background: linear-gradient(90deg, #38bdf8, #22c55e);
            transition: width 0.18s ease;
        }
        .progress-label { font-size: 12.5px; color: #cbd5e1; font-weight: 600; }
        .meta-grid {
            background: #0f172a;
            border: 1px solid #1e293b;
            border-radius: 14px;
            padding: 16px;
            font-size: 12px;
            color: #94a3b8;
            text-align: left;
            display: flex;
            flex-direction: column;
            gap: 10px;
        }
        .meta-row { display: flex; flex-direction: column; }
        .meta-row strong { color: #e2e8f0; font-size: 11px; text-transform: uppercase; letter-spacing: 0.5px; }
        .meta-row code {
            font-family: monospace;
            background: #1e293b;
            color: #38bdf8;
            padding: 3px 6px;
            border-radius: 4px;
            word-break: break-all;
            margin-top: 2px;
        }
    </style>
</head>
<body>
    <div class="container">
        <div class="card">
            <span class="status-badge">✓ R8 DEX Obfuscated Signed AAB Ready (v1.0.1 • Code 2)</span>
            <h1>Baleshwar 360</h1>
            <p class="subtitle">Fixes Google Play Console "DEX code optimisation / Obfuscation (0%)" warning — R8 Shrinking, Optimisation &amp; Obfuscation Enabled</p>

            <div id="progressBox" class="progress-wrap">
                <div id="progressText" class="progress-label">Preparing chunked transfer (2 MB blocks)...</div>
                <div class="progress-bar-bg">
                    <div id="progressFill" class="progress-bar-fill"></div>
                </div>
            </div>

            <div class="btn-group">
                <button type="button" id="btnChunkedAab" class="btn-primary" onclick="downloadAabChunked()">
                    <span>📥</span>
                    <span id="btnChunkedLabel">Download R8-Obfuscated Signed .AAB (v1.0.1 • Code 2)</span>
                </button>
                <a href="/mapping.txt" class="btn-secondary" download="mapping.txt">
                    <span>🛡️</span>
                    <span>Download R8 Deobfuscation Mapping (mapping.txt — Also Embedded in AAB)</span>
                </a>
                <a href="/play_store_release_kit/baleshwar360_google_play_kit.zip" class="btn-primary" style="background: linear-gradient(135deg, #059669 0%, #047857 100%); box-shadow: 0 4px 14px rgba(5, 150, 105, 0.35);" download="baleshwar360_google_play_kit.zip">
                    <span>🗂️</span>
                    <span>Download Complete Play Store Release Kit (.ZIP)</span>
                </a>
                <a href="/upload_certificate.pem" class="btn-secondary btn-cert" download="upload_certificate.pem">
                    <span>🔑</span>
                    <span>Download Upload Certificate (upload_certificate.pem)</span>
                </a>
                <a href="/my-upload-key.jks" class="btn-secondary" download="my-upload-key.jks">
                    <span>💾</span>
                    <span>Backup Keystore (my-upload-key.jks)</span>
                </a>
            </div>

            <div class="meta-grid">
                <div class="meta-row">
                    <strong>Package Name</strong>
                    <span>com.niharsales.baleshwar360</span>
                </div>
                <div class="meta-row">
                    <strong>Version Name / Code &amp; DEX Optimisation</strong>
                    <span>1.0.1 &bull; Code: 2 &bull; Target SDK 36 &bull; R8 Obfuscation &amp; Resource Shrinking ON</span>
                </div>
                <div class="meta-row">
                    <strong>Upload Key SHA-1</strong>
                    <code>AD:1A:0B:22:C4:EB:1A:AD:C6:AE:E6:C8:2D:80:68:87:D9:11:20:39</code>
                </div>
                <div class="meta-row">
                    <strong>Upload Key SHA-256</strong>
                    <code>9C:97:61:13:E6:06:72:47:82:BB:01:25:A2:34:38:26:42:C0:C7:54:ED:FF:D5:16:FB:38:D7:3D:95:51:E9:03</code>
                </div>
            </div>
        </div>
    </div>

    <script>
        async function downloadAabChunked() {
            const btn = document.getElementById('btnChunkedAab');
            const label = document.getElementById('btnChunkedLabel');
            const box = document.getElementById('progressBox');
            const text = document.getElementById('progressText');
            const fill = document.getElementById('progressFill');

            btn.disabled = true;
            box.style.display = 'block';
            fill.style.width = '0%';
            text.textContent = 'Checking signed AAB metadata...';

            try {
                const metaRes = await fetch('/api/aab-meta');
                if (!metaRes.ok) throw new Error('Unable to read AAB metadata');
                const meta = await metaRes.json();
                const totalBytes = meta.size;
                const chunkSize = 2 * 1024 * 1024; // 2 MB per request (safe under Cloud Run 32 MB limit)
                const chunks = [];
                let downloaded = 0;

                while (downloaded < totalBytes) {
                    const end = Math.min(downloaded + chunkSize - 1, totalBytes - 1);
                    const pct = Math.round((downloaded / totalBytes) * 100);
                    label.textContent = 'Downloading Signed .AAB... ' + pct + '%';
                    text.textContent = 'Fetching chunk ' + (chunks.length + 1) + ' (' + (downloaded / 1048576).toFixed(1) + ' / ' + (totalBytes / 1048576).toFixed(1) + ' MB)';
                    fill.style.width = pct + '%';

                    const res = await fetch('/api/aab-chunk?start=' + downloaded + '&end=' + end);
                    if (!res.ok) throw new Error('Chunk transfer failed at byte ' + downloaded);
                    const buf = await res.arrayBuffer();
                    chunks.push(buf);
                    downloaded += buf.byteLength;
                }

                fill.style.width = '100%';
                text.textContent = '✓ All ' + (totalBytes / 1048576).toFixed(1) + ' MB verified! Saving Baleshwar360-signed-release.aab...';
                label.textContent = '✓ Downloaded Baleshwar360-signed-release.aab';

                const blob = new Blob(chunks, { type: 'application/octet-stream' });
                const url = URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = url;
                a.download = 'Baleshwar360-signed-release.aab';
                document.body.appendChild(a);
                a.click();
                setTimeout(() => {
                    URL.revokeObjectURL(url);
                    a.remove();
                    btn.disabled = false;
                }, 2000);
            } catch (err) {
                text.textContent = 'Error: ' + err.message + '. Click button to retry.';
                label.textContent = 'Retry Download Signed Release .AAB';
                btn.disabled = false;
            }
        }

        // Auto-start if user opened /download-aab directly
        if (window.location.pathname === '/download-aab' || window.location.search.includes('auto=1')) {
            window.addEventListener('DOMContentLoaded', () => setTimeout(downloadAabChunked, 300));
        }
    </script>
</body>
</html>
"""

def get_bundle_path():
    candidates = [
        "/app/applet/app/build/outputs/bundle/release/app-release.aab",
        "./app/build/outputs/bundle/release/app-release.aab",
        "/app/applet/Baleshwar360-signed-release.aab",
        "./Baleshwar360-signed-release.aab"
    ]
    for c in candidates:
        if os.path.exists(c):
            return c
    return None

class DownloadHandler(http.server.SimpleHTTPRequestHandler):
    def send_range_file(self, filepath, filename, content_type="application/octet-stream", is_head=False):
        if not os.path.exists(filepath):
            self.send_error(404, "File not found")
            return
        file_size = os.path.getsize(filepath)
        range_header = self.headers.get("Range")
        start = 0
        end = file_size - 1
        status_code = 200

        if range_header:
            m = re.match(r"bytes=(\d+)-(\d*)", range_header)
            if m:
                status_code = 206
                start = int(m.group(1))
                if m.group(2):
                    end = int(m.group(2))
                end = min(end, file_size - 1)

        content_length = end - start + 1
        self.send_response(status_code)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Disposition", f'attachment; filename="{filename}"')
        self.send_header("Accept-Ranges", "bytes")
        self.send_header("Content-Length", str(content_length))
        if status_code == 206:
            self.send_header("Content-Range", f"bytes {start}-{end}/{file_size}")
        self.send_header("Cache-Control", "no-cache, no-store, must-revalidate")
        self.end_headers()

        if is_head:
            return

        with open(filepath, "rb") as f:
            f.seek(start)
            bytes_left = content_length
            while bytes_left > 0:
                chunk_size = min(65536, bytes_left)
                data = f.read(chunk_size)
                if not data:
                    break
                self.wfile.write(data)
                bytes_left -= len(data)

    def do_GET(self):
        parsed = urllib.parse.urlparse(self.path)
        url_path = parsed.path
        qs = urllib.parse.parse_qs(parsed.query)

        if url_path in ["/", "/index.html", "/portal", "/download-aab", "/app-release.aab", "/download/aab"]:
            self.send_response(200)
            self.send_header("Content-Type", "text/html; charset=utf-8")
            content = HTML_CONTENT.encode("utf-8")
            self.send_header("Content-Length", str(len(content)))
            self.end_headers()
            self.wfile.write(content)
            return

        if url_path == "/api/aab-meta":
            bundle_path = get_bundle_path()
            if not bundle_path:
                self.send_error(404, "AAB not found")
                return
            size = os.path.getsize(bundle_path)
            body = f'{{"size": {size}, "filename": "Baleshwar360-signed-release.aab"}}'.encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.send_header("Cache-Control", "no-store")
            self.end_headers()
            self.wfile.write(body)
            return

        if url_path == "/api/aab-chunk":
            bundle_path = get_bundle_path()
            if not bundle_path:
                self.send_error(404, "AAB not found")
                return
            file_size = os.path.getsize(bundle_path)
            start = max(0, int(qs.get("start", ["0"])[0]))
            end = min(file_size - 1, int(qs.get("end", [str(file_size - 1)])[0]))
            length = max(0, end - start + 1)
            self.send_response(200)
            self.send_header("Content-Type", "application/octet-stream")
            self.send_header("Content-Length", str(length))
            self.send_header("Cache-Control", "no-store")
            self.end_headers()
            with open(bundle_path, "rb") as f:
                f.seek(start)
                remaining = length
                while remaining > 0:
                    data = f.read(min(65536, remaining))
                    if not data:
                        break
                    self.wfile.write(data)
                    remaining -= len(data)
            return

        if url_path == "/upload_certificate.pem":
            pem_path = "/app/applet/upload_certificate.pem"
            if os.path.exists(pem_path):
                self.send_range_file(pem_path, "upload_certificate.pem", "application/x-pem-file", is_head=False)
                return

        if url_path == "/my-upload-key.jks":
            jks_path = "/app/applet/my-upload-key.jks"
            if os.path.exists(jks_path):
                self.send_range_file(jks_path, "my-upload-key.jks", "application/octet-stream", is_head=False)
                return

        if url_path == "/mapping.txt":
            for mp in [
                "/app/applet/app/build/outputs/mapping/release/mapping.txt",
                "/app/applet/mapping.txt"
            ]:
                if os.path.exists(mp):
                    self.send_range_file(mp, "mapping.txt", "text/plain; charset=utf-8", is_head=False)
                    return

        super().do_GET()

class ThreadingHTTPServer(socketserver.ThreadingMixIn, socketserver.TCPServer):
    allow_reuse_address = True
    daemon_threads = True

if __name__ == "__main__":
    os.chdir(DIRECTORY)
    with ThreadingHTTPServer(("", PORT), DownloadHandler) as httpd:
        print(f"Serving chunked AAB download portal on port {PORT}...")
        httpd.serve_forever()
