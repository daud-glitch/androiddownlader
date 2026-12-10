package com.ddownloader.app

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONObject
import org.json.JSONArray
import java.net.URL
import java.security.MessageDigest
import java.security.cert.X509Certificate
import javax.net.ssl.*

private class Remote031(val base: String, val pin: String, val token: String = "") {
    init {
        val u=URL(base)
        require(u.protocol=="https" && u.userInfo==null && u.path.isEmpty() && u.query==null && u.ref==null)
        val p=u.host.split(".").map { it.toIntOrNull() ?: -1 }
        require(p.size==4 && p.all{it in 0..255} && (p[0]==10 || p[0]==192&&p[1]==168 || p[0]==172&&p[1] in 16..31)) {"Enter a private IPv4 HTTPS address"}
        require(pin.matches(Regex("[0-9a-f]{64}"))) {"Enter the PC certificate SHA-256 fingerprint"}
    }
    private val trust=object:X509TrustManager{
        override fun getAcceptedIssuers():Array<X509Certificate> = emptyArray()
        override fun checkClientTrusted(chain:Array<X509Certificate>,authType:String){throw java.security.cert.CertificateException("Client certificates unsupported")}
        override fun checkServerTrusted(chain:Array<X509Certificate>,authType:String){
            val cert=chain.firstOrNull() ?: throw java.security.cert.CertificateException("Missing certificate")
            cert.checkValidity()
            val actual=MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString(""){"%02x".format(it.toInt() and 255)}
            if(!MessageDigest.isEqual(actual.toByteArray(),pin.toByteArray()))throw java.security.cert.CertificateException("PC certificate fingerprint mismatch")
        }
    }
    private val tls=SSLContext.getInstance("TLS").apply{init(null,arrayOf<javax.net.ssl.TrustManager>(trust),null)}
    private fun connection(path:String):HttpsURLConnection {
        require(path.startsWith("/api/")||path.startsWith("/get/"))
        require(!path.contains('\\')&&!path.contains('#'))
        val u=URL(base+path)
        require(u.host==URL(base).host && u.port==URL(base).port)
        return (u.openConnection(java.net.Proxy.NO_PROXY) as HttpsURLConnection).apply{
            sslSocketFactory=tls.socketFactory
            // The user-verified exact certificate pin is the identity; never trust arbitrary certificates.
            hostnameVerifier=HostnameVerifier{host,_->host==URL(base).host}
            instanceFollowRedirects=false
            connectTimeout=8000;readTimeout=15000
            if(token.isNotEmpty())setRequestProperty("Authorization","Bearer "+token)
        }
    }
    fun api(path:String, body:JSONObject?=null):JSONObject{
        val c=connection("/api/"+path)
        try{
            if(body!=null){c.requestMethod="POST";c.doOutput=true;c.setRequestProperty("Content-Type","application/json");c.outputStream.use{it.write(body.toString().toByteArray(Charsets.UTF_8))}}
            val code=c.responseCode
            if(code !in 200..299)throw java.io.IOException(if(code==401||code==403)"Pairing rejected or revoked; verify PC settings" else "PC returned HTTP $code")
            if(code==204)return JSONObject()
            val bytes=c.inputStream.use{input->val out=java.io.ByteArrayOutputStream();val buf=ByteArray(8192);while(true){val n=input.read(buf);if(n<0)break;require(out.size()+n<=16*1024*1024);out.write(buf,0,n)};out.toByteArray()}
            return JSONObject(String(bytes,Charsets.UTF_8)).also{if(it.has("error"))throw java.io.IOException("PC rejected the request")}
        }finally{c.disconnect()}
    }
    fun save(context:Context,path:String,uri:Uri,size:Long){
        require(path.startsWith("/get/")&&size>=0)
        val c=connection(path)
        try{
            require(c.responseCode==200){"File unavailable"}
            val output=context.contentResolver.openOutputStream(uri,"w")?:throw java.io.IOException("Cannot open destination")
            output.use{out->c.inputStream.use{input->val buf=ByteArray(65536);var count=0L;while(true){val n=input.read(buf);if(n<0)break;count+=n;require(count<=size){"File size changed"};out.write(buf,0,n)};require(count==size){"Incomplete file"}}}
        }finally{c.disconnect()}
    }
}

// Observe the certificate in a TLS-only handshake; deliberately abort trust validation.
 // No HTTP request, pairing code or authorization token is sent to an unverified peer.
private fun observeCertificate031(address:String):String {
    Remote031(address,"0".repeat(64))
    val url=URL(address)
    var observed:String?=null
    val trust=object:X509TrustManager{
        override fun getAcceptedIssuers():Array<X509Certificate> = emptyArray()
        override fun checkClientTrusted(chain:Array<X509Certificate>,authType:String){throw java.security.cert.CertificateException("Unsupported")}
        override fun checkServerTrusted(chain:Array<X509Certificate>,authType:String){
            val cert=chain.firstOrNull()?:throw java.security.cert.CertificateException("Missing certificate")
            cert.checkValidity()
            observed=MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString(""){"%02x".format(it.toInt() and 255)}
            throw java.security.cert.CertificateException("Awaiting user verification")
        }
    }
    val tls=SSLContext.getInstance("TLS").apply{init(null,arrayOf<TrustManager>(trust),null)}
    java.net.Socket(java.net.Proxy.NO_PROXY).use{raw->
        raw.connect(java.net.InetSocketAddress(url.host,if(url.port==-1)443 else url.port),8000)
        raw.soTimeout=8000
        (tls.socketFactory.createSocket(raw,url.host,if(url.port==-1)443 else url.port,true) as SSLSocket).use{socket->
            try{socket.startHandshake()}catch(e:SSLException){if(observed==null)throw e}
        }
    }
    return observed?:throw java.io.IOException("PC certificate unavailable")
}

private object RemoteSession031 {
    var client by mutableStateOf<Remote031?>(null)
    var loaded = false
    private const val alias = "ddm_remote_pairing_v1"
    private fun file(c:Context)=java.io.File(c.noBackupFilesDir,"remote-pairing.enc")
    private fun key(create:Boolean):javax.crypto.SecretKey {
        val ks=java.security.KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (ks.getKey(alias,null) as? javax.crypto.SecretKey)?.let{return it}
        require(create){"Saved pairing key unavailable"}
        return javax.crypto.KeyGenerator.getInstance("AES","AndroidKeyStore").apply{
            init(android.security.keystore.KeyGenParameterSpec.Builder(alias,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    fun store(c:Context,r:Remote031){
        val cipher=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE,key(true))
        val plain=JSONObject().put("address",r.base).put("pin",r.pin).put("token",r.token).toString().toByteArray(Charsets.UTF_8)
        val encrypted=cipher.doFinal(plain)
        val atomic=android.util.AtomicFile(file(c))
        val stream=atomic.startWrite()
        try{stream.write(byteArrayOf(cipher.iv.size.toByte()));stream.write(cipher.iv);stream.write(encrypted);atomic.finishWrite(stream)}
        catch(e:Exception){atomic.failWrite(stream);throw e}
    }
    fun restore(c:Context):Remote031? {
        if(!file(c).exists())return null
        val bytes=android.util.AtomicFile(file(c)).readFully()
        require(bytes.size in 30..16384)
        val n=bytes[0].toInt() and 255
        require(n==12 && bytes.size>1+n+16)
        val cipher=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(javax.crypto.Cipher.DECRYPT_MODE,key(false),javax.crypto.spec.GCMParameterSpec(128,bytes.copyOfRange(1,1+n)))
        val j=JSONObject(String(cipher.doFinal(bytes.copyOfRange(1+n,bytes.size)),Charsets.UTF_8))
        return Remote031(j.getString("address"),j.getString("pin"),j.getString("token"))
    }
    fun clear(c:Context){android.util.AtomicFile(file(c)).delete()}
}
// Listen only while the user asks to find PCs. Advertisements are untrusted hints,
// never a proof of identity and never a reason to send a token.
private data class Nearby031(val name:String,val address:String)
private suspend fun discover031():List<Nearby031> = withContext(Dispatchers.IO){
    val found=linkedMapOf<String,Nearby031>()
    java.net.DatagramSocket(null).use{socket->
        socket.reuseAddress=true
        socket.bind(java.net.InetSocketAddress(8464))
        socket.soTimeout=350
        val end=android.os.SystemClock.elapsedRealtime()+6500
        val bytes=ByteArray(1401)
        while(android.os.SystemClock.elapsedRealtime()<end&&found.size<32){
            currentCoroutineContext().ensureActive()
            val packet=java.net.DatagramPacket(bytes,bytes.size)
            try{socket.receive(packet)}catch(e:java.net.SocketTimeoutException){continue}
            if(packet.length>1400)continue
            val ip=packet.address as? java.net.Inet4Address?:continue
            val p=ip.address.map{it.toInt() and 255}
            if(!(p[0]==10||p[0]==192&&p[1]==168||p[0]==172&&p[1] in 16..31))continue
            val words=String(packet.data,packet.offset,packet.length,Charsets.UTF_8).trim().split(Regex("\\s+"))
            if(words.size!=5||words[0]!="DDM-LAN/2"||words[1]!="pair")continue
            val port=words[2].toIntOrNull()?.takeIf{it in 1024..65535}?:continue
            val hex=words[4]
            if(hex.length !in 2..320||hex.length%2!=0||!hex.matches(Regex("[0-9a-fA-F]+")))continue
            val name=String(hex.chunked(2).map{it.toInt(16).toByte()}.toByteArray(),Charsets.UTF_8).filterNot{it.isISOControl()}.take(40)
            if(name.isBlank())continue
            val address="https://"+ip.hostAddress+":"+port
            found[address]=Nearby031(name,address)
        }
    }
    found.values.toList()
}
private fun JSONArray?.rows():List<JSONObject> = if(this==null)emptyList() else (0 until length()).mapNotNull{optJSONObject(it)}

@Composable fun RemoteConnect031(onClose:()->Unit){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var base by remember{mutableStateOf("https://")}
    var fingerprint by remember{mutableStateOf("")}
    var certificateReview by remember{mutableStateOf<Pair<String,String>?>(null)}
    var code by remember{mutableStateOf("")}
    var link by remember{mutableStateOf("")}
    var status by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var data by remember{mutableStateOf(JSONObject())}
    var offered by remember{mutableStateOf<JSONObject?>(null)}
    var nearby by remember{mutableStateOf(emptyList<Nearby031>())}
    var discovering by remember{mutableStateOf(false)}
    val client=RemoteSession031.client
    LaunchedEffect(Unit){
        if(!RemoteSession031.loaded){
            RemoteSession031.loaded=true
            try{RemoteSession031.client=withContext(Dispatchers.IO){RemoteSession031.restore(context)}}
            catch(e:CancellationException){RemoteSession031.loaded=false;throw e}
            catch(e:Exception){status="Saved pairing unavailable. Pair again."}
        }
    }
    fun run(block:()->Unit){
        if(busy)return
        busy=true;status=""
        scope.launch{
            try{withContext(Dispatchers.IO){block()};status="Done"}
            catch(e:CancellationException){throw e}
            catch(e:Exception){status="Request failed: "+(e.message?:"Connection unavailable").take(160)}
            finally{busy=false}
        }
    }
    fun inspectCertificate(address:String){
        if(busy)return
        busy=true
        status="Reading PC certificate…"
        scope.launch{
            try{
                val pin=withContext(Dispatchers.IO){observeCertificate031(address)}
                certificateReview=address to pin
                status="Compare the fingerprint with your PC."
            }catch(e:CancellationException){throw e}
            catch(e:Exception){status="Cannot read PC certificate: "+(e.message?:"Check remote control and private network").take(160)}
            finally{busy=false}
        }
    }
    certificateReview?.let{(address,pin)->
        AlertDialog(onDismissRequest={certificateReview=null},title={Text("Verify your PC")},text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text(address)
                Text("Compare this entire SHA-256 fingerprint with Options > Remote on your PC. Hover over its certificate label to see the full value.")
                androidx.compose.foundation.text.selection.SelectionContainer{Text(pin.chunked(2).chunked(8).joinToString("\n"){it.joinToString(":").uppercase()})}
                Text("Only confirm if every group matches.")
            }
        },confirmButton={TextButton(onClick={base=address;fingerprint=pin;certificateReview=null;status="Certificate verified. Enter the pairing code and tap Pair PC."}){Text("Fingerprint matches")}},dismissButton={TextButton(onClick={certificateReview=null;fingerprint="";status="Certificate not verified"}){Text("Cancel")}})
    }
    val scanner=rememberLauncherForActivityResult(com.journeyapps.barcodescanner.ScanContract()){result->
        val scanned=result.contents
        if(scanned!=null){
            try{
                val uri=java.net.URI(scanned.trim())
                require(uri.scheme=="https" && uri.rawUserInfo==null && uri.rawQuery==null && (uri.rawPath.isNullOrEmpty()||uri.rawPath=="/"))
                val address="https://"+uri.rawAuthority
                val candidate=uri.rawFragment.orEmpty()
                require(candidate.matches(Regex("pair=[0-9]{8}")))
                // Validate the address without trusting or contacting the scanned server.
                Remote031(address,"0".repeat(64))
                base=address
                code=candidate.removePrefix("pair=")
                fingerprint=""
                inspectCertificate(address)
            }catch(e:Exception){status="Invalid DDownloader pairing QR code"}
        }
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->
        val offer=offered;offered=null
        if(uri!=null&&offer!=null&&client!=null)run{
            try{client.save(context,offer.getString("url"),uri,offer.getLong("size"))}
            catch(e:Exception){runCatching{context.contentResolver.delete(uri,null,null)};throw e}
            client.api("sent/done",JSONObject().put("id",offer.getString("id")))
        }
    }
    LaunchedEffect(client){
        var retry=2500L
        while(client!=null){
            if(!busy)try{data=withContext(Dispatchers.IO){client.api("list")};status="Connected securely";retry=2500L}catch(e:CancellationException){throw e}catch(e:Exception){status="PC unavailable or pairing revoked. Retrying…";retry=(retry*2).coerceAtMost(30000L)}
            delay(retry)
        }
    }
    androidx.activity.compose.BackHandler{onClose()}
    Surface(Modifier.fillMaxSize()){
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Row(Modifier.fillMaxWidth()){Text("Remote Connect",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);TextButton(onClick=onClose){Text("Close")}}
            Text("Connect to your own PC on the same private Wi-Fi network.")
            if(client==null){
                Text("PC: Options > Remote > Pair a device. Scan QR or find your PC, verify its certificate, then pair.")
                OutlinedButton(enabled=!busy,onClick={scanner.launch(com.journeyapps.barcodescanner.ScanOptions().apply{setDesiredBarcodeFormats(com.journeyapps.barcodescanner.ScanOptions.QR_CODE);setPrompt("Scan DDownloader PC pairing QR");setBeepEnabled(false);setOrientationLocked(false)})}){Text("Scan QR code")}
                OutlinedButton(enabled=!busy&&!discovering,onClick={
                    discovering=true;nearby=emptyList();status="Looking for PCs with Pair with DDM open…"
                    scope.launch{
                        try{
                            nearby=discover031()
                            status=if(nearby.isEmpty())"No devices found. Enable LAN Boost and open Pair with DDM on the PC, or scan its QR." else "Choose a PC, then open Pair a device on it for the eight-digit code."
                        }catch(e:CancellationException){throw e}catch(e:Exception){status="Discovery unavailable. Use QR or manual pairing."}
                        finally{discovering=false}
                    }
                }){Text(if(discovering)"Searching…" else "Find nearby PCs")}
                nearby.forEach{pc->
                    OutlinedButton(enabled=!busy,onClick={base=pc.address;code="";fingerprint="";inspectCertificate(pc.address)},modifier=Modifier.fillMaxWidth()){Text(pc.name+" · "+pc.address)}
                }
                OutlinedTextField(base,{base=it;fingerprint=""},enabled=!busy,label={Text("PC HTTPS address")},singleLine=true,modifier=Modifier.fillMaxWidth())
                OutlinedButton(enabled=!busy,onClick={inspectCertificate(base.trim().trimEnd('/'))}){Text("Read PC certificate")}
                Text(if(fingerprint.isEmpty())"Certificate not verified" else "Certificate verified")
                OutlinedTextField(fingerprint,{fingerprint=it},enabled=!busy,label={Text("SHA-256 fingerprint (manual alternative)")},modifier=Modifier.fillMaxWidth())
                OutlinedTextField(code,{code=it},label={Text("8-digit pairing code")},visualTransformation=PasswordVisualTransformation(),singleLine=true,modifier=Modifier.fillMaxWidth())
                Button(enabled=!busy,onClick={
                    val address=base.trim().trimEnd('/')
                    val pin=fingerprint.filterNot{it==':'||it.isWhitespace()}.lowercase()
                    val pairing=code.filterNot{it.isWhitespace()}
                    if(pin.isEmpty()){inspectCertificate(address);return@Button}
                    run{
                        require(pairing.matches(Regex("[0-9]{8}"))){"Enter eight digits"}
                        val r=Remote031(address,pin)
                        val token=r.api("pair",JSONObject().put("code",pairing).put("name","DDownloader Android")).getString("token")
                        val paired=Remote031(address,pin,token)
                        RemoteSession031.store(context,paired)
                        withContextMain031{RemoteSession031.client=paired;code=""}
                    }
                }){Text("Pair PC")}
            }else{
                Text("Connected device: "+client.base)
                Row{
                    TextButton(enabled=!busy,onClick={run{val d=client.api("list");withContextMain031{data=d}}}){Text("Refresh")}
                    TextButton(enabled=!busy,onClick={run{client.api("forget",JSONObject());RemoteSession031.clear(context);withContextMain031{RemoteSession031.client=null;data=JSONObject()}}}){Text("Unpair")}
                    TextButton(enabled=!busy,onClick={run{RemoteSession031.clear(context);withContextMain031{RemoteSession031.client=null;data=JSONObject();status="Saved pairing removed locally. Revoke it on PC if needed."}}}){Text("Forget locally")}
                }
                OutlinedTextField(link,{link=it},label={Text("Download URL for PC")},modifier=Modifier.fillMaxWidth())
                Button(enabled=!busy&&link.isNotBlank(),onClick={val url=link.trim();run{val u=URL(url);require(u.protocol=="https"||u.protocol=="http");val result=client.api("add",JSONObject().put("url",url).put("category","").put("queue","").put("start",true));require(!result.optBoolean("video")){"Choose video options on PC"};withContextMain031{link=""}}}){Text("Send link to PC")}
                HorizontalDivider()
                Text("PC downloads",style=MaterialTheme.typography.titleMedium)
                val downloads=data.optJSONArray("downloads").rows()
                if(downloads.isEmpty())Text("No downloads loaded")
                downloads.forEach{x->
                    val state=x.optString("status")
                    val size=x.optLong("size")
                    val done=x.optLong("downloaded")
                    val progress=if(size>0)(done.toDouble()/size).toFloat().coerceIn(0f,1f) else if(state=="Complete")1f else 0f
                    Text(x.optString("file"))
                    LinearProgressIndicator(progress={progress},modifier=Modifier.fillMaxWidth())
                    Text("$state · "+(progress*100).toInt()+"% · "+done+" bytes")
                    if(state!="Complete")TextButton(enabled=!busy,onClick={run{client.api("act",JSONObject().put("action",if(state=="Downloading")"pause" else "start").put("ids",JSONArray().put(x.get("id"))))}}){Text(if(state=="Downloading")"Pause" else "Start")}
                    HorizontalDivider()
                }
                Text("Files sent from PC",style=MaterialTheme.typography.titleMedium)
                val files=data.optJSONArray("sent").rows()
                if(files.isEmpty())Text("On PC, choose Send to > Phone.")
                files.forEach{x->
                    Text(x.optString("name")+" · "+x.optLong("size")+" bytes")
                    Button(enabled=!busy&&offered==null,onClick={offered=x;save.launch(x.optString("name","file").substringAfterLast('/').substringAfterLast('\\'))}){Text("Save file")}
                }
            }
            if(busy)CircularProgressIndicator()
            if(status.isNotBlank())Text(status)
        }
    }
}
private fun withContextMain031(block:()->Unit){android.os.Handler(android.os.Looper.getMainLooper()).post(block)}
