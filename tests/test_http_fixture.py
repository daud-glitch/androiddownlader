import hashlib, threading, unittest, urllib.request, urllib.error
from http_fixture import DATA, ETAG, Handler, ThreadingHTTPServer

class FixtureTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.server=ThreadingHTTPServer(("127.0.0.1",0),Handler)
        cls.thread=threading.Thread(target=cls.server.serve_forever,daemon=True)
        cls.thread.start()
        cls.url="http://127.0.0.1:"+str(cls.server.server_port)+"/fixture.bin"
    @classmethod
    def tearDownClass(cls):
        cls.server.shutdown();cls.server.server_close();cls.thread.join()
    def request(self, suffix="", headers=None, method=None):
        return urllib.request.urlopen(urllib.request.Request(self.url+suffix,headers=headers or {},method=method),timeout=15)
    def test_head(self):
        with self.request(method="HEAD") as r:
            self.assertEqual(int(r.headers["Content-Length"]),len(DATA))
            self.assertEqual(r.headers["ETag"],ETAG)
            self.assertEqual(r.read(),b"")
    def test_resume_fixture(self):
        digest=hashlib.sha256()
        for start,end in [(0,1048575),(1048576,len(DATA)-1)]:
            with self.request(headers={"Range":f"bytes={start}-{end}","If-Range":ETAG}) as r:
                self.assertEqual(r.status,206)
                self.assertEqual(r.headers["Content-Range"],f"bytes {start}-{end}/{len(DATA)}")
                while True:
                    chunk=r.read(65536)
                    if not chunk:break
                    digest.update(chunk)
        self.assertEqual(digest.hexdigest(),hashlib.sha256(DATA).hexdigest())
    def test_changed_validator(self):
        with self.request("?version=changed",{"Range":"bytes=100-","If-Range":ETAG}) as r:
            self.assertEqual(r.status,200)
            self.assertNotEqual(r.headers["ETag"],ETAG)
    def test_expired(self):
        with self.assertRaises(urllib.error.HTTPError) as e:self.request("?token=expired")
        self.assertEqual(e.exception.code,403)
    def test_invalid_range(self):
        with self.assertRaises(urllib.error.HTTPError) as e:self.request(headers={"Range":"bytes=999999999-"})
        self.assertEqual(e.exception.code,416)
if __name__=="__main__":unittest.main()
