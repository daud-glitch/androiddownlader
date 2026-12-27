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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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

// Keep pairing strictly local and normalize the address entered by the user.
private fun remoteAddress031(input:String):String {
    val trimmed=input.trim()
    val u=java.net.URI(if(trimmed.contains("://"))trimmed else "https://"+trimmed)
    require(u.scheme.equals("https",true)&&u.rawUserInfo==null&&u.rawQuery==null&&u.rawFragment==null&&(u.rawPath.isNullOrEmpty()||u.rawPath=="/")){"Use the private HTTPS address shown on your PC"}
    val host=u.host ?: throw IllegalArgumentException("Enter the PC IPv4 address and port")
    val p=host.split(".").map{it.toIntOrNull()?:-1}
    require(p.size==4&&p.all{it in 0..255}&&(p[0]==10||p[0]==192&&p[1]==168||p[0]==172&&p[1] in 16..31)){"Use a private IPv4 address, not localhost or a public address"}
    val port=if(u.port==-1)8463 else u.port
    require(port in 1..65535){"Invalid PC port"}
    return "https://"+host+":"+port
}

private fun remotePin031(input:String)=input.filterNot{it==':'||it.isWhitespace()}.lowercase()
private fun remoteFailure031(e:Exception):String {
    val causes=generateSequence<Throwable>(e){it.cause}.take(8).toList()
    val message=causes.joinToString(" "){it.message.orEmpty()}
    return when{
        message.contains("fingerprint mismatch",true)->"PC certificate changed or does not match. Re-pair using a fresh PC QR code or verify the new fingerprint."
        causes.any{it is java.security.cert.CertificateExpiredException||it is java.security.cert.CertificateNotYetValidException}->"Certificate date invalid. Check automatic date and time on both devices."
        causes.any{it is java.net.SocketTimeoutException}->"Connection timed out. Check same Wi-Fi, PC remote listener and private-network firewall."
        causes.any{it is java.net.ConnectException||it is java.net.NoRouteToHostException}->"PC unreachable. Check its current address and whether Remote is enabled."
        causes.any{it is SSLException}->"Secure connection failed. Verify the current PC certificate and retry."
        else->(e.message?:"Connection unavailable").take(160)
    }
}

internal class RemoteHttp102(val code:String,message:String):java.io.IOException(message)

internal class Remote031(val base: String, val pin: String, val token: String = "") {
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
    fun api(path:String, body:JSONObject?=null):JSONObject =
        request(path,body?.toString()?.toByteArray(Charsets.UTF_8),"application/json")

    fun binary(path:String,bytes:ByteArray,count:Int):JSONObject{
        require(count in 1..ConnectRules102.CHUNK&&count<=bytes.size)
        return request(path,bytes,"application/octet-stream",count)
    }

    private fun request(path:String,body:ByteArray?,contentType:String,count:Int=body?.size?:0):JSONObject{
        val c=connection("/api/"+path)
        try{
            if(body!=null){
                c.requestMethod="POST";c.doOutput=true;c.setRequestProperty("Content-Type",contentType)
                c.setFixedLengthStreamingMode(count);c.outputStream.use{it.write(body,0,count)}
            }
            val code=c.responseCode
            if(code !in 200..299){
                val error=runCatching{c.errorStream?.use{input->val buf=ByteArray(4096);val n=input.read(buf);if(n>0)JSONObject(String(buf,0,n,Charsets.UTF_8)).optString("code") else ""}}.getOrNull().orEmpty()
                val reason=when{
                    code==401->"Pairing revoked. Forget this PC and pair again."
                    error=="receive-not-approved"->"Receiving approval expired or refused. On your PC select this device and Allow receiving."
                    error=="receive-limit"->"PC receiving limit reached. Limit: 512 MiB per file, 1 GiB per approval."
                    error=="transfer-offset"->"PC offset changed. Tap Resume."
                    error=="transfer-not-found"->"Transfer is no longer available."
                    code==403&&path=="pair"->"Pairing code rejected. Open Pair a device on PC and check the code."
                    code==403->"PC refused this request."
                    code==410->"Pairing code expired. Create a new code on PC."
                    code==429->"Too many attempts. Wait briefly and use a fresh pairing code."
                    code==421->"PC address not recognized. Use the address shown in Options > Remote."
                    code==503->"PC remote service not ready. Check Remote settings."
                    code==404->"File sharing needs Windows DDownloader 1.0.2 or newer."
                    else->"PC returned HTTP $code"
                }
                throw RemoteHttp102(error.ifBlank{code.toString()},reason)
            }
            if(code==204)return JSONObject()
            val bytes=c.inputStream.use{input->val out=java.io.ByteArrayOutputStream();val buf=ByteArray(8192);while(true){val n=input.read(buf);if(n<0)break;require(out.size()+n<=16*1024*1024);out.write(buf,0,n)};out.toByteArray()}
            return JSONObject(String(bytes,Charsets.UTF_8)).also{if(it.has("error"))throw java.io.IOException("PC rejected the request")}
        }finally{c.disconnect()}
    }

    // Download only an explicitly offered file; use Range + If-Range to safely resume.
    // A changed or missing ETag never causes two versions of the same file to be mixed.
    suspend fun readOffer(path:String,size:Long,part:java.io.File,knownTag:String?,pause:java.util.concurrent.atomic.AtomicBoolean,onProgress:suspend (Long,String,Long)->Unit):Boolean{
        require(path.startsWith("/get/")&&size>=0)
        val offset=part.length()
        require(offset<=size){"Invalid local partial file"}
        val complete=offset==size&&knownTag!=null
        val c=connection(path)
        try{
            if(complete)c.requestMethod="HEAD"
            else if(offset>0){
                require(!knownTag.isNullOrBlank()){"Cannot verify the partial file. Discard and receive again."}
                c.setRequestProperty("Range","bytes=$offset-");c.setRequestProperty("If-Range",knownTag)
            }
            val code=c.responseCode
            if(code==404||code==410)throw java.io.IOException("This file is no longer available on the PC. Refresh Connect and send it again.")
            if(code==401||code==403)throw java.io.IOException("PC refused the file offer. Pair again or ask the PC to send it again.")
            val tag=c.getHeaderField("ETag").orEmpty()
            require(tag.isNotBlank()){"PC did not provide a file identity."}
            if(complete){
                require(code==200&&tag==knownTag&&c.getHeaderField("Content-Length")?.toLongOrNull()==size){"PC file changed. Discard partial receive and try again."}
                return true
            }
            require(c.getHeaderField("Content-Length")?.toLongOrNull()==size-offset){"PC file size changed or resume unavailable."}
            if(offset>0){
                require(code==206&&tag==knownTag&&ConnectRules102.rangeMatches(c.getHeaderField("Content-Range"),offset,size)){"PC file changed or resume unavailable. Discard partial receive and try again."}
            }else require(code==200){"File unavailable on PC"}
            onProgress(offset,tag,0)
            var count=offset
            var lastAt=System.nanoTime()
            var lastBytes=count
            java.io.FileOutputStream(part,offset>0).use{out->
                c.inputStream.use{input->
                    val buf=ByteArray(65536)
                    while(!pause.get()){
                        currentCoroutineContext().ensureActive()
                        val n=input.read(buf);if(n<0)break
                        require(n.toLong()<=size-count){"PC file size changed."}
                        out.write(buf,0,n);count+=n
                        val now=System.nanoTime()
                        if(now-lastAt>=250_000_000){
                            onProgress(count,tag,((count-lastBytes)*1_000_000_000.0/(now-lastAt)).toLong());lastAt=now;lastBytes=count
                        }
                    }
                }
            }
            onProgress(count,tag,0)
            if(pause.get())return false
            require(count==size){"Network interrupted. Resume to continue."}
            return true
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
            try{socket.startHandshake()}catch(e:java.io.IOException){if(observed==null)throw e}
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

@Composable fun RemoteConnect031(onClose:()->Unit,modifier:Modifier=Modifier,embedded:Boolean=false){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var base by remember{mutableStateOf("https://")}
    var fingerprint by remember{mutableStateOf("")}
    var certificateReview by remember{mutableStateOf<Pair<String,String>?>(null)}
    var code by remember{mutableStateOf("")}
    var link by remember{mutableStateOf("")}
    var status by remember{mutableStateOf("")}
    var connected by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    var data by remember{mutableStateOf(JSONObject())}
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
            catch(e:Exception){status=remoteFailure031(e)}
            finally{busy=false}
        }
    }
    fun inspectCertificate(address:String){
        if(busy)return
        busy=true
        status="Reading PC certificate…"
        scope.launch{
            try{
                val normalized=remoteAddress031(address)
                val pin=withContext(Dispatchers.IO){observeCertificate031(normalized)}
                certificateReview=normalized to pin
                status="Compare the fingerprint with your PC."
            }catch(e:CancellationException){throw e}
            catch(e:Exception){status=remoteFailure031(e)}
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
                require(uri.scheme=="https" && uri.rawUserInfo==null && (uri.rawPath.isNullOrEmpty()||uri.rawPath=="/"))
                val address=remoteAddress031("https://"+uri.rawAuthority)
                val candidate=uri.rawFragment.orEmpty()
                require(candidate.matches(Regex("pair=[0-9]{8}")))
                // Validate the address without trusting or contacting the scanned server.
                Remote031(address,"0".repeat(64))
                base=address
                code=candidate.removePrefix("pair=")
                fingerprint=""
                val query=uri.rawQuery
                if(query==null){
                    // Older PC versions: verify the fingerprint visually, as before.
                    inspectCertificate(address)
                }else{
                    // New PC QR codes carry the exact certificate pin from the pairing window.
                    // Only a directly scanned PC QR supplies this value; network discovery never does.
                    require(query.matches(Regex("ddm_pin=[0-9a-fA-F]{64}")))
                    fingerprint=query.removePrefix("ddm_pin=").lowercase()
                    status="PC fingerprint read from QR. Tap Pair PC to connect securely."
                }
            }catch(e:Exception){fingerprint="";code="";status="Invalid DDownloader pairing QR code"}
        }
    }
    val transfer=remember(client){ConnectTransferSession102.of(context,client)}
    val chooseFiles=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){uris->transfer?.choose(uris)}
    LaunchedEffect(client){
        connected=false
        var retry=2500L
        while(client!=null){
            if(!busy)try{data=withContext(Dispatchers.IO){client.api("list")};if(!connected)status="";connected=true;retry=2500L}catch(e:CancellationException){throw e}catch(e:Exception){connected=false;status=remoteFailure031(e);retry=(retry*2).coerceAtMost(30000L)}
            delay(retry)
        }
    }
    androidx.activity.compose.BackHandler{onClose()}
    var manual by remember { mutableStateOf(false) }
    var deviceOptions by remember { mutableStateOf(false) }
    var confirmRemoval by remember { mutableStateOf(false) }
    var localRemoval by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val downloads = data.optJSONArray("downloads").rows()
    val files = data.optJSONArray("sent").rows()
    val supportReceive=data.has("receive")
    val receive=data.optJSONObject("receive")
    val approved=receive?.optBoolean("allowed")==true
    var panel by rememberSaveable{mutableStateOf("Files")}

    if(confirmRemoval && client != null){
        AlertDialog(
            onDismissRequest={confirmRemoval=false},
            title={Text(if(localRemoval) "Forget this PC?" else "Unpair this PC?")},
            text={Text(if(localRemoval) "Remove the saved pairing from this phone. Revoke access on the PC if needed." else "Revoke this phone's pairing on the PC and remove it from this phone.")},
            confirmButton={TextButton(enabled=!busy&&transfer?.working!=true,onClick={
                confirmRemoval=false
                val local=localRemoval
                run{
                    if(!local) client.api("forget",JSONObject())
                    RemoteSession031.clear(context)
                    withContextMain031{ConnectTransferSession102.of(context,null);RemoteSession031.client=null;data=JSONObject();deviceOptions=false}
                }
            }){Text(if(localRemoval) "Forget" else "Unpair")}},
            dismissButton={TextButton(onClick={confirmRemoval=false}){Text("Cancel")}}
        )
    }
    Surface(modifier.fillMaxSize(), color=colors.background){
        Column(if(embedded)Modifier.fillMaxSize() else Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)){
            if(!embedded)Surface(color=colors.surface, tonalElevation=1.dp){
                Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
                    TextButton(onClick=onClose,contentPadding=PaddingValues(horizontal=8.dp,vertical=12.dp)){Text("‹ Back")}
                    Column(Modifier.weight(1f).padding(start=8.dp)){
                        Text("Remote Connect",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
                        Text("DDownloader for PC",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.TopCenter){
            Column(Modifier.widthIn(max=780.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                RemoteCard031{
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                        Surface(shape=RoundedCornerShape(14.dp),color=colors.surfaceVariant){
                            Box(Modifier.size(48.dp),contentAlignment=Alignment.Center){
                                Icon(Icons.Default.Devices,"Computer",Modifier.size(28.dp),tint=colors.primary)
                            }
                        }
                        Column(Modifier.weight(1f)){
                            Text(if(client==null) "Connect your computer" else "Your paired computer",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                            Text(client?.base ?: "Same private Wi-Fi network",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                        }
                    }
                    RemoteChip031(if(client==null) "Not paired" else if(connected) "Connected securely" else "Paired · reconnecting",connected)
                    if(client!=null){
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            OutlinedButton(enabled=!busy,onClick={run{val d=client.api("list");withContextMain031{data=d}}},modifier=Modifier.weight(1f)){Text("Refresh")}
                            OutlinedButton(onClick={deviceOptions=!deviceOptions},modifier=Modifier.weight(1f)){Text(if(deviceOptions) "Hide options" else "Device options")}
                        }
                        if(deviceOptions){
                            HorizontalDivider()
                            TextButton(enabled=!busy&&transfer?.working!=true,onClick={localRemoval=false;confirmRemoval=true}){Text("Unpair PC")}
                            TextButton(enabled=!busy&&transfer?.working!=true,onClick={localRemoval=true;confirmRemoval=true}){Text("Forget locally / Re-pair")}
                        }
                    }
                }
                if(busy||discovering) LinearProgressIndicator(Modifier.fillMaxWidth())
                if(status.isNotBlank() && status!="Done" && status!="Connected securely"){
                    Surface(shape=RoundedCornerShape(12.dp),color=colors.surfaceVariant){
                        Text(status,Modifier.fillMaxWidth().padding(12.dp),style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                    }
                }
                if(client==null){
                    RemoteCard031{
                        Text("Pair your computer",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                        Text("On your PC, open Options > Remote > Pair a device.",style=MaterialTheme.typography.bodyMedium,color=colors.onSurfaceVariant)
                        Button(enabled=!busy&&!discovering,onClick={scanner.launch(com.journeyapps.barcodescanner.ScanOptions().apply{setDesiredBarcodeFormats(com.journeyapps.barcodescanner.ScanOptions.QR_CODE);setPrompt("Scan DDownloader PC pairing QR");setBeepEnabled(false);setOrientationLocked(false)})},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(12.dp)){Text("Scan QR code")}
                        OutlinedButton(enabled=!busy&&!discovering,onClick={
                            discovering=true;nearby=emptyList();status="Looking for PCs with Pair with DDM open…"
                            scope.launch{
                                try{
                                    nearby=discover031()
                                    status=if(nearby.isEmpty())"No devices found. Enable LAN Boost and open Pair with DDM on the PC, or scan its QR." else "Choose a PC, then open Pair a device on it for the eight-digit code."
                                }catch(e:CancellationException){throw e}catch(e:Exception){status="Discovery unavailable. Use QR or manual pairing."}
                                finally{discovering=false}
                            }
                        },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(12.dp)){Text(if(discovering)"Searching…" else "Find nearby PCs")}
                        nearby.forEach{pc->
                            OutlinedButton(enabled=!busy,onClick={base=pc.address;code="";fingerprint="";inspectCertificate(pc.address)},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(12.dp)){
                                Column(Modifier.fillMaxWidth().padding(vertical=4.dp)){
                                    Text(pc.name,fontWeight=FontWeight.SemiBold)
                                    Text(pc.address,style=MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    RemoteCard031{
                        Text("Verify & connect",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                        Text("Scan a fresh PC pairing QR, or verify its fingerprint and enter the eight-digit code.",style=MaterialTheme.typography.bodyMedium,color=colors.onSurfaceVariant)
                        if(base!="https://"){
                            Text(base,style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                        }
                        RemoteChip031(if(fingerprint.isEmpty()) "Certificate required" else "Fingerprint ready",false)
                        OutlinedTextField(code,{code=it},enabled=!busy,label={Text("8-digit pairing code")},visualTransformation=PasswordVisualTransformation(),singleLine=true,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(12.dp))
                        Button(enabled=!busy&&!discovering&&base!="https://"&&code.isNotBlank(),onClick={
                            val address=try{remoteAddress031(base)}catch(e:Exception){status=remoteFailure031(e);return@Button}
                            val pin=remotePin031(fingerprint)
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
                        },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(12.dp)){Text("Pair PC")}
                        HorizontalDivider()
                        TextButton(onClick={manual=!manual},modifier=Modifier.fillMaxWidth()){Text(if(manual) "Hide manual pairing" else "Manual pairing options")}
                        if(manual){
                            OutlinedTextField(base,{base=it;fingerprint=""},enabled=!busy,label={Text("PC address or IP:port")},singleLine=true,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(12.dp))
                            OutlinedButton(enabled=!busy,onClick={inspectCertificate(base.trim().trimEnd('/'))},modifier=Modifier.fillMaxWidth()){Text("Read PC certificate")}
                            OutlinedTextField(fingerprint,{fingerprint=it},enabled=!busy,label={Text("SHA-256 fingerprint")},supportingText={Text("Paste the full SHA-256 from PC Options > Remote. No certificate installation needed.")},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(12.dp))
                        }
                    }
                }else{
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        listOf("Files","PC downloads","History").forEach{item->FilterChip(selected=panel==item,onClick={panel=item},label={Text(item)})}
                    }
                    if(transfer!=null&&transfer.working&&panel!="Files")RemoteCard031{
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(transfer.status.ifBlank{"Transfer in progress"},style=MaterialTheme.typography.bodySmall)
                        TextButton(onClick={panel="Files"}){Text("View transfer")}
                    }
                    when(panel){
                        "PC downloads" -> {
                    RemoteCard031{
                        Text("Send a download",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                        Text("Add a link to your PC's download queue.",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                        OutlinedTextField(link,{link=it},enabled=!busy,label={Text("Download URL")},placeholder={Text("https://…")},singleLine=true,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(12.dp))
                        Button(enabled=!busy&&link.isNotBlank(),onClick={val url=link.trim();run{val u=URL(url);require(u.protocol=="https"||u.protocol=="http");val result=client.api("add",JSONObject().put("url",url).put("category","").put("queue","").put("start",true));require(!result.optBoolean("video")){"Choose video options on PC"};withContextMain031{link=""}}},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(12.dp)){Text("Send link to PC")}
                    }
                    Text("PC downloads",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                    if(downloads.isEmpty()) RemoteCard031{
                        Text("No downloads loaded",fontWeight=FontWeight.Medium)
                        Text("Downloads from your PC will appear here.",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                    }
                    downloads.forEach{x->
                        val state=x.optString("status")
                        val size=x.optLong("size")
                        val done=x.optLong("downloaded")
                        val progress=if(size>0)(done.toDouble()/size).toFloat().coerceIn(0f,1f) else if(state=="Complete")1f else 0f
                        RemoteCard031{
                            Text(x.optString("file"),style=MaterialTheme.typography.bodyLarge,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis)
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                RemoteChip031(state.ifBlank{"Unknown"},state=="Complete"||state=="Downloading")
                                Spacer(Modifier.weight(1f))
                                Text((progress*100).toInt().toString()+"%",style=MaterialTheme.typography.labelLarge)
                            }
                            LinearProgressIndicator(progress={progress},modifier=Modifier.fillMaxWidth().height(6.dp))
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                Text(android.text.format.Formatter.formatShortFileSize(context,done)+if(size>0) " / "+android.text.format.Formatter.formatShortFileSize(context,size) else "",modifier=Modifier.weight(1f),style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                                if(state!="Complete") OutlinedButton(enabled=!busy,onClick={run{client.api("act",JSONObject().put("action",if(state=="Downloading")"pause" else "start").put("ids",JSONArray().put(x.get("id"))))}}){Text(if(state=="Downloading")"Pause" else "Start")}
                            }
                        }
                    }
                        }
                        "History" -> RemoteCard031{
                            Text("Transfer history",style=MaterialTheme.typography.titleMedium)
                            if(transfer==null||transfer.history.isEmpty())Text("Completed file transfers appear here.",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                            transfer?.history?.forEach{entry->Text(entry);HorizontalDivider(color=colors.outlineVariant)}
                            if(transfer!=null&&transfer.history.isNotEmpty())TextButton(onClick={transfer.clearHistory()}){Text("Clear history")}
                        }
                        else -> if(transfer!=null){
                            RemoteCard031{
                                Row(verticalAlignment=Alignment.CenterVertically){
                                    Icon(Icons.Default.UploadFile,null,tint=colors.primary)
                                    Spacer(Modifier.width(10.dp))
                                    Text("Send to PC",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                                }
                                RemoteChip031(if(!connected)"Checking connection" else if(!supportReceive)"Windows update required" else if(approved)"Approved · ${((receive?.optLong("seconds",0L)?:0L)+59)/60} min" else "Waiting for PC approval",approved)
                                if(!approved)Text("On your PC: Options > Remote, select this phone, then Allow receiving.",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                                else Text("Select local files. Up to 512 MiB each, 1 GiB per approval.",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                                OutlinedButton(enabled=!transfer.working&&approved&&connected,onClick={chooseFiles.launch(arrayOf("*/*"))},modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.FolderOpen,null);Spacer(Modifier.width(8.dp));Text("Choose files")}
                                transfer.uploads.forEach{row->
                                    Text(row.name,style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                                    LinearProgressIndicator(progress={if(row.done)1f else VisualRules.fraction(row.offset,row.size)},modifier=Modifier.fillMaxWidth().height(5.dp))
                                    Text(if(row.done)"Received by PC" else "${VisualRules.bytes(row.offset)} / ${VisualRules.bytes(row.size)}"+if(row.rate>0)"  ·  "+VisualRules.bytes(row.rate)+"/s" else "",style=MaterialTheme.typography.bodySmall)
                                }
                                Button(enabled=!transfer.working&&approved&&connected&&transfer.uploads.any{!it.done},onClick={transfer.send()},modifier=Modifier.fillMaxWidth()){
                                    Text(if(transfer.uploads.any{!it.done&&it.id!=null})"Resume sending" else "Send selected files")
                                }
                                if(!transfer.working&&transfer.uploads.any{!it.done})TextButton(onClick={transfer.discardUploads()}){Text("Clear pending sends")}
                            }
                            RemoteCard031{
                                Row(verticalAlignment=Alignment.CenterVertically){
                                    Icon(Icons.Default.Download,null,tint=colors.primary)
                                    Spacer(Modifier.width(10.dp))
                                    Text("Receive from PC",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                                }
                                Text("On your computer, select this phone and Send files. Received files appear in Files.",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                                if(files.isEmpty())Text("No incoming offers",style=MaterialTheme.typography.bodyMedium)
                                files.forEach{x->
                                    HorizontalDivider(color=colors.outlineVariant)
                                    val current=transfer.incoming?.takeIf{it.id==x.optString("id")}
                                    val saved=x.optString("id") in transfer.received
                                    Text(x.optString("name"),style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                                    Text(VisualRules.bytes(x.optLong("size")),style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                                    if(current!=null&&!saved){
                                        LinearProgressIndicator(progress={VisualRules.fraction(current.offset,current.size)},modifier=Modifier.fillMaxWidth().height(5.dp))
                                        Text(VisualRules.bytes(current.offset)+" / "+VisualRules.bytes(current.size)+if(current.rate>0)" · "+VisualRules.bytes(current.rate)+"/s" else "",style=MaterialTheme.typography.bodySmall)
                                    }
                                    OutlinedButton(enabled=!transfer.working&&connected,onClick={transfer.receive(x)},modifier=Modifier.fillMaxWidth()){
                                        Text(if(saved)"Done · acknowledge" else if(current!=null&&current.offset>0)"Resume receive" else "Receive file")
                                    }
                                }
                                if(transfer.incoming?.saved==false&&!transfer.working)TextButton(onClick={transfer.discardReceive()}){Text("Discard partial receive")}
                            }
                            if(transfer.status.isNotBlank())RemoteCard031{
                                if(transfer.working)LinearProgressIndicator(Modifier.fillMaxWidth())
                                Text(transfer.status,style=MaterialTheme.typography.bodyMedium)
                                if(transfer.working){TextButton(onClick={transfer.pause()}){Text("Pause transfer")};Text("Keep DDownloader running while files transfer.",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)}
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            }
        }
    }
}
private fun withContextMain031(block:()->Unit){android.os.Handler(android.os.Looper.getMainLooper()).post(block)}

@Composable private fun RemoteCard031(content:@Composable ColumnScope.()->Unit){
    OutlinedCard(modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp),colors=CardDefaults.outlinedCardColors(containerColor=MaterialTheme.colorScheme.surface)){
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
    }
}
@Composable private fun RemoteChip031(label:String,active:Boolean){
    val colors=MaterialTheme.colorScheme
    Surface(shape=RoundedCornerShape(20.dp),color=if(active)colors.secondaryContainer else colors.surfaceVariant){
        Text(label,Modifier.padding(horizontal=10.dp,vertical=5.dp),style=MaterialTheme.typography.labelSmall,color=if(active)colors.onSecondaryContainer else colors.onSurfaceVariant)
    }
}
@Composable private fun RemoteStat031(label:String,value:String,modifier:Modifier){
    OutlinedCard(modifier=modifier,shape=RoundedCornerShape(12.dp)){
        Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
            Text(value,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
            Text(label,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
        }
    }
}
