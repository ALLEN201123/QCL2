package com.qcl.launcher.auth.microsoft;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.*;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.HttpsURLConnection;

/** Public client, consumer tenant. Never ask a user to enter a Microsoft password in the launcher. */
public final class MsaDeviceCode {
    private static final String BASE="https://login.microsoftonline.com/consumers/oauth2/v2.0/";
    private static final String SCOPE="XboxLive.signin offline_access";
    private static final String DEVICE_GRANT="urn:ietf:params:oauth:grant-type:device_code";
    private final String client;
    private final Transport http;
    private final Timer timer;
    public enum Reason { APP_ID, DENIED, EXPIRED, NO_PROFILE, SERVICE, NETWORK, XBOX, XSTS, MINECRAFT, PROFILE }
    public static final class Failure extends IOException {
        public final Reason reason;
        Failure(Reason reason){super(reason.name());this.reason=reason;}
    }
    public static final class Tokens {
        final String access,refresh;
        Tokens(String access,String refresh){this.access=access;this.refresh=refresh;}
    }
    public static final class DeviceCode {
        public final String userCode,verificationUri;
        private final String deviceCode;
        private final long expires;
        public long remainingMillis(){
            return Math.max(0L, expires - TimeUnit.NANOSECONDS.toMillis(System.nanoTime()));
        }
        private final int interval;
        private DeviceCode(JsonObject data,long now) throws IOException {
            deviceCode=required(data,"device_code");
            userCode=required(data,"user_code");
            verificationUri=required(data,"verification_uri");
            if(!trusted(verificationUri) || !userCode.matches("[A-Za-z0-9 -]{4,20}")) throw new Failure(Reason.SERVICE);
            interval=seconds(data,"interval",5,120);
            expires=now+1000L*seconds(data,"expires_in",0,3600);
        }
    }
    static boolean trusted(String raw) {
        try {
            URI uri=URI.create(raw);
            if(!"https".equalsIgnoreCase(uri.getScheme()) || uri.getUserInfo()!=null
                    || uri.getHost()==null || uri.getPort()!=-1 || uri.getFragment()!=null) return false;
            String host=uri.getHost();
            return "microsoft.com".equalsIgnoreCase(host) || "www.microsoft.com".equalsIgnoreCase(host)
                || "login.microsoftonline.com".equalsIgnoreCase(host) || "login.live.com".equalsIgnoreCase(host)
                || "aka.ms".equalsIgnoreCase(host);
        }catch(RuntimeException e){return false;}
    }
    public static boolean validClient(String id){
        return id!=null && id.matches("(?i)[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}")
            && !id.equals("00000000-0000-0000-0000-000000000000");
    }
    interface Transport { JsonObject post(String endpoint,String fields)throws IOException; }
    interface Timer {long now();void sleep(long ms)throws InterruptedException;}
    public MsaDeviceCode(String client)throws Failure {
        this(client,(url,form)->exchange(url,"application/x-www-form-urlencoded",form,null,true),new Timer(){
            public long now(){return TimeUnit.NANOSECONDS.toMillis(System.nanoTime());}
            public void sleep(long ms)throws InterruptedException{Thread.sleep(ms);}
        });
    }
    MsaDeviceCode(String client,Transport wire,Timer timer)throws Failure {
        if(!validClient(client))throw new Failure(Reason.APP_ID);
        this.client=client;this.http=wire;this.timer=timer;
    }
    static String required(JsonObject data,String key)throws Failure {
        JsonElement value=data.get(key);
        if(value==null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()
                || value.getAsString().trim().isEmpty()) throw new Failure(Reason.SERVICE);
        return value.getAsString();
    }
    private static int seconds(JsonObject data,String key,int fallback,int max)throws Failure{
        try {
            int sec=data.has(key)?Integer.parseInt(data.get(key).getAsString()):fallback;
            if(sec<1 || sec>max)throw new Failure(Reason.SERVICE);
            return sec;
        }catch(RuntimeException invalid){throw new Failure(Reason.SERVICE);}
    }
    private JsonObject form(String path,String...pairs)throws IOException{
        StringBuilder b=new StringBuilder("client_id=").append(client);
        for(int i=0;i<pairs.length;i+=2) b.append('&').append(pairs[i]).append('=')
            .append(URLEncoder.encode(pairs[i+1],"UTF-8"));
        return http.post(BASE+path,b.toString());
    }
    public DeviceCode start() throws IOException {
        JsonObject data=form("devicecode","scope",SCOPE);
        if(data.has("error"))throw failure(data);
        return new DeviceCode(data,timer.now());
    }
    private static Failure failure(JsonObject data)throws Failure{
        switch(required(data,"error")){
            case "access_denied":case "authorization_declined":return new Failure(Reason.DENIED);
            case "expired_token":case "bad_verification_code":case "invalid_grant":return new Failure(Reason.EXPIRED);
            case "invalid_client":case "unauthorized_client":case "invalid_scope":return new Failure(Reason.APP_ID);
            default:return new Failure(Reason.SERVICE);
        }
    }
    public Tokens await(DeviceCode code)throws IOException,InterruptedException{
        long delay=1000L*code.interval;
        int transientFailures=0;
        while(timer.now()<code.expires) {
            long left=code.expires-timer.now();
            if(left<=0)break;
            timer.sleep(Math.min(delay,left));
            if(timer.now()>=code.expires)break;
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            JsonObject result;
            try {
                result=form("token","grant_type",DEVICE_GRANT,"device_code",code.deviceCode);
                transientFailures=0;
            } catch(java.net.SocketTimeoutException | java.net.UnknownHostException | java.net.SocketException transientNetwork) {
                if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                if(++transientFailures>3)throw new Failure(Reason.NETWORK);
                delay=Math.min(60000L,Math.max(delay+1000L,delay*2));
                continue;
            }
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            if(!result.has("error"))return new Tokens(required(result,"access_token"),required(result,"refresh_token"));
            switch(required(result,"error")){
                case "authorization_pending":continue;
                case "slow_down":case "temporarily_unavailable":delay+=5000L;continue;
                default:throw failure(result);
            }
        }
        throw new Failure(Reason.EXPIRED);
    }
    Tokens refresh(String old)throws IOException {
        if(old==null || old.trim().isEmpty())throw new Failure(Reason.EXPIRED);
        JsonObject result=form("token","grant_type","refresh_token","refresh_token",old,"scope",SCOPE);
        if(result.has("error"))throw failure(result);
        return new Tokens(required(result,"access_token"),result.has("refresh_token")?required(result,"refresh_token"):old);
    }

    /** Only called for hard-coded Microsoft, Xbox or Minecraft service URLs. */
    static JsonObject exchange(String url,String type,String body,String bearer,boolean oauth) throws IOException {
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        HttpsURLConnection c=(HttpsURLConnection)new URL(url).openConnection();
        try {
            c.setConnectTimeout(12000);c.setReadTimeout(18000);c.setUseCaches(false);
            c.setInstanceFollowRedirects(false);c.setRequestProperty("Accept","application/json");
            if(bearer!=null)c.setRequestProperty("Authorization","Bearer "+bearer);
            if(body!=null) {
                c.setRequestMethod("POST");c.setRequestProperty("Content-Type",type);
                byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
                c.setFixedLengthStreamingMode(bytes.length);c.setDoOutput(true);
                try(OutputStream out=c.getOutputStream()){out.write(bytes);}
            }
            int status=c.getResponseCode();
            if(status==404 && bearer!=null)throw new Failure(Reason.NO_PROFILE);
            if(oauth && (status==429 || status==503) && url.endsWith("/token")
                    && body!=null && body.contains("device_code=")){
                JsonObject busy=new JsonObject();busy.addProperty("error","slow_down");return busy;
            }
            if(!oauth && status!=200){
                String host=c.getURL().getHost();
                if("user.auth.xboxlive.com".equals(host))throw new Failure(Reason.XBOX);
                if("xsts.auth.xboxlive.com".equals(host))throw new Failure(Reason.XSTS);
                if("api.minecraftservices.com".equals(host))throw new Failure(
                        bearer==null?Reason.MINECRAFT:Reason.PROFILE);
            }
            if(status!=200 && !(oauth && (status==400 || status==401 || status==429)))
                throw new Failure(Reason.SERVICE);
            try(InputStream in=status==200?c.getInputStream():c.getErrorStream()) {
                if(in==null)throw new Failure(Reason.SERVICE);
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                byte[] b=new byte[8192];int n;
                while((n=in.read(b))>=0) {
                    if(n==0 || out.size()+n>524288)throw new Failure(Reason.SERVICE);
                    out.write(b,0,n);
                }
                JsonObject result=JsonParser.parseString(new String(out.toByteArray(),StandardCharsets.UTF_8)).getAsJsonObject();
                if(status!=200 && !result.has("error"))throw new Failure(Reason.SERVICE);
                return result;
            }
        }catch(RuntimeException invalid){throw new Failure(Reason.SERVICE);}
        finally{c.disconnect();}
    }
}
