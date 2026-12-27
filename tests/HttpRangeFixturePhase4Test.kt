package com.ddownloader.app

import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import java.net.URL
import kotlin.concurrent.thread
import org.junit.Assert.*
import org.junit.Test

class HttpRangeFixturePhase4Test {
    @Test fun actualLoopbackRangeResponsesReassembleKnownBytesAfterPartialResume(){
        val payload=ByteArray(1024){(it%251).toByte()}
        val tag="\"fixture-v1\""
        val server=ServerSocket(0,8,InetAddress.getByName("127.0.0.1"))
        val worker=thread(isDaemon=true,name="phase4-range-fixture"){
            while(!server.isClosed){
                val socket=try{server.accept()}catch(_:SocketException){break}
                socket.use{client->
                    client.soTimeout=4000
                    val reader=client.getInputStream().bufferedReader(Charsets.US_ASCII)
                    reader.readLine()
                    val headers=mutableMapOf<String,String>()
                    while(true){
                        val line=reader.readLine()?:break
                        if(line.isEmpty())break
                        headers[line.substringBefore(':').lowercase()]=line.substringAfter(':').trim()
                    }
                    val match=Regex("bytes=([0-9]+)-([0-9]+)").matchEntire(headers["range"].orEmpty())
                    val first=match?.groupValues?.get(1)?.toIntOrNull()?:0
                    val last=match?.groupValues?.get(2)?.toIntOrNull()?:payload.lastIndex
                    val valid=match!=null&&first in payload.indices&&last in first..payload.lastIndex
                    val response=if(valid) "HTTP/1.1 206 Partial Content\r\nContent-Range: bytes $first-$last/${payload.size}\r\nContent-Length: ${last-first+1}\r\nETag: $tag\r\nConnection: close\r\n\r\n" else "HTTP/1.1 416 Range Not Satisfiable\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                    client.getOutputStream().apply{
                        write(response.toByteArray(Charsets.US_ASCII))
                        if(valid)write(payload,first,last-first+1)
                        flush()
                    }
                }
            }
        }
        try{
            val url=URL("http://127.0.0.1:${server.localPort}/test")
            fun connect(first:Long,last:Long):HttpURLConnection=(url.openConnection() as HttpURLConnection).apply{
                connectTimeout=4000;readTimeout=4000
                setRequestProperty("Range","bytes=$first-$last")
                setRequestProperty("If-Range",tag)
            }
            val probe=connect(0,0)
            val total=try{
                HttpPlanPhase4.probeTotal(probe.responseCode,probe.getHeaderField("Content-Range"),probe.contentLengthLong).also{
                    assertTrue(HttpPlanPhase4.supportsResume(probe.responseCode,probe.getHeaderField("ETag"),it))
                    probe.inputStream.use{stream->assertEquals(1,stream.readBytes().size)}
                }
            }finally{probe.disconnect()}
            val count=HttpPlanPhase4.count(total,tag,true,8,HttpPlanPhase4.layout(total,tag,4))
            assertEquals(4,count)
            val assembled=java.io.ByteArrayOutputStream()
            HttpPlanPhase4.segments(total,count,true).forEachIndexed{i,segment->
                val saved=if(i==0)37 else 0
                if(saved>0)assembled.write(payload,segment.start.toInt(),saved)
                val first=segment.start+saved
                val conn=connect(first,segment.end)
                try{
                    assertEquals(206,conn.responseCode)
                    assertTrue(HttpPlanPhase4.matchesRange(conn.getHeaderField("Content-Range"),first,segment.end,total,conn.getHeaderField("ETag"),tag))
                    conn.inputStream.use{assembled.write(it.readBytes())}
                }finally{conn.disconnect()}
            }
            assertArrayEquals(payload,assembled.toByteArray())
            assertEquals(AdvancedRules.sha256(payload.inputStream()),AdvancedRules.sha256(assembled.toByteArray().inputStream()))
        }finally{server.close();worker.join(5000)}
    }
}
