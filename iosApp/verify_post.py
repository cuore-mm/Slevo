"""起動中のiPhoneシミュレーターで投稿フォームと再起動後のCookieを確認する。"""

import os
import secrets
import subprocess
from http.server import BaseHTTPRequestHandler, HTTPServer


ORIGIN = "http://127.0.0.1:18873"
# AndroidのPostReplacerとOkHttp 4.12 FormBodyで生成した比較値。
MESSAGE = (
    "FROM=%96%BC&mail=&MESSAGE=%93%FA%96%7B%8C%EA%20%2B%26%3D%25%7E*%0A"
    "%26%23128512%3B%26%23128105%3B%26%238205%3B%26%23128187%3B"
    "%26%2349%3B%26%2365039%3B%26%238419%3B&submit="
)
REPLY = "bbs=demo&key=123&time=456&" + MESSAGE + "%8F%91%82%AB%8D%9E%82%DE"
THREAD = (
    "bbs=demo&time=456&subject=%93%FA%96%7B%8C%EA&" + MESSAGE
    + "%90%56%8B%4B%83%58%83%8C%83%62%83%68%8D%EC%90%AC"
)
CONFIRM = (
    "token=a%2Bb%3D&time=456&" + MESSAGE
    + "%8F%E3%8B%4C%91%53%82%C4%82%F0%8F%B3%91%F8%82%B5%82%C4%8F%91%82%AB%8D%9E%82%DE"
)
CONFIRM_HTML = """<title>書き込み確認</title><form>
<input type=hidden name=token value="a+b=">
<input type=hidden name=time value=456>
<input type=hidden name=FROM value="名">
<input type=hidden name=mail value="">
<input type=hidden name=MESSAGE value="日本語 +&amp;=%~*&#10;😀👩‍💻1️⃣">
<input type=submit name=submit value="確認"></form>""".encode("shift_jis", "xmlcharrefreplace")


class ProbeHandler(BaseHTTPRequestHandler):
    """受信したフォームを記録し、検証ごとに異なるCookieを発行する。"""

    def do_GET(self):
        """書き出し完了の通知に投稿用Cookieが付かないことを記録する。"""
        self.server.finished = self.path == "/finished" and not self.headers.get("Cookie")
        self.send_response(204)
        self.end_headers()

    def do_POST(self):
        """初回に永続Cookieを設定し、確認時に再送された値を記録する。"""
        self.server.received = (
            self.path,
            self.headers.get("Referer"),
            self.headers.get_content_type(),
            self.rfile.read(int(self.headers["Content-Length"])),
            self.headers.get("Cookie", ""),
        )
        self.send_response(200)
        if self.server.issue:
            self.send_header("Set-Cookie", f"slevo={self.server.token}; Path=/test; Max-Age=600; HttpOnly")
            self.send_header("Set-Cookie", "unrelated=no; Path=/other; Max-Age=600")
            self.send_header("Set-Cookie", "expired=no; Path=/test; Max-Age=0")
        self.end_headers()
        self.wfile.write(CONFIRM_HTML if self.server.initial else b"OK")


def verify(server, key, expected):
    """要求先、Referer、フォームの全バイトとCookieの適用範囲を比較する。"""
    server.received = None
    server.handle_request()
    if server.received is None:
        raise TimeoutError("投稿が届きません。Debug版のインストールを確認してください。")
    path, referer, content_type, body, cookies = server.received
    if (path, referer, content_type) != (
        "/test/bbs.cgi?guid=ON", f"{ORIGIN}/test/read.cgi/demo/{key}", "application/x-www-form-urlencoded"
    ):
        raise AssertionError("URL、Referer、Content-Typeの不一致")
    if body != expected.encode("ascii"):
        raise AssertionError(f"Android版と異なるフォーム: {body!r}")
    if not server.issue and cookies != f"slevo={server.token}":
        names = [part.partition("=")[0] for part in cookies.split("; ") if part]
        raise AssertionError(f"Cookieの欠落、重複、または値の不一致: {names}")


def main():
    """アプリを再起動し、各段階で返信とスレ立てを1件ずつ検証する。"""
    with HTTPServer(("127.0.0.1", 18873), ProbeHandler) as server:
        server.timeout = 20
        server.token = secrets.token_hex(12)
        for phase in ("initial", "confirm"):
            subprocess.run(
                ["xcrun", "simctl", "launch", "--terminate-running-process", "booted", "com.websarva.slevo.verify"],
                env={**os.environ, "SIMCTL_CHILD_SLEVO_POST_PROBE": phase},
                check=True,
            )
            server.initial = phase == "initial"
            server.issue = server.initial
            verify(server, "123", REPLY if server.issue else CONFIRM)
            server.issue = False
            verify(server, "", THREAD if phase == "initial" else CONFIRM)
            server.finished = False
            server.handle_request()
            if not server.finished:
                raise AssertionError("完了通知の欠落またはPath外へのCookie送信")
            print(f"{phase}: reply, thread and cookies OK")


if __name__ == "__main__":
    main()
