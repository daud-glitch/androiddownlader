package com.ddownloader.app
import android.media.MediaExtractor
import android.media.MediaFormat
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.Assert.assertTrue
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SocialMuxDevice104Test {
    @Test fun testMuxGeneratedVideoAndSilentAudio(){
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val root=File(instrumentation.targetContext.cacheDir,"mux104-fixture").apply{mkdirs()}
        try{
            fun fixture(name:String):File=File(root,name).also{f->instrumentation.context.assets.open(name).use{input->f.outputStream().use{input.copyTo(it)}}}
            val output=File(root,"combined.mp4")
            SocialMux104.merge(fixture("fixture-video.mp4"),fixture("fixture-audio.m4a"),output)
            assertTrue(output.length()>0)
            val e=MediaExtractor()
            try{
                e.setDataSource(output.path)
                val types=(0 until e.trackCount).map{e.getTrackFormat(it).getString(MediaFormat.KEY_MIME)}
                assertTrue(types.contains("video/avc"));assertTrue(types.contains("audio/mp4a-latm"))
            }finally{e.release()}
        }finally{root.deleteRecursively()}
    }
}
