"""Run against loopback-only services, independent of Jenkins."""
import importlib.util
import threading
import unittest
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from unittest.mock import patch

spec = importlib.util.spec_from_file_location("probe", Path("resources/toolkit/probe.py"))
probe = importlib.util.module_from_spec(spec)
spec.loader.exec_module(probe)

class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        status = {"/ready": 204, "/starting": 503, "/redirect": 302}[self.path]
        self.send_response(status)
        if status == 302:
            self.send_header("Location", "/ready")
        self.end_headers()

    def log_message(self, fmt, *args):
        pass

class Readiness(unittest.TestCase):
    def setUp(self):
        self.server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        self.port = self.server.server_address[1]
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()
        self.addCleanup(self.server.server_close)
        self.addCleanup(self.thread.join)
        self.addCleanup(self.server.shutdown)

    def main_with(self, *targets):
        with patch.dict("os.environ", {"TOOLKIT_READINESS_TARGETS":"\n".join(targets)}):
            return probe.main()

    def test_real_http_and_tcp(self):
        self.assertEqual(self.main_with(f"http://127.0.0.1:{self.port}/ready",
                                         f"tcp://127.0.0.1:{self.port}"), 0)

    def test_non_ready_and_redirect(self):
        for path in ("starting", "redirect"):
            with self.subTest(path=path):
                self.assertEqual(self.main_with(f"http://127.0.0.1:{self.port}/{path}"), 1)

    def test_invalid_is_not_retriable(self):
        self.assertEqual(self.main_with("tcp://127.0.0.1/not-a-port"), 2)
        self.assertEqual(self.main_with(), 2)

if __name__ == "__main__":
    unittest.main()
