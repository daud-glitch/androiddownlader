package com.ddownloader.app

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class BrowserProbePhase1Test {
    @Test fun classifiesRealHttpResponsesWithoutDownloadingTheFile() = runBlocking {
        val server=HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
        server.createContext("/file") { exchange ->
            exchange.responseHeaders.set("Content-Type","application/pdf")
            exchange.responseHeaders.set("Content-Disposition","attachment; filename=fixture.pdf")
            exchange.responseHeaders.set("Content-Length","123")
            exchange.sendResponseHeaders(200,-1)
            exchange.close()
        }
        server.createContext("/page") { exchange ->
            exchange.responseHeaders.set("Content-Type","text/html; charset=utf-8")
            exchange.sendResponseHeaders(200,-1)
            exchange.close()
        }
        server.createContext("/redirect") { exchange ->
            exchange.responseHeaders.set("Location","/file")
            exchange.sendResponseHeaders(302,-1)
            exchange.close()
        }
        server.createContext("/fallback") { exchange ->
            if(exchange.requestMethod=="HEAD") exchange.sendResponseHeaders(405,-1)
            else {
                exchange.responseHeaders.set("Content-Type","application/zip")
                exchange.responseHeaders.set("Content-Disposition","attachment; filename=fixture.zip")
                exchange.responseHeaders.set("Content-Range","bytes 0-0/4096")
                exchange.sendResponseHeaders(206,1)
                exchange.responseBody.use { it.write(0) }
            }
            exchange.close()
        }
        server.start()
        try {
            val base="http://127.0.0.1:${server.address.port}"
            val file=SheetProbe.inspect("$base/file")
            assertEquals("fixture.pdf",file.name)
            assertEquals(123L,file.size)
            assertFalse(file.page)
            assertEquals("",file.error)
            assertTrue(SheetProbe.inspect("$base/page").page)
            assertEquals("fixture.pdf",SheetProbe.inspect("$base/redirect").name)
            val fallback=SheetProbe.inspect("$base/fallback")
            assertEquals("fixture.zip",fallback.name)
            assertEquals(4096L,fallback.size)
        } finally { server.stop(0) }
    }
}
