from pathlib import Path
import shutil
root=next(Path('source').rglob('MainActivity.kt')).parent
path=root/'RemoteConnect031.kt'
s=path.read_text()
def edit(old,new):
    global s
    assert s.count(old)==1,(old[:140],s.count(old))
    s=s.replace(old,new,1)
edit('internal class Remote031(val base: String, val pin: String, val token: String = "") {', '''internal class Remote031(base: String, val pin: String, val token: String = "", val deviceId: String = "") {
    @Volatile var base: String = base
        private set
    // Call only after the same pinned PC has authenticated the saved token at the new address.
    fun relocate(verified: Remote031) {
        require(verified.pin == pin && verified.token == token && verified.deviceId == deviceId)
        base = verified.base
    }''')
edit('        val u=URL(base+path)\n        require(u.host==URL(base).host && u.port==URL(base).port)', '        val endpoint=base\n        val u=URL(endpoint+path)\n        require(u.host==URL(endpoint).host && u.port==URL(endpoint).port)')
edit('hostnameVerifier=HostnameVerifier{host,_->host==URL(base).host}', 'hostnameVerifier=HostnameVerifier{host,_->host==URL(endpoint).host}')
edit('                    code==401->"Pairing revoked. Forget this PC and pair again."', '''                    PairingRulesPhase1.credentialRejected(code,error)->"PC does not recognize the saved pairing. Retrying securely; no new pairing has been created."
                    error=="pairing-storage-unavailable"->"PC pairing storage is unavailable. Reconnecting when it is ready."
                    error=="installation-conflict"->"Saved installation conflicts with this PC. Use Repair pairing with a new PC code."
                    code==401->"PC authentication unavailable. Retrying securely."''')
edit('    private const val alias = "ddm_remote_pairing_v1"', '''    private const val alias = "ddm_remote_pairing_v1"
    // Not a credential: a random installation identity; excluded from backup and never reused
    // across an app data reset. Retained when local pairing is deliberately forgotten.
    @Synchronized fun installation(c:Context):String {
        val atomic=android.util.AtomicFile(java.io.File(c.noBackupFilesDir,"connect-installation-v2"))
        if(atomic.baseFile.exists())return atomic.readFully().toString(Charsets.UTF_8).also{
            require(PairingRulesPhase1.validInstallation(it)){"Saved installation identity is invalid"}
        }
        val bytes=ByteArray(32).also{java.security.SecureRandom().nextBytes(it)}
        val id=bytes.joinToString(""){"%02x".format(it.toInt() and 255)}
        val stream=atomic.startWrite()
        try{stream.write(id.toByteArray(Charsets.UTF_8));atomic.finishWrite(stream)}
        catch(e:Exception){atomic.failWrite(stream);throw e}
        return id
    }
    fun authenticate(c:Context,r:Remote031) {
        try {
            val reply=r.api("session",JSONObject().put("installation",installation(c)))
            require(reply.optBoolean("paired") && PairingRulesPhase1.validDeviceId(reply.optString("id"))){"Invalid PC session response"}
            require(r.deviceId.isEmpty() || reply.optString("id")==r.deviceId){"PC pairing identity changed"}
        } catch(e:RemoteHttp102) {
            if(!PairingRulesPhase1.legacyServer(e.statusCode))throw e
            // Older Windows versions have no handshake. Use their authenticated list instead.
            r.api("list")
        }
    }''')
edit('JSONObject().put("address",r.base).put("pin",r.pin).put("token",r.token).toString()', 'JSONObject().put("address",r.base).put("pin",r.pin).put("token",r.token).put("deviceId",r.deviceId).toString()')
edit('return Remote031(j.getString("address"),j.getString("pin"),j.getString("token"))', 'return Remote031(j.getString("address"),j.getString("pin"),j.getString("token"),j.optString("deviceId"))')
edit('    var revoked by remember(client){mutableStateOf(false)}','    var rejected by remember(client){mutableStateOf(false)}')
edit('''        if(client==null||!visible||revoked)return@LaunchedEffect
        var retry=2500L
        while(true){
            if(PerformanceRulesSprint3.poll(visible,busy,transfer?.working==true))try{
                data=withContext(Dispatchers.IO){client.api("list")}
                if(!connected)status=""
                connected=true;retry=2500L
            }catch(e:CancellationException){throw e}catch(e:Exception){
                connected=false;status=remoteFailure031(e)
                if(e is RemoteHttp102&&e.statusCode==401){revoked=true;data=JSONObject();break}
                retry=ConnectQueuePhase6.nextDelay(retry)
            }
            delay(retry)
        }''','''        if(client==null||!visible)return@LaunchedEffect
        var failures=0
        var authenticated=false
        while(true){
            if(PerformanceRulesSprint3.poll(visible,busy,transfer?.working==true))try{
                data=withContext(Dispatchers.IO){
                    if(!authenticated)RemoteSession031.authenticate(context,client)
                    client.api("list")
                }
                authenticated=true
                if(!connected)status=""
                connected=true;rejected=false;failures=0
            }catch(e:CancellationException){throw e}catch(e:Exception){
                connected=false;authenticated=false;status=remoteFailure031(e)
                rejected=e is RemoteHttp102&&(PairingRulesPhase1.credentialRejected(e.statusCode,e.code)||e.code=="installation-conflict")
                data=JSONObject()
                failures=(failures+1).coerceAtMost(3)
            }
            delay(PairingRulesPhase1.retryDelay(failures))
        }''')
edit('    var deviceOptions by remember { mutableStateOf(false) }','    var addressDialog by remember(client){mutableStateOf(false)}\n    var newAddress by remember(client){mutableStateOf(client?.base.orEmpty())}')
edit('RemoteSession031.client=null;data=JSONObject();deviceOptions=false','RemoteSession031.client=null;data=JSONObject()')
edit('    Surface(modifier.fillMaxSize(), color=colors.background){','''    if(addressDialog && client!=null){
        AlertDialog(onDismissRequest={addressDialog=false},title={Text("Reconnect to paired PC")},text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("Enter the current PC address. Your saved pairing and verified certificate will be reused.")
                OutlinedTextField(newAddress,{newAddress=it},singleLine=true,label={Text("PC address")})
            }
        },confirmButton={TextButton(enabled=!busy && transfer?.working!=true,onClick={
            val address=try{remoteAddress031(newAddress)}catch(e:Exception){status=remoteFailure031(e);addressDialog=false;return@TextButton}
            addressDialog=false
            run{
                val candidate=Remote031(address,client.pin,client.token,client.deviceId)
                RemoteSession031.authenticate(context,candidate)
                RemoteSession031.store(context,candidate)
                withContextMain031{client.relocate(candidate);connected=false;rejected=false;refreshTick++}
            }
        }){Text("Connect")}},dismissButton={TextButton(onClick={addressDialog=false}){Text("Cancel")}})
    }
    Surface(modifier.fillMaxSize(), color=colors.background){''')
edit('else if(revoked)"Pairing revoked"','else if(rejected)"Pairing needs attention"')
edit('''                            OutlinedButton(enabled=!busy&&transfer?.working!=true,onClick={revoked=false;refreshTick++},modifier=Modifier.weight(1f)){Text("Refresh")}
                            OutlinedButton(onClick={deviceOptions=!deviceOptions},modifier=Modifier.weight(1f)){Text(if(deviceOptions) "Hide options" else "Device options")}
                        }
                        if(deviceOptions){
                            HorizontalDivider()
                            TextButton(enabled=!busy&&transfer?.working!=true,onClick={localRemoval=false;confirmRemoval=true}){Text("Unpair PC")}
                            TextButton(enabled=!busy&&transfer?.working!=true,onClick={localRemoval=true;confirmRemoval=true}){Text("Forget locally / Re-pair")}
                        }''','''                            OutlinedButton(enabled=!busy&&transfer?.working!=true,onClick={rejected=false;refreshTick++},modifier=Modifier.weight(1f)){Text("Reconnect")}
                            OutlinedButton(enabled=!busy&&transfer?.working!=true,onClick={localRemoval=false;confirmRemoval=true},modifier=Modifier.weight(1f)){Text("Unpair")}
                        }
                        TextButton(enabled=!busy&&transfer?.working!=true,onClick={newAddress=client.base;addressDialog=true}){Text("Change PC address")}
                        if(rejected)TextButton(enabled=!busy&&transfer?.working!=true,onClick={localRemoval=true;confirmRemoval=true}){Text("Repair pairing")}''')
edit('''                                val token=r.api("pair",JSONObject().put("code",pairing).put("name","DDownloader Android")).getString("token")
                                val paired=Remote031(address,pin,token)''','''                                val result=r.api("pair",JSONObject().put("code",pairing).put("name","DDownloader Android").put("installation",RemoteSession031.installation(context)))
                                val token=result.getString("token")
                                val id=result.getString("id")
                                require(PairingRulesPhase1.validDeviceId(id) && token.matches(Regex("[0-9a-f]{64}"))){"Invalid PC pairing response"}
                                val paired=Remote031(address,pin,token,id)''')
# Preserve explicit local forget for unreachable or revoked devices, without silently losing credentials.
edit('if(rejected)TextButton(enabled=!busy&&transfer?.working!=true,onClick={localRemoval=true;confirmRemoval=true}){Text("Repair pairing")}', 'if(!connected)TextButton(enabled=!busy&&transfer?.working!=true,onClick={localRemoval=true;confirmRemoval=true}){Text(if(rejected)"Repair pairing" else "Forget locally")}')
# Migrate from a verified leaf pin to the same PC's long-lived authority. The root is
# delivered through authenticated HTTPS only; a LAN hint never supplies trust material.
edit('internal class Remote031(base: String, val pin: String, val token: String = "", val deviceId: String = "") {',
'''internal class Remote031(base: String, val pin: String, val token: String = "", val deviceId: String = "", authority: String = "") {
    @Volatile var caDer: String = authority
        private set
    fun learnAuthority(value:String) {
        if(value.isBlank() || value=="null")return
        val cert=decodeAuthority(value)
        cert.checkValidity()
        require(cert.basicConstraints>=0){"Invalid PC authority certificate"}
        cert.verify(cert.publicKey)
        require(caDer.isEmpty()||caDer==value){"PC authority changed; verify a new pairing code"}
        caDer=value
    }
    private fun decodeAuthority(value:String):X509Certificate {
        require(value.length in 2..16384 && value.length%2==0 && value.matches(Regex("[0-9a-f]+"))){"Invalid PC authority"}
        val bytes=value.chunked(2).map{it.toInt(16).toByte()}.toByteArray()
        return java.security.cert.CertificateFactory.getInstance("X.509").generateCertificate(bytes.inputStream()) as X509Certificate
    }
    fun authorityId():String?=caDer.takeIf{it.isNotEmpty()}?.let{digest031(decodeAuthority(it).encoded)}
    private fun authorityTrust():X509TrustManager {
        val keyStore=java.security.KeyStore.getInstance(java.security.KeyStore.getDefaultType()).apply{
            load(null,null);setCertificateEntry("ddownloader-paired-pc",decodeAuthority(caDer))
        }
        return TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply{init(keyStore)}.trustManagers.filterIsInstance<X509TrustManager>().single()
    }''')
edit('        require(verified.pin == pin && verified.token == token && verified.deviceId == deviceId)\n        base = verified.base',
'''        require(verified.pin == pin && verified.token == token && verified.deviceId == deviceId)
        learnAuthority(verified.caDer)
        base = verified.base''')
edit('private fun remotePin031(input:String)', 'private fun digest031(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it.toInt() and 255)}\nprivate fun remotePin031(input:String)')
edit('''            val actual=MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString(""){"%02x".format(it.toInt() and 255)}
            if(!MessageDigest.isEqual(actual.toByteArray(),pin.toByteArray()))throw java.security.cert.CertificateException("PC certificate fingerprint mismatch")''','''            val actual=digest031(cert.encoded)
            if(MessageDigest.isEqual(actual.toByteArray(),pin.toByteArray()))return
            if(caDer.isEmpty())throw java.security.cert.CertificateException("PC certificate fingerprint mismatch")
            // PKIX validates the rotated leaf and intermediate against this PC's trusted root.
            authorityTrust().checkServerTrusted(chain,authType)''')
edit('hostnameVerifier=HostnameVerifier{host,_->host==URL(endpoint).host}',
'''hostnameVerifier=HostnameVerifier{host,session->
                host==URL(endpoint).host && runCatching{
                    val leaf=session.peerCertificates.first() as X509Certificate
                    if(digest031(leaf.encoded)==pin)true else caDer.isNotEmpty() &&
                        leaf.subjectAlternativeNames.orEmpty().any{entry->entry.size>=2 && entry[0]==7 && entry[1]==host}
                }.getOrDefault(false)
            }''')
edit('require(r.deviceId.isEmpty() || reply.optString("id")==r.deviceId){"PC pairing identity changed"}',
'''require(r.deviceId.isEmpty() || reply.optString("id")==r.deviceId){"PC pairing identity changed"}
            val before=r.caDer
            r.learnAuthority(reply.optString("ca_der"))
            if(r.caDer!=before)store(c,r)''')
edit('.put("deviceId",r.deviceId).toString()', '.put("deviceId",r.deviceId).put("caDer",r.caDer).toString()')
# The authenticated encrypted file now includes a public root DER; allow its bounded size.
edit('require(bytes.size in 30..16384)', 'require(bytes.size in 30..32768)')
edit('j.getString("token"),j.optString("deviceId"))','j.getString("token"),j.optString("deviceId"),j.optString("caDer"))')
edit('val candidate=Remote031(address,client.pin,client.token,client.deviceId)', 'val candidate=Remote031(address,client.pin,client.token,client.deviceId,client.caDer)')
edit('val paired=Remote031(address,pin,token,id)', 'val paired=Remote031(address,pin,token,id).apply{learnAuthority(result.optString("ca_der"))}')
# Passive bounded LAN address hints. Match the stored root fingerprint, then prove the PC
# still owns that authority and accepts the existing token before replacing the address.
edit('private fun JSONArray?.rows()', '''private suspend fun reconnectAddressPhase1(context:Context,remote:Remote031):Remote031?=withContext(Dispatchers.IO){
    val authority=remote.authorityId()?:return@withContext null
    val addresses=linkedSetOf<String>()
    java.net.DatagramSocket(null).use{socket->
        socket.reuseAddress=true
        socket.bind(java.net.InetSocketAddress(8465))
        socket.soTimeout=350
        val end=android.os.SystemClock.elapsedRealtime()+3400
        val bytes=ByteArray(256)
        while(android.os.SystemClock.elapsedRealtime()<end && addresses.size<4){
            currentCoroutineContext().ensureActive()
            val packet=java.net.DatagramPacket(bytes,bytes.size)
            try{socket.receive(packet)}catch(e:java.net.SocketTimeoutException){continue}
            val ip=packet.address as? java.net.Inet4Address?:continue
            val words=String(packet.data,packet.offset,packet.length,Charsets.UTF_8).trim().split(" ")
            if(words.size!=3||words[0]!="DDM-CONNECT/1"||words[2]!=authority)continue
            val port=words[1].toIntOrNull()?.takeIf{it in 1..65535}?:continue
            val address=runCatching{remoteAddress031("https://${ip.hostAddress}:$port")}.getOrNull()?:continue
            if(address!=remote.base)addresses.add(address)
        }
    }
    for(address in addresses){
        currentCoroutineContext().ensureActive()
        val candidate=Remote031(address,remote.pin,remote.token,remote.deviceId,remote.caDer)
        try{RemoteSession031.authenticate(context,candidate);RemoteSession031.store(context,candidate);return@withContext candidate}
        catch(e:CancellationException){throw e}catch(_:Exception){/* Hint alone never changes trust or address. */}
    }
    null
}
private fun JSONArray?.rows()''')
edit('''                failures=(failures+1).coerceAtMost(3)
            }
            delay(PairingRulesPhase1.retryDelay(failures))''','''                failures=(failures+1).coerceAtMost(3)
                if(!rejected && failures>=2 && !busy && transfer?.working!=true){
                    try{
                        val moved=reconnectAddressPhase1(context,client)
                        if(moved!=null){client.relocate(moved);failures=0;status="Paired PC found. Reconnecting…";continue}
                    }catch(e:CancellationException){throw e}catch(_:Exception){/* Fall back to saved address. */}
                }
            }
            delay(PairingRulesPhase1.retryDelay(failures))''')
path.write_text(s)
shutil.copyfile(Path('patches/PairingRulesPhase1.kt'),root/'PairingRulesPhase1.kt')
test=root.parents[3].parent/'test/java/com/ddownloader/app'
test.mkdir(parents=True,exist_ok=True)
shutil.copyfile(Path('tests/PairingRulesPhase1Test.kt'),test/'PairingRulesPhase1Test.kt')
print('Connect reliability phase 1 applied')
