package com.ddownloader.app

import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class BrowserProbePhase1Test {
    @Test fun classifiesRealHttpResponsesWithoutDownloadingTheFile() = runBlocking {
        // Android's mockable JAR does not expose the JDK-specific HttpServer API.
        // A loopback-only HTTP fixture preserves real network/redirect coverage.
        val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val worker = thread(isDaemon = true, name = "phase1-http-fixture") {
            while (!server.isClosed) {
                val socket = try { server.accept() } catch (_: SocketException) { break }
                socket.use { client ->
                    client.soTimeout = 4000
                    val reader = client.getInputStream().bufferedReader(Charsets.US_ASCII)
                    val request = reader.readLine().orEmpty().split(" ")
                    while (!reader.readLine().isNullOrEmpty()) { /* consume headers */ }
                    val method = request.getOrElse(0) { "" }
                    val path = request.getOrElse(1) { "" }
                    val response = when {
                        path == "/file" -> "200 OK\r\nContent-Type: application/pdf\r\nContent-Disposition: attachment; filename=fixture.pdf\r\nContent-Length: 123"
                        path == "/page" -> "200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: 0"
                        path == "/redirect" -> "302 Found\r\nLocation: /file\r\nContent-Length: 0"
                        path == "/fallback" && method == "HEAD" -> "405 Method Not Allowed\r\nContent-Length: 0"
                        path == "/fallback" && method == "GET" -> "206 Partial Content\r\nContent-Type: application/zip\r\nContent-Disposition: attachment; filename=fixture.zip\r\nContent-Range: bytes 0-0/4096\r\nContent-Length: 1"
                        else -> "404 Not Found\r\nContent-Length: 0"
                    }
                    val out = client.getOutputStream()
                    out.write(("HTTP/1.1 " + response + "\r\nConnection: close\r\n\r\n").toByteArray(Charsets.US_ASCII))
                    if (path == "/fallback" && method == "GET") out.write(0)
                    out.flush()
                }
            }
        }
        try {
            val base = "http://127.0.0.1:${server.localPort}"
            val file = SheetProbe.inspect("$base/file")
            assertEquals("fixture.pdf", file.name)
            assertEquals(123L, file.size)
            assertFalse(file.page)
            assertEquals("", file.error)
            assertTrue(SheetProbe.inspect("$base/page").page)
            assertEquals("fixture.pdf", SheetProbe.inspect("$base/redirect").name)
            val fallback = SheetProbe.inspect("$base/fallback")
            assertEquals("fixture.zip", fallback.name)
            assertEquals(4096L, fallback.size)
        } finally {
            server.close()
            worker.join(5000)
        }
    }
}
