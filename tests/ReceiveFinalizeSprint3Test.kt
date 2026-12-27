package com.ddownloader.app
import java.io.File
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test
class ReceiveFinalizeSprint3Test {
    @Test fun actualFileFinalizationPreservesBytesWithoutSecondCopy(){
        val root=Files.createTempDirectory("ddm-receive-test").toFile()
        try {
            val stage=File(root,".connect-123456.partial")
            val content=ByteArray(1024*1024){((it*17)%251).toByte()}
            stage.writeBytes(content)
            val dest=File(root,"report.bin")
            assertEquals(dest,ReceiveFinalizeSprint3.commit(root,stage,dest,content.size.toLong()))
            assertFalse(stage.exists())
            assertArrayEquals(content,dest.readBytes())
        }finally{root.deleteRecursively()}
    }
    @Test fun wrongSizeAndExistingDestinationLeaveFilesIntact(){
        val root=Files.createTempDirectory("ddm-receive-test").toFile()
        try{
            val stage=File(root,".connect-123456.partial").apply{writeText("payload")}
            val dest=File(root,"report.bin").apply{writeText("existing")}
            assertThrows(IllegalArgumentException::class.java){ReceiveFinalizeSprint3.commit(root,stage,File(root,"new.bin"),1)}
            assertThrows(IllegalArgumentException::class.java){ReceiveFinalizeSprint3.commit(root,stage,dest,7)}
            assertEquals("payload",stage.readText())
            assertEquals("existing",dest.readText())
        }finally{root.deleteRecursively()}
    }
    @Test fun outsideStageAndOutsideDestinationAreRejected(){
        val root=Files.createTempDirectory("ddm-receive-test").toFile()
        val outside=Files.createTempDirectory("ddm-receive-outside").toFile()
        try{
            val stage=File(root,".connect-123456.partial").apply{writeText("data")}
            val external=File(outside,".connect-123456.partial").apply{writeText("data")}
            assertThrows(IllegalArgumentException::class.java){ReceiveFinalizeSprint3.commit(root,external,File(root,"new.bin"),4)}
            assertThrows(IllegalArgumentException::class.java){ReceiveFinalizeSprint3.commit(root,stage,File(outside,"new.bin"),4)}
            assertTrue(stage.exists())
            assertTrue(external.exists())
        }finally{root.deleteRecursively();outside.deleteRecursively()}
    }
}
