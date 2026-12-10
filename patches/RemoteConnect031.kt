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
            if(code !in 200..299){
                val reason=when(code){
                    401->"Pairing revoked. Forget this PC and pair again."
                    403->if(path=="pair")"Pairing code rejected. Open Pair a device on PC and check the code." else "PC refused this request."
                    410->"Pairing code expired. Create a new code on PC."
                    429->"Too many attempts. Wait briefly and use a fresh pairing code."
                    421->"PC address not recognized. Use the address shown in Options > Remote."
                    503->"PC remote service not ready. Check Remote settings."
                    else->"PC returned HTTP $code"
                }
                throw java.io.IOException(reason)
            }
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
            if(!busy)try{data=withContext(Dispatchers.IO){client.api("list")};status="Connected securely";retry=2500L}catch(e:CancellationException){throw e}catch(e:Exception){status=remoteFailure031(e);retry=(retry*2).coerceAtMost(30000L)}
            delay(retry)
        }
    }
    androidx.activity.compose.BackHandler{onClose()}
    var manual by remember { mutableStateOf(false) }
    var deviceOptions by remember { mutableStateOf(false) }
    var confirmRemoval by remember { mutableStateOf(false) }
    var localRemoval by remember { mutableStateOf(false) }
    val connected = client != null && status == "Connected securely"
    val colors = MaterialTheme.colorScheme
    val downloads = data.optJSONArray("downloads").rows()
    val files = data.optJSONArray("sent").rows()
    if(confirmRemoval && client != null){
        AlertDialog(
            onDismissRequest={confirmRemoval=false},
            title={Text(if(localRemoval) "Forget this PC?" else "Unpair this PC?")},
            text={Text(if(localRemoval) "Remove the saved pairing from this phone. Revoke access on the PC if needed." else "Revoke this phone's pairing on the PC and remove it from this phone.")},
            confirmButton={TextButton(enabled=!busy,onClick={
                confirmRemoval=false
                val local=localRemoval
                run{
                    if(!local) client.api("forget",JSONObject())
                    RemoteSession031.clear(context)
                    withContextMain031{RemoteSession031.client=null;data=JSONObject();deviceOptions=false}
                }
            }){Text(if(localRemoval) "Forget" else "Unpair")}},
            dismissButton={TextButton(onClick={confirmRemoval=false}){Text("Cancel")}}
        )
    }
    Surface(Modifier.fillMaxSize(), color=colors.background){
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)){
            Surface(color=colors.surface, tonalElevation=1.dp){
                Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
                    TextButton(onClick=onClose,contentPadding=PaddingValues(horizontal=8.dp,vertical=12.dp)){Text("‹ Back")}
                    Column(Modifier.weight(1f).padding(start=8.dp)){
                        Text("Remote Connect",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
                        Text("DDownloader for PC",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                RemoteCard031{
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                        Surface(shape=RoundedCornerShape(14.dp),color=colors.surfaceVariant){
                            Box(Modifier.size(48.dp),contentAlignment=Alignment.Center){
                                Text("PC",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,color=colors.onSurfaceVariant)
                            }
                        }
                        Column(Modifier.weight(1f)){
                            Text(if(client==null) "Connect your computer" else "Your paired computer",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                            Text(client?.base ?: "Same private Wi-Fi network",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                        }
                    }
                    RemoteChip031(if(client==null) "Not paired" else if(connected) "Connected securely" else "Paired · checking connection",connected)
                    if(client!=null){
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            OutlinedButton(enabled=!busy,onClick={run{val d=client.api("list");withContextMain031{data=d}}},modifier=Modifier.weight(1f)){Text("Refresh")}
                            OutlinedButton(onClick={deviceOptions=!deviceOptions},modifier=Modifier.weight(1f)){Text(if(deviceOptions) "Hide options" else "Device options")}
                        }
                        if(deviceOptions){
                            HorizontalDivider()
                            TextButton(enabled=!busy,onClick={localRemoval=false;confirmRemoval=true}){Text("Unpair PC")}
                            TextButton(enabled=!busy,onClick={localRemoval=true;confirmRemoval=true}){Text("Forget locally / Re-pair")}
                        }
                    }
                }
                if(busy||discovering) LinearProgressIndicator(Modifier.fillMaxWidth())
                if(status.isNotBlank() && !connected && status!="Done"){
                    Surface(shape=RoundedCornerShape(12.dp),color=colors.surfaceVariant){
                        Text(status,Modifier.fillMaxWidth().padding(12.dp),style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                    }
                }
                if(client==null){
                    RemoteCard031{
                        Text("1. Pair your PC",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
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
                        Text("2. Verify & finish",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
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
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        RemoteStat031("Downloads",downloads.size.toString(),Modifier.weight(1f))
                        RemoteStat031("Active",downloads.count{it.optString("status")=="Downloading"}.toString(),Modifier.weight(1f))
                        RemoteStat031("Received",files.size.toString(),Modifier.weight(1f))
                    }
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
                    Text("Files sent from PC",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                    if(files.isEmpty()) RemoteCard031{
                        Text("No incoming files",fontWeight=FontWeight.Medium)
                        Text("On PC, choose Send to > Phone.",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                    }
                    files.forEach{x->
                        RemoteCard031{
                            Text(x.optString("name"),fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis)
                            Text(android.text.format.Formatter.formatShortFileSize(context,x.optLong("size")),style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                            OutlinedButton(enabled=!busy&&offered==null,onClick={offered=x;save.launch(x.optString("name","file").substringAfterLast('/').substringAfterLast('\\'))},modifier=Modifier.fillMaxWidth()){Text("Save file")}
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
private fun withContextMain031(block:()->Unit){android.os.Handler(android.os.Looper.getMainLooper()).post(block)}

@Composable private fun RemoteCard031(content:@Composable ColumnScope.()->Unit){
    OutlinedCard(modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp),colors=CardDefaults.outlinedCardColors(containerColor=MaterialTheme.colorScheme.surface)){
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
