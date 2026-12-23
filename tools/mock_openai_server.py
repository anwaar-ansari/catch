#!/usr/bin/env python3
"""Tiny OpenAI-compatible mock for local Catch development.

Run from the repo root:
    python tools/mock_openai_server.py

Then, in an Android emulator debug build, Settings -> Smart assistant:
    Base URL: http://10.0.2.2:8765/v1
    API key:  test-key
    Tidy-up model: mock-chat
    Transcription model: mock-whisper

It responds to POST /v1/chat/completions and POST /v1/audio/transcriptions.
No real AI is involved; it always returns the same tidy-up and task suggestions.
"""
from __future__ import annotations

import json
import sys
from datetime import date, timedelta
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

HOST = "127.0.0.1"
PORT = 8765


def tomorrow() -> str:
    return (date.today() + timedelta(days=1)).isoformat()


class Handler(BaseHTTPRequestHandler):
    server_version = "CatchMockAI/1.0"

    def log_message(self, fmt: str, *args) -> None:  # keep the console readable
        sys.stdout.write("[mock-ai] " + (fmt % args) + "\n")
        sys.stdout.flush()

    def _send(self, code: int, payload: dict) -> None:
        body = json.dumps(payload).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_POST(self) -> None:  # noqa: N802 (http.server API)
        length = int(self.headers.get("Content-Length", "0"))
        raw = self.rfile.read(length)
        if self.headers.get("Authorization") != "Bearer test-key":
            self._send(401, {"error": {"message": "Incorrect API key provided: expected test-key"}})
            return

        if self.path == "/v1/audio/transcriptions":
            self._send(
                200,
                {"text": "Remind me tomorrow at 9 to call the dentist and book the car service."},
            )
            return

        if self.path == "/v1/chat/completions":
            try:
                request = json.loads(raw.decode("utf-8"))
            except Exception:
                self._send(400, {"error": {"message": "Invalid JSON"}})
                return
            prompt = " ".join(str(m.get("content", "")) for m in request.get("messages", []))
            if "tiny steps" in prompt.lower() or '"steps"' in prompt:
                content = {
                    "steps": [
                        "Open the contacts app and find the dentist's number",
                        "Call and ask for the next available appointment",
                        "Put the appointment time straight into Catch",
                    ]
                }
            else:
                content = {
                    "title": "Call the dentist and book the car service",
                    "gist": "Two calls to make tomorrow morning. Both are quick once you have the numbers handy.",
                    "labels": ["health", "car", "phone"],
                    "tasks": [
                        {
                            "title": "Call the dentist",
                            "due_date": tomorrow(),
                            "time": "09:00",
                            "remind": True,
                            "explicit": True,
                            "confidence": 0.94,
                        },
                        {
                            "title": "Book the car service",
                            "due_date": None,
                            "time": None,
                            "remind": False,
                            "explicit": False,
                            "confidence": 0.4,
                        },
                    ],
                }
            self._send(
                200,
                {
                    "id": "chatcmpl-mock",
                    "object": "chat.completion",
                    "choices": [
                        {
                            "index": 0,
                            "message": {"role": "assistant", "content": json.dumps(content)},
                            "finish_reason": "stop",
                        }
                    ],
                },
            )
            return

        self._send(404, {"error": {"message": "Unknown mock endpoint: " + self.path}})


if __name__ == "__main__":
    server = ThreadingHTTPServer((HOST, PORT), Handler)
    print(f"Catch mock AI listening on http://{HOST}:{PORT}/v1 (emulator: http://10.0.2.2:{PORT}/v1)")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
