#!/usr/bin/env python3
"""Deterministic local HTTP range fixture for authorized regression tests."""
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import argparse, hashlib, re
DATA = bytes(range(256)) * 409600
ETAG = '"' + hashlib.sha256(DATA).hexdigest() + '"'
class Handler(BaseHTTPRequestHandler):
    def do_HEAD(self): self.serve(False)
    def do_GET(self): self.serve(True)
    def serve(self, body):
        from urllib.parse import urlsplit, parse_qs
        u = urlsplit(self.path)
        if u.path != "/fixture.bin":
            self.send_error(404); return
        q = parse_qs(u.query)
        if q.get("token") == ["expired"]:
            self.send_error(403); return
        data = DATA if q.get("version") != ["changed"] else bytes(reversed(DATA))
        tag = ETAG if data is DATA else '"' + hashlib.sha256(data).hexdigest() + '"'
        start, end = 0, len(data)-1
        status = 200
        r = self.headers.get("Range")
        if r and self.headers.get("If-Range", tag) == tag:
            m = re.fullmatch(r"bytes=(\d+)-(\d*)", r)
            if not m:
                self.send_error(416); return
            start = int(m[1]); end = min(int(m[2]) if m[2] else end, end)
            if start > end:
                self.send_error(416); return
            status = 206
        self.send_response(status)
        self.send_header("ETag",tag)
        self.send_header("Accept-Ranges","bytes")
        self.send_header("Content-Length",str(end-start+1))
        self.send_header("Content-Type","application/octet-stream")
        if status == 206: self.send_header("Content-Range",f"bytes {start}-{end}/{len(data)}")
        self.end_headers()
        if body:
            try:
                for i in range(start,end+1,65536):
                    self.wfile.write(data[i:min(i+65536,end+1)])
            except (BrokenPipeError,ConnectionResetError): pass
if __name__ == "__main__":
    p=argparse.ArgumentParser();p.add_argument("--port",type=int,default=8765);p.add_argument("--bind",default="127.0.0.1");args=p.parse_args()
    print("SHA-256:",hashlib.sha256(DATA).hexdigest(),flush=True)
    ThreadingHTTPServer((args.bind,args.port),Handler).serve_forever()
