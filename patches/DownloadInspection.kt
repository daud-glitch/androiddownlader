package com.ddownloader.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.Uri
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

internal object DownloadInspection {
    suspend fun inspect(raw:String):String = withContext(Dispatchers.IO) {
        runCatching {
            val url=URL(raw)
            require(url.protocol=="https" || url.protocol=="http")
            val c=url.openConnection() as HttpURLConnection
            try {
                c.instanceFollowRedirects=false
                c.requestMethod="HEAD"
                c.connectTimeout=10000
                c.readTimeout=10000
                val status=c.responseCode
                if(status !in 200..299) "Metadata unavailable (HTTP "+status+")."
                else {
                    val size=c.getHeaderFieldLong("Content-Length",-1)
                    val type=c.contentType ?: "Unknown type"
                    (if(size>=0) "%.2f MiB".format(size/1048576.0) else "Unknown size")+" · "+type+
                        if(c.getHeaderField("Accept-Ranges")=="bytes") " · Byte ranges advertised" else ""
                }
            } finally { c.disconnect() }
        }.getOrElse{"Unable to retrieve file metadata."}
    }
    suspend fun readLinks(c:Context, uri:Uri):String = withContext(Dispatchers.IO) {
        c.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
            val out=StringBuilder()
            val buf=CharArray(4096)
            while(out.length<=262144){
                val n=reader.read(buf)
                if(n<0)break
                out.append(buf,0,n)
            }
            require(out.length<=262144){"Link file too large"}
            out.toString().lineSequence().map{it.trim()}.filter{it.startsWith("https://")||it.startsWith("http://")}.distinct().take(100).joinToString("\n")
        } ?: ""
    }
    fun network(c:Context):String {
        val cm=c.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        return if(cm.activeNetwork==null)"No active network" else if(cm.isActiveNetworkMetered)"Metered network" else "Unmetered network"
    }
}
