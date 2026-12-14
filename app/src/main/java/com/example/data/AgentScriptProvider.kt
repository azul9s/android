package com.example.data

object AgentScriptProvider {
    val pythonAgentScript: String = """
        # Gereksinim: pip install psutil
        # Çalıştırma: python pc_monitor_agent.py
        import json, platform, socket
        from http.server import BaseHTTPRequestHandler, HTTPServer
        import psutil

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

        class Handler(BaseHTTPRequestHandler):
            def do_GET(self):
                if self.path not in ("/telemetry", "/"):
                    self.send_response(404); self.end_headers(); return
                vm = psutil.virtual_memory()
                payload = {
                    "hostname": socket.gethostname(),
                    "cpu_name": platform.processor() or "CPU",
                    "cpu_temp_c": read_cpu_temp(),
                    "cpu_usage_percent": psutil.cpu_percent(interval=0.1),
                    "ram_used_gb": round(vm.used / (1024**3), 2),
                    "ram_available_gb": round(vm.available / (1024**3), 2),
                    "ram_total_gb": round(vm.total / (1024**3), 2),
                    "ram_percent": round(vm.percent, 1),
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
