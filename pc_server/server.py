import asyncio
import websockets
import socket
import webbrowser
import threading
from http.server import HTTPServer, SimpleHTTPRequestHandler
import json

# HTML ইন্টারফেস যা পিসির ব্রাউজারে ফোনের স্ক্রিন দেখাবে এবং মাউস ইভেন্ট নেবে
HTML_CONTENT = """
<!DOCTYPE html>
<html>
<head>
    <title>PC to Phone Remote Control</title>
    <style>
        body { background: #121212; color: white; font-family: sans-serif; display: flex; flex-direction: column; align-items: center; justify-content: center; height: 100vh; margin: 0; }
        #status { margin-bottom: 10px; color: #00e676; font-weight: bold; }
        canvas { border: 2px solid #333; border-radius: 12px; box-shadow: 0 0 20px rgba(0,0,0,0.8); max-height: 85vh; cursor: pointer; background: #000; }
        .controls { margin-top: 10px; display: flex; gap: 10px; }
        button { padding: 8px 16px; background: #2979ff; color: white; border: none; border-radius: 6px; cursor: pointer; font-size: 14px; }
        button:hover { background: #1565c0; }
    </style>
</head>
<body>
    <div id="status">ফোনের কানেকশনের জন্য অপেক্ষা করা হচ্ছে...</div>
    <canvas id="phoneScreen" width="360" height="720"></canvas>
    <div class="controls">
        <button onclick="sendGlobalAction('BACK')">Back</button>
        <button onclick="sendGlobalAction('HOME')">Home</button>
        <button onclick="sendGlobalAction('RECENTS')">Recents</button>
    </div>

    <script>
        const canvas = document.getElementById('phoneScreen');
        const ctx = canvas.getContext('2d');
        const statusDiv = document.getElementById('status');
        const ws = new WebSocket('ws://' + window.location.hostname + ':8765');

        let isDragging = false;
        let startX = 0, startY = 0;

        ws.onopen = () => { statusDiv.innerText = 'সার্ভার চালু আছে! ফোন থেকে কানেক্ট করুন...'; };
        
        ws.onmessage = (event) => {
            if (typeof event.data === 'string') {
                if (event.data === 'PHONE_CONNECTED') {
                    statusDiv.innerText = 'ফোন কানেক্ট হয়েছে! মাউস দিয়ে কন্ট্রোল করুন।';
                }
            } else {
                // ফোনের স্ক্রিন ইমেজ রেন্ডার করা
                const blob = new Blob([event.data], { type: 'image/jpeg' });
                const url = URL.createObjectURL(blob);
                const img = new Image();
                img.onload = () => {
                    canvas.width = img.width;
                    canvas.height = img.height;
                    ctx.drawImage(img, 0, 0);
                    URL.revokeObjectURL(url);
                };
                img.src = url;
            }
        };

        function getNormalizedCoords(e) {
            const rect = canvas.getBoundingClientRect();
            const x = (e.clientX - rect.left) / rect.width;
            const y = (e.clientY - rect.top) / rect.height;
            return { x: Math.max(0, Math.min(1, x)), y: Math.max(0, Math.min(1, y)) };
        }

        canvas.addEventListener('mousedown', (e) => {
            isDragging = true;
            const coords = getNormalizedCoords(e);
            startX = coords.x;
            startY = coords.y;
        });

        canvas.addEventListener('mouseup', (e) => {
            if (!isDragging) return;
            isDragging = false;
            const endCoords = getNormalizedCoords(e);
            const dist = Math.hypot(endCoords.x - startX, endCoords.y - startY);
            
            if (dist < 0.02) {
                // সাধারণ ক্লিক (Tap)
                ws.send(JSON.stringify({ type: 'TAP', x: endCoords.x, y: endCoords.y }));
            } else {
                // সোয়াইপ (Swipe)
                ws.send(JSON.stringify({ type: 'SWIPE', x1: startX, y1: startY, x2: endCoords.x, y2: endCoords.y }));
            }
        });

        function sendGlobalAction(action) {
            ws.send(JSON.stringify({ type: 'GLOBAL', action: action }));
        }
    </script>
</body>
</html>
"""

class WebHandler(SimpleHTTPRequestHandler):
    def do_GET(self):
        self.send_response(200)
        self.send_header('Content-type', 'text/html; charset=utf-8')
        self.end_headers()
        self.wfile.write(HTML_CONTENT.encode('utf-8'))
    def log_message(self, format, *args):
        pass

connected_clients = set()

async def ws_handler(websocket):
    connected_clients.add(websocket)
    try:
        async for message in websocket:
            # ফোনের স্ক্রিন বা পিসির কমান্ড একে অপরকে পাঠানো
            for client in connected_clients:
                if client != websocket:
                    await client.send(message)
    except websockets.exceptions.ConnectionClosed:
        pass
    finally:
        connected_clients.remove(websocket)

def get_local_ip():
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        s.connect(('8.8.8.8', 80))
        ip = s.getsockname()[0]
    except Exception:
        ip = '127.0.0.1'
    finally:
        s.close()
    return ip

def start_http():
    server = HTTPServer(('0.0.0.0', 8080), WebHandler)
    server.serve_forever()

async def main():
    ip = get_local_ip()
    print("=========================================")
    print(f"PC Server Started!")
    print(f"আপনার ফোনের অ্যাপে এই IP টি দিন: {ip}")
    print("=========================================")
    
    threading.Thread(target=start_http, daemon=True).start()
    webbrowser.open("http://localhost:8080")
    
    async with websockets.serve(ws_handler, "0.0.0.0", 8765, max_size=10**7):
        await asyncio.Future()

if __name__ == "__main__":
    asyncio.run(main())
