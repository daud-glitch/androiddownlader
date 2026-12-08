package com.ddownloader.app

import org.junit.Test
import org.junit.Assert.*
import java.net.URL

class Regression016Test {
    private val base="https://example.org/resources/"
    @Test fun responseNames(){
        val formats=mapOf("application/pdf" to "pdf","application/zip" to "zip","video/mp4" to "mp4","audio/mpeg" to "mp3","image/png" to "png","image/jpeg" to "jpg","image/webp" to "webp","text/csv" to "csv","text/plain" to "txt")
        formats.forEach{(mime,ext)->assertEquals("download."+ext,ResponseIdentity.suggestedName(null,URL(base+"download"),mime))}
        assertEquals("notes.pdf",ResponseIdentity.suggestedName("attachment; filename=notes.pdf",URL(base+"file"),"application/pdf"))
        assertEquals("a b.pdf",ResponseIdentity.suggestedName("attachment; filename*=UTF-8''a%20b.pdf",URL(base+"file"),"application/pdf"))
        assertEquals("report.zip",ResponseIdentity.suggestedName(null,URL(base+"report.zip?token=example"),"application/zip"))
        assertEquals("safe.pdf",ResponseIdentity.suggestedName("attachment; filename=../../safe.pdf",URL(base+"file"),"application/pdf"))
        assertTrue(ResponseIdentity.suggestedName(null,URL(base+"a".repeat(200)),"application/pdf").length<=120)
    }
    @Test fun rejectWrongPayloadHeaders(){
        assertTrue(ResponseIdentity.isPage("Text/HTML; charset=UTF-8"))
        assertTrue(runCatching{ResponseIdentity.validate("text/html","movie.mp4",null)}.isFailure)
        assertTrue(runCatching{ResponseIdentity.validate("text/plain","movie.mp4",null)}.isFailure)
        ResponseIdentity.validate("text/plain","notes.txt",null)
        ResponseIdentity.validate("text/html","page.html",null)
        ResponseIdentity.validate("video/mp4","movie.mp4",null)
    }
    @Test fun boundedSmartLinks(){
        assertEquals(listOf(base+"notes.pdf",base+"archive.zip"),SmartLinks.candidates(base,listOf("notes.pdf","notes.pdf#section","archive.zip","index.html","javascript:alert(1)","file:///tmp/a.pdf","https://user:pass@example.org/private.pdf")))
        assertEquals(50,SmartLinks.candidates(base,(1..600).map{"file"+it+".pdf"}).size)
        assertTrue(SmartLinks.candidates(base,List(500){"index.html"}+"late.pdf").isEmpty())
    }
    @Test fun categorySearch(){
        assertTrue(settingsMatch("DOWNLOAD speed","Downloads","Connection speed"))
        assertTrue(settingsMatch("wi-fi","Wi-Fi only"))
        assertFalse(settingsMatch("battery speed","Downloads","Connection speed"))
    }
}
