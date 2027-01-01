package com.ddownloader.app
import android.media.MediaExtractor
import android.media.MediaFormat
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SocialMuxDevice104Test {
    @Test fun testEmbeddedResolverStartsOffline(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertTrue(kotlinx.coroutines.runBlocking{SocialResolver104.verifyRuntime(context)})
    }
    @Test fun testMuxGeneratedVideoAndSilentAudio(){
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val root=File(instrumentation.targetContext.cacheDir,"mux104-fixture").apply{mkdirs()}
        try{
            fun fixture(name:String):File=File(root,name).also{f->instrumentation.context.assets.open(name).use{input->f.outputStream().use{input.copyTo(it)}}}
            val output=File(root,"combined.mp4")
            val video=fixture("fixture-video.mp4")
            val audio=fixture("fixture-audio.m4a")
            SocialMux104.merge(video,audio,output)
            assertTrue(output.length()>0)
            val e=MediaExtractor()
            try{
                e.setDataSource(output.path)
                val types=(0 until e.trackCount).map{e.getTrackFormat(it).getString(MediaFormat.KEY_MIME)}
                assertTrue(types.contains("video/avc"));assertTrue(types.contains("audio/mp4a-latm"))
                assertEquals(2,e.trackCount)
                for(i in 0 until e.trackCount)e.selectTrack(i)
                val counts=IntArray(e.trackCount)
                while(e.sampleTrackIndex>=0){
                    assertTrue("Output PTS must be non-negative",e.sampleTime>=0)
                    counts[e.sampleTrackIndex]++
                    e.advance()
                }
                assertTrue("Both streams must contain media samples",counts.all{it>0})
            }finally{e.release()}
            val cancelled=File(root,"cancelled.mp4")
            val cancelResult=runCatching{SocialMux104.merge(video,audio,cancelled){throw java.util.concurrent.CancellationException("Test cancellation")}}
            assertTrue(cancelResult.exceptionOrNull() is java.util.concurrent.CancellationException)
            assertFalse("Cancelled merge must not leave a partial MP4",cancelled.exists())
        }finally{root.deleteRecursively()}
    }
}
