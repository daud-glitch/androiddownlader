package com.ddownloader.app

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

/** Lossless remux of downloaded H.264 and AAC tracks. No transcoding or third-party FFmpeg. */
internal object SocialMux104 {
    fun merge(video:File,audio:File,out:File,check:()->Unit={}){
        val v=MediaExtractor()
        val a=MediaExtractor()
        var mux:MediaMuxer?=null
        var started=false
        var success=false
        try {
            v.setDataSource(video.path);a.setDataSource(audio.path)
            fun select(e:MediaExtractor,mime:String):MediaFormat {
                for(i in 0 until e.trackCount){
                    val f=e.getTrackFormat(i)
                    if(f.getString(MediaFormat.KEY_MIME)==mime){e.selectTrack(i);return f}
                }
                error("Missing compatible $mime track")
            }
            val vf=select(v,"video/avc")
            val af=select(a,"audio/mp4a-latm")
            // A valid AAC priming packet can have a negative PTS (e.g. -23220 us).
            // sampleTrackIndex, not the timestamp, is MediaExtractor's end-of-stream sentinel.
            require(v.sampleTrackIndex>=0&&a.sampleTrackIndex>=0){"Empty media stream"}
            val origin=minOf(0L,v.sampleTime,a.sampleTime)
            val m=MediaMuxer(out.path,MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            mux=m
            if(vf.containsKey(MediaFormat.KEY_ROTATION)){
                val angle=vf.getInteger(MediaFormat.KEY_ROTATION)
                if(angle in listOf(0,90,180,270))m.setOrientationHint(angle)
            }
            val vi=m.addTrack(vf);val ai=m.addTrack(af)
            m.start();started=true
            val max=16*1024*1024
            val buffer=ByteBuffer.allocateDirect(max)
            val info=MediaCodec.BufferInfo()
            var frames=0L;var samples=0L
            while(v.sampleTrackIndex>=0||a.sampleTrackIndex>=0){
                check()
                val isVideo=a.sampleTrackIndex<0||(v.sampleTrackIndex>=0&&v.sampleTime<=a.sampleTime)
                val e=if(isVideo)v else a
                val track=if(isVideo)vi else ai
                // Encrypted tracks are never passed to the muxer.
                require((e.sampleFlags and MediaExtractor.SAMPLE_FLAG_ENCRYPTED)==0){"Encrypted media is not supported"}
                if(android.os.Build.VERSION.SDK_INT>=28)require(e.sampleSize in 1L..max.toLong()){"Unsupported media sample size"}
                buffer.clear()
                val n=e.readSampleData(buffer,0)
                require(n>0){"Failed to read media sample"}
                val pts=e.sampleTime-origin
                require(pts>=0){"Unexpected media timestamp before stream origin"}
                info.set(0,n,pts,if((e.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC)!=0)MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                m.writeSampleData(track,buffer,info)
                if(isVideo)frames++ else samples++
                e.advance()
            }
            require(frames>0&&samples>0){"Missing media samples"}
            check();m.stop();started=false;success=true
        }finally{
            if(started)runCatching{mux?.stop()}
            runCatching{mux?.release()}
            v.release();a.release()
            if(!success)out.delete()
        }
    }
}
