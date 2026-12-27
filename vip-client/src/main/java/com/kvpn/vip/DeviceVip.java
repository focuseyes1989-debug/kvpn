package com.kvpn.vip;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.*;
import java.security.spec.ECGenParameterSpec;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import javax.net.ssl.*;

/** Installation-bound identity. Neither the EC signing key nor AES storage key is exportable. */
public final class DeviceVip {
    public static final class ApiException extends IOException {public final int status;public ApiException(int status,String message){super(message);this.status=status;}}
    private static final String ID="kvpn.vip.device.v3", AES="kvpn.vip.storage.v2";
    private final File file;private final Context context;
    public interface Protect { boolean socket(Socket socket) throws Exception; }
    public DeviceVip(Context context){this(context,"device-vip");}
    public DeviceVip(Context context,String slot){if(!Arrays.asList("device-vip","device-lightway","device-openvpn","device-psiphon").contains(slot))throw new IllegalArgumentException("Invalid VIP storage slot");this.context=context.getApplicationContext();file=new File(context.getNoBackupFilesDir(),slot+".enc");}
    private KeyStore keys()throws Exception{KeyStore k=KeyStore.getInstance("AndroidKeyStore");k.load(null);return k;}
    private synchronized PrivateKey identity()throws Exception{
        KeyStore k=keys();if(!k.containsAlias(ID)){
            KeyPairGenerator g=KeyPairGenerator.getInstance("EC","AndroidKeyStore");
            g.initialize(new KeyGenParameterSpec.Builder(ID,KeyProperties.PURPOSE_SIGN|KeyProperties.PURPOSE_VERIFY)
                .setAlgorithmParameterSpec(new ECGenParameterSpec("secp256r1")).setDigests(KeyProperties.DIGEST_NONE,KeyProperties.DIGEST_SHA256).build());g.generateKeyPair();
        }return (PrivateKey)keys().getKey(ID,null);
    }
    private SecretKey aes()throws Exception{
        KeyStore k=keys();if(!k.containsAlias(AES)){KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");g.init(new KeyGenParameterSpec.Builder(AES,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());g.generateKey();}
        return (SecretKey)keys().getKey(AES,null);
    }
    public boolean exists(){return file.isFile();}
    public synchronized void save(JSONObject data)throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,aes());
        // The UI and :free service can refresh concurrently. A unique temporary
        // inode plus atomic rename prevents their encrypted writes interleaving.
        java.nio.file.Path temp=file.toPath().resolveSibling(file.getName()+"."+UUID.randomUUID()+".tmp");
        try{try(FileOutputStream out=new FileOutputStream(temp.toFile())){out.write(c.getIV());out.write(c.doFinal(data.toString().getBytes(StandardCharsets.UTF_8)));out.getFD().sync();}
            java.nio.file.Files.move(temp,file.toPath(),java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }finally{java.nio.file.Files.deleteIfExists(temp);}
    }
    public synchronized JSONObject load()throws Exception{
        byte[] all=java.nio.file.Files.readAllBytes(file.toPath());if(all.length<28||all.length>65536)throw new IOException("Invalid VIP storage.");
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,aes(),new GCMParameterSpec(128,Arrays.copyOf(all,12)));
        return new JSONObject(new String(c.doFinal(Arrays.copyOfRange(all,12,all.length)),StandardCharsets.UTF_8));
    }
    private static byte[] der(int tag,byte[]... values)throws IOException{
        ByteArrayOutputStream body=new ByteArrayOutputStream();for(byte[] v:values)body.write(v);byte[] b=body.toByteArray();ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(tag);
        if(b.length<128)out.write(b.length);else{int n=b.length>65535?3:b.length>255?2:1;out.write(128|n);for(int i=n-1;i>=0;i--)out.write(b.length>>(8*i));}out.write(b);return out.toByteArray();
    }
    public String csr()throws Exception{
        PrivateKey key=identity();byte[] pub=keys().getCertificate(ID).getPublicKey().getEncoded();
        byte[] info=der(48,new byte[]{2,1,0},der(48),pub,der(160));Signature s=Signature.getInstance("SHA256withECDSA");s.initSign(key);s.update(info);
        byte[] signature=s.sign(),bits=new byte[signature.length+1];System.arraycopy(signature,0,bits,1,signature.length);
        byte[] request=der(48,info,new byte[]{48,10,6,8,42,(byte)134,72,(byte)206,61,4,3,2},der(3,bits));
        return "-----BEGIN CERTIFICATE REQUEST-----\n"+Base64.getMimeEncoder(64,new byte[]{10}).encodeToString(request)+"\n-----END CERTIFICATE REQUEST-----\n";
    }
    public static JSONObject activation(String value)throws Exception{
        URI u=new URI(value.trim());if(!"kvip".equals(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||u.getFragment()!=null||!"/".equals(u.getPath())||u.getPort()<1)throw new IOException("Import a K VPN device activation key (kvip://).");
        Map<String,String> q=new HashMap<>();for(String pair:Objects.requireNonNull(u.getRawQuery()).split("&")){String[] v=pair.split("=",2);if(v.length!=2||q.put(v[0],URLDecoder.decode(v[1],"UTF-8"))!=null)throw new IOException("Invalid activation key.");}
        if(q.size()!=2||!q.getOrDefault("pin","").matches("[a-f0-9]{64}")||!q.getOrDefault("token","").matches("[A-Za-z0-9_-]{32,128}"))throw new IOException("Invalid activation key.");
        return new JSONObject().put("host",u.getHost()).put("api_port",u.getPort()).put("pin",q.get("pin")).put("token",q.get("token"));
    }
    public JSONObject activate(String uri,String requiredRole,Protect protect)throws Exception{
        JSONObject bootstrap=activation(uri);JSONObject result=request(bootstrap,"POST","/v1/activate",new JSONObject().put("token",bootstrap.getString("token")).put("csr",csr()).put("device",android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL),protect);
        validate(result,bootstrap,requiredRole);String expected=file.getName().equals("device-psiphon.enc")?"psiphon":file.getName().equals("device-openvpn.enc")?"openvpn_udp":file.getName().equals("device-lightway.enc")?"lightway":"vless";if("client".equals(requiredRole)&&!expected.equals(result.getJSONObject("license").optString("protocol","vless")))throw new IOException("Import this key in the matching VIP or Lightway page.");save(result);return result;
    }
    private void validate(JSONObject result,JSONObject expected,String role)throws Exception{
        if(result.optInt("version")!=2||!role.equals(result.optString("role"))||!expected.getString("host").equals(result.getString("host"))||!expected.getString("pin").equals(result.getString("pin"))||expected.getInt("api_port")!=result.getInt("api_port"))throw new IOException("Unexpected VIP server response.");
        X509Certificate cert=certificates(result)[0];if(!Arrays.equals(cert.getPublicKey().getEncoded(),keys().getCertificate(ID).getPublicKey().getEncoded()))throw new IOException("VIP certificate belongs to another device.");cert.checkValidity();
    }
    public JSONObject refresh(Protect protect)throws Exception{
        JSONObject old=load(),result=request(old,"GET","/v1/me",null,protect);validate(result,old,old.getString("role"));if(!result.getJSONObject("license").optString("protocol","vless").equals(old.getJSONObject("license").optString("protocol","vless")))throw new IOException("VIP protocol identity changed.");
        if(certificates(result)[0].getNotAfter().getTime()-System.currentTimeMillis()<14L*86400000L){result=request(result,"POST","/v1/renew",new JSONObject().put("csr",csr()),protect);validate(result,old,old.getString("role"));}
        save(result);return result;
    }
    private X509Certificate[] certificates(JSONObject config)throws Exception{
        Collection<? extends java.security.cert.Certificate> c=CertificateFactory.getInstance("X.509").generateCertificates(new ByteArrayInputStream(config.getString("certificate").getBytes(StandardCharsets.US_ASCII)));
        if(c.isEmpty())throw new IOException("Missing device certificate.");return c.toArray(new X509Certificate[0]);
    }
    private SSLContext tls(JSONObject config)throws Exception{
        String pin=config.getString("pin");KeyManager[] managers=null;
        if(config.has("certificate")){
            PrivateKey key=identity();X509Certificate[] chain=certificates(config);
            managers=new KeyManager[]{new X509ExtendedKeyManager(){
                public String[] getClientAliases(String t,Principal[] p){return new String[]{ID};}
                public String chooseClientAlias(String[] t,Principal[] p,Socket s){return ID;}
                public String chooseEngineClientAlias(String[] t,Principal[] p,SSLEngine e){return ID;}
                public X509Certificate[] getCertificateChain(String a){return chain;}
                public PrivateKey getPrivateKey(String a){return key;}
                public String[] getServerAliases(String t,Principal[] p){return null;}
                public String chooseServerAlias(String t,Principal[] p,Socket s){return null;}
            }};
        }
        TrustManager trust=new X509TrustManager(){public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}public void checkClientTrusted(X509Certificate[] c,String a)throws CertificateException{throw new CertificateException("Client only.");}
            public void checkServerTrusted(X509Certificate[] c,String a)throws CertificateException{try{if(c.length==0)throw new CertificateException("Missing server certificate.");c[0].checkValidity();byte[] hash=MessageDigest.getInstance("SHA-256").digest(c[0].getPublicKey().getEncoded());StringBuilder hex=new StringBuilder();for(byte b:hash)hex.append(String.format(Locale.ROOT,"%02x",b&255));if(!MessageDigest.isEqual(hex.toString().getBytes(StandardCharsets.US_ASCII),pin.getBytes(StandardCharsets.US_ASCII)))throw new CertificateException("VIP server identity changed. Contact the administrator.");}catch(CertificateException e){throw e;}catch(Exception e){throw new CertificateException(e);}}
        };
        SSLContext c=SSLContext.getInstance("TLS");c.init(managers,new TrustManager[]{trust},null);return c;
    }
    public SSLSocket socket(JSONObject config,int port,Protect protect)throws Exception{
        Socket raw=new Socket();try{raw.bind(new InetSocketAddress(0));if(protect!=null){if(!protect.socket(raw))throw new IOException("Could not protect VIP connection.");}else{
            // Management must remain reachable even when it disables this phone's VIP tunnel.
            android.net.ConnectivityManager cm=context.getSystemService(android.net.ConnectivityManager.class);android.net.Network physical=null;
            for(android.net.Network n:cm.getAllNetworks()){android.net.NetworkCapabilities caps=cm.getNetworkCapabilities(n);if(caps!=null&&!caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)&&caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)){physical=n;if(n.equals(cm.getActiveNetwork()))break;}}
            if(physical==null)throw new IOException("No underlying internet network is available.");physical.bindSocket(raw);
        }raw.connect(new InetSocketAddress(config.getString("host"),port),10000);raw.setSoTimeout(15000);
            SSLSocket s=(SSLSocket)tls(config).getSocketFactory().createSocket(raw,config.getString("host"),port,true);
            // Some access networks drop IP-only TLS ClientHello. The pinned server key,
            // not this compatibility SNI, authenticates the endpoint. No Microsoft traffic is sent.
            SSLParameters parameters=s.getSSLParameters();parameters.setServerNames(Collections.singletonList(new SNIHostName("www.microsoft.com")));s.setSSLParameters(parameters);
            s.startHandshake();return s;
        }catch(Exception e){raw.close();throw e;}
    }
    public JSONObject request(JSONObject config,String method,String path,JSONObject body,Protect protect)throws Exception{
        if(!path.matches("/v1/[A-Za-z0-9/_-]+"))throw new IOException("Invalid API path.");
        try(SSLSocket s=socket(config,config.getInt("api_port"),protect)){
            byte[] payload=body==null?new byte[0]:body.toString().getBytes(StandardCharsets.UTF_8);OutputStream out=s.getOutputStream();
            out.write((method+" "+path+" HTTP/1.1\r\nHost: "+config.getString("host")+"\r\nConnection: close\r\nContent-Type: application/json\r\nContent-Length: "+payload.length+"\r\n\r\n").getBytes(StandardCharsets.US_ASCII));out.write(payload);out.flush();
            InputStream in=s.getInputStream();String status=line(in);int code=Integer.parseInt(status.split(" ")[1]);int length=-1;for(int n=0;n<100;n++){String h=line(in);if(h.isEmpty())break;if(h.toLowerCase(Locale.ROOT).startsWith("content-length:"))length=Integer.parseInt(h.substring(15).trim());if(n==99)throw new IOException("Invalid server headers.");}
            if(length<0||length>262144)throw new IOException("Invalid VIP response size.");byte[] bytes=new byte[length];int offset=0;while(offset<length){int got=in.read(bytes,offset,length-offset);if(got<0)throw new EOFException("VIP response interrupted.");offset+=got;}String text=new String(bytes,StandardCharsets.UTF_8);
            if(code<200||code>=300)throw new ApiException(code,text.length()>300?"VIP request rejected ("+code+").":text);
            return new JSONObject(text);
        }
    }
    private static String line(InputStream in)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();for(int n=0;n<8192;n++){int c=in.read();if(c<0)throw new EOFException();if(c==10)return b.toString("US-ASCII").replace("\r","");b.write(c);}throw new IOException("Header too long.");}
}
