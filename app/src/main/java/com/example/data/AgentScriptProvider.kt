package com.example.data

object AgentScriptProvider {
    val pythonAgentScript: String = """
        # Gereksinim: pip install psutil
        # Çalıştırma: python pc_monitor_agent.py
        import json, platform, socket, time
        from http.server import BaseHTTPRequestHandler, HTTPServer
        import psutil

        _last_io = psutil.disk_io_counters()
        _last_t = time.time()

        def read_cpu_temp():
            try:
                temps = psutil.sensors_temperatures()
                for key in ("coretemp", "k10temp", "zenpower", "cpu_thermal", "acpitz"):
                    if key in temps and temps[key]:
                        return round(temps[key][0].current, 1)
                for entries in temps.values():
                    if entries:
                        return round(entries[0].current, 1)
            except Exception:
                pass
            return None

        def read_disk_rates():
            global _last_io, _last_t
            now = time.time()
            cur = psutil.disk_io_counters()
            dt = max(now - _last_t, 0.1)
            r_mbps = max(0.0, (cur.read_bytes - _last_io.read_bytes) / dt / (1024**2))
            w_mbps = max(0.0, (cur.write_bytes - _last_io.write_bytes) / dt / (1024**2))
            _last_io, _last_t = cur, now
            return round(r_mbps, 2), round(w_mbps, 2)

        class Handler(BaseHTTPRequestHandler):
            def do_GET(self):
                if self.path not in ("/telemetry", "/"):
                    self.send_response(404); self.end_headers(); return
                vm = psutil.virtual_memory()
                du = psutil.disk_usage("/")
                r_mbps, w_mbps = read_disk_rates()
                payload = {
                    "hostname": socket.gethostname(),
                    "cpu_name": platform.processor() or "CPU",
                    "cpu_temp_c": read_cpu_temp(),
                    "cpu_usage_percent": psutil.cpu_percent(interval=0.1),
                    "ram_used_gb": round(vm.used / (1024**3), 2),
                    "ram_available_gb": round(vm.available / (1024**3), 2),
                    "ram_total_gb": round(vm.total / (1024**3), 2),
                    "ram_percent": round(vm.percent, 1),
                    "disk_total_gb": round(du.total / (1024**3), 1),
                    "disk_read_mbps": r_mbps,
                    "disk_write_mbps": w_mbps,
                }
                body = json.dumps(payload).encode("utf-8")
                self.send_response(200)
                self.send_header("Content-Type", "application/json")
                self.send_header("Content-Length", str(len(body)))
                self.end_headers()
                self.wfile.write(body)
            def log_message(self, *args): pass

        print("PC Monitor Ajanı 0.0.0.0:8765/telemetry adresinde yayında...")
        HTTPServer(("0.0.0.0", 8765), Handler).serve_forever()
    """.trimIndent()
}
