package com.kvpn.app;

import android.content.Context;
import android.content.pm.*;
import android.os.Build;
import org.json.*;
import javax.net.ssl.HttpsURLConnection;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class AppUpdater {
    public static final String RELEASES="https://github.com/focuseyes1989-debug/kvpn/releases/latest";
    private static final long MAX_APK=100L*1024*1024;
    public static final class Release {
        public final String version,url,digest;public final long size;
        Release(String version,String url,String digest,long size){this.version=version;this.url=url;this.digest=digest;this.size=size;}
    }
    public interface Progress {void changed(int percent);}
    public static Release latest()throws Exception {
        HttpsURLConnection connection=(HttpsURLConnection)new URL("https://api.github.com/repos/focuseyes1989-debug/kvpn/releases/latest").openConnection();
        connection.setConnectTimeout(10000);connection.setReadTimeout(10000);
        connection.setRequestProperty("Accept","application/vnd.github+json");connection.setRequestProperty("User-Agent","K-VPN-Android");
        try{
            int status=connection.getResponseCode();if(status!=200)throw new IOException("Could not check for updates (HTTP "+status+"). Try again later or open GitHub Releases.");
            JSONObject root;
            try(InputStream input=connection.getInputStream()){root=new JSONObject(new String(Streams.read(input,262144),StandardCharsets.UTF_8));}
            if(root.optBoolean("draft")||root.optBoolean("prerelease"))throw new IOException("No stable release is available.");
            String version=root.getString("tag_name");UpdatePolicy.compareVersions(version,BuildConfig.VERSION_NAME);
            JSONArray assets=root.getJSONArray("assets");
            for(int i=0;i<assets.length();i++){
                JSONObject asset=assets.getJSONObject(i);String name=asset.optString("name"),url=asset.optString("browser_download_url"),digest=asset.optString("digest");long size=asset.optLong("size");
                if(name.endsWith(".apk")&&"uploaded".equals(asset.optString("state"))&&UpdatePolicy.validAssetUrl(url)&&UpdatePolicy.validDigest(digest)&&size>0&&size<=MAX_APK)
                    return new Release(version,url,digest.substring(7).toLowerCase(Locale.ROOT),size);
            }
            throw new IOException("No verified APK is available. Open GitHub Releases to view this release.");
        }finally{connection.disconnect();}
    }
    public static File apkFile(Context context){return new File(new File(context.getCacheDir(),"updates"),"K-VPN-update.apk");}
    public static File download(Context context,Release release,Progress progress,AtomicBoolean canceled)throws Exception {
        File output=apkFile(context);File directory=output.getParentFile();
        if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("Cannot create update folder.");
        if(output.isFile()&&output.length()==release.size&&digest(output).equals(release.digest)){validateApk(context,output);return output;}
        File partial=new File(directory,"download.part"),metadata=new File(directory,"download.meta");
        String identity=release.url+"\n"+release.digest+"\n"+release.size;
        String saved="";if(metadata.isFile())try(InputStream in=new FileInputStream(metadata)){saved=new String(Streams.read(in,4096),StandardCharsets.UTF_8);}
        if(!identity.equals(saved)||partial.length()>release.size){if(partial.exists()&&!partial.delete())throw new IOException("Cannot reset update download.");}
        try(OutputStream out=new FileOutputStream(metadata)){out.write(identity.getBytes(StandardCharsets.UTF_8));}
        IOException failure=null;
        for(int attempt=0;attempt<4;attempt++){
            if(canceled.get())throw new InterruptedIOException("Update download canceled.");
            try{
                if(partial.length()<release.size)downloadPart(partial,release,progress,canceled);
                if(canceled.get())throw new InterruptedIOException("Update download canceled.");
                if(partial.length()!=release.size||!digest(partial).equals(release.digest)){
                    partial.delete();throw new IOException("APK checksum verification failed. Retrying a fresh download.");
                }
                validateApk(context,partial);
                if(output.exists()&&!output.delete())throw new IOException("Cannot replace the previous download.");
                if(!partial.renameTo(output))throw new IOException("Cannot save the update APK.");
                metadata.delete();return output;
            }catch(IOException error){failure=error;if(canceled.get())throw new InterruptedIOException("Update download canceled.");}
        }
        throw new IOException("Download interrupted. Tap Download & install again to resume the saved download. "+(failure==null?"":failure.getMessage()),failure);
    }
    private static void downloadPart(File partial,Release release,Progress progress,AtomicBoolean canceled)throws Exception {
        long offset=partial.length();URL location=new URL(release.url);HttpsURLConnection connection=null;
        try{for(int redirects=0;redirects<8;redirects++){
            String host=location.getHost();
            if(!"https".equals(location.getProtocol())||!(host.equals("github.com")||host.endsWith(".githubusercontent.com")))throw new IOException("Update download destination is not trusted.");
            connection=(HttpsURLConnection)location.openConnection();connection.setInstanceFollowRedirects(false);connection.setConnectTimeout(60000);connection.setReadTimeout(120000);connection.setRequestProperty("User-Agent","K-VPN-Android");connection.setRequestProperty("Accept-Encoding","identity");
            if(offset>0)connection.setRequestProperty("Range","bytes="+offset+"-");
            int status=connection.getResponseCode();
            if(status==301||status==302||status==303||status==307||status==308){String next=connection.getHeaderField("Location");if(next==null)throw new IOException("Invalid download redirect.");location=new URL(location,next);connection.disconnect();connection=null;continue;}
            if(status!=200&&status!=206)throw new IOException("APK download failed (HTTP "+status+").");
            if(status==206&&!UpdatePolicy.validContentRange(connection.getHeaderField("Content-Range"),offset,release.size))throw new IOException("Invalid resumed download range.");
            if(status==200)offset=0;long total=offset;int count,last=-1;byte[] buffer=new byte[32768];
            progress.changed((int)(total*100/release.size));
            try(InputStream input=connection.getInputStream();OutputStream out=new FileOutputStream(partial,offset>0)){
                while((count=input.read(buffer))!=-1){
                    if(canceled.get())throw new InterruptedIOException("Update download canceled.");
                    total+=count;if(total>release.size||total>MAX_APK)throw new IOException("APK size does not match the release.");
                    out.write(buffer,0,count);int percent=(int)(100*total/release.size);if(percent!=last){progress.changed(percent);last=percent;}
                }
            }
            if(total!=release.size)throw new IOException("The download is incomplete.");return;
        }throw new IOException("Too many download redirects.");}finally{if(connection!=null)connection.disconnect();}
    }
    @SuppressWarnings("deprecation") public static void validateApk(Context context,File file)throws Exception {
        PackageManager manager=context.getPackageManager();int flags=PackageManager.GET_SIGNATURES;
        if(Build.VERSION.SDK_INT>=28)flags|=PackageManager.GET_SIGNING_CERTIFICATES;
        PackageInfo installed=manager.getPackageInfo(context.getPackageName(),flags),candidate=manager.getPackageArchiveInfo(file.getAbsolutePath(),flags);
        if(candidate==null||!context.getPackageName().equals(candidate.packageName))throw new IOException("The downloaded file is not a K VPN update.");
        long currentCode=Build.VERSION.SDK_INT>=28?installed.getLongVersionCode():installed.versionCode;
        long nextCode=Build.VERSION.SDK_INT>=28?candidate.getLongVersionCode():candidate.versionCode;
        if(nextCode<=currentCode)throw new IOException("This APK is not newer than the installed app.");
        if(!certificates(installed).equals(certificates(candidate)))throw new IOException("APK signing certificate does not match K VPN. Update blocked.");
    }
    @SuppressWarnings("deprecation") private static Set<String> certificates(PackageInfo info)throws Exception {
        Signature[] signatures=info.signatures;
        if(Build.VERSION.SDK_INT>=28&&info.signingInfo!=null)signatures=info.signingInfo.getApkContentsSigners();
        if(signatures==null||signatures.length==0)throw new IOException("Cannot verify the APK signing certificate.");
        Set<String> result=new HashSet<>();for(Signature signature:signatures)result.add(hex(MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())));return result;
    }
    private static String digest(File file)throws Exception {
        MessageDigest hash=MessageDigest.getInstance("SHA-256");byte[] buffer=new byte[32768];int count;
        try(InputStream input=new FileInputStream(file)){while((count=input.read(buffer))!=-1)hash.update(buffer,0,count);}return hex(hash.digest());
    }
    private static String hex(byte[] data){StringBuilder value=new StringBuilder(data.length*2);for(byte b:data)value.append(String.format(Locale.ROOT,"%02x",b&255));return value.toString();}
}
