package com.qcl.launcher.auth.microsoft;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.*;
import static com.qcl.launcher.auth.microsoft.MsaDeviceCode.*;

/** No network, client registration or real sign-in data. */
public final class DeviceTest {
    private static int count;
    private static final String ID="12345678-1234-1234-1234-123456789012";
    private static final String CODE="{\"user_code\":\"TEST-123\",\"device_code\":\"a&b+c\",\"verification_uri\":\"https://www.microsoft.com/devicelogin\",\"expires_in\":65,\"interval\":4}";
    private static final String OK="{\"access_token\":\"synthetic\",\"refresh_token\":\"rotated\"}";
    private static JsonObject json(String text){return JsonParser.parseString(text).getAsJsonObject();}
    static void ok(boolean b){if(!b)throw new AssertionError("check "+(count+1));count++;}
    interface Step{void run()throws Exception;}
    static void fails(Reason reason,Step s)throws Exception{
        try{s.run();}catch(Failure e){ok(e.reason==reason && e.getMessage().equals(reason.name()));return;}
        throw new AssertionError("unexpected success: "+reason);
    }
    static class Mock implements MsaDeviceCode.Timer, MsaDeviceCode.Transport {
        long time=0;
        List<String> fields=new ArrayList<>();
        List<String> endpoints=new ArrayList<>();
        List<Long> delays=new ArrayList<>();
        Queue<String> reply=new ArrayDeque<>();
        Mock(String...items){reply.addAll(Arrays.asList(items));}
        public void sleep(long ms){time+=ms;delays.add(ms);}
        public long now(){return time;}
        public JsonObject post(String endpoint,String form){
            endpoints.add(endpoint);fields.add(form);
            return json(reply.remove());
        }
        MsaDeviceCode flow() throws Exception{return new MsaDeviceCode(ID,this,this);}
    }
    public static void main(String[] args)throws Exception{
        for(String invalid:new String[]{"","bogus","00000000-0000-0000-0000-000000000000",null}) {
            Mock m=new Mock();fails(Reason.APP_ID,()->new MsaDeviceCode(invalid,m,m));ok(m.endpoints.isEmpty());
        }
        Mock m=new Mock(CODE,"{\"error\":\"authorization_pending\"}","{\"error\":\"slow_down\"}",OK);
        MsaDeviceCode flow=m.flow();DeviceCode code=flow.start();Tokens token=flow.await(code);
        ok(m.delays.equals(Arrays.asList(4000L,4000L,9000L)));
        ok("TEST-123".equals(code.userCode) && "synthetic".equals(token.access) && "rotated".equals(token.refresh));
        ok(m.endpoints.get(0).equals("https://login.microsoftonline.com/consumers/oauth2/v2.0/devicecode"));
        ok(m.fields.get(0).equals("client_id="+ID+"&scope=XboxLive.signin+offline_access"));
        for(int i=1;i<=3;i++){
            ok(m.endpoints.get(i).equals("https://login.microsoftonline.com/consumers/oauth2/v2.0/token"));
            ok(m.fields.get(i).contains("device_code=a%26b%2Bc") &&
                !m.fields.get(i).contains(code.userCode) && m.fields.get(i).contains("grant_type=urn%3Aietf"));
        }
        for(String host:new String[]{"http://microsoft.com","https://microsoft.com@evil.test","https://evil.test","https://microsoft.com.evil.test","file:///tmp/f","https://microsoft.com:81"})ok(!trusted(host));
        for(String modified:new String[]{CODE.replace("https:","http:"),CODE.replace("www.microsoft.com","evil.test"),
                    CODE.replace(":4",":0"),CODE.replace(":65",":-2"),CODE.replace("TEST-123","<>")})
            fails(Reason.SERVICE,()->new Mock(modified).flow().start());
        Mock expiry=new Mock(CODE.replace(":65",":2"));
        fails(Reason.EXPIRED,()->expiry.flow().await(expiry.flow().start()));
        ok(expiry.fields.size()==1 && expiry.time==2000);
        for(String error:new String[]{"authorization_declined","access_denied","expired_token","invalid_grant","bad_verification_code","unauthorized_client","invalid_scope","invalid_client","unknown"}){
            Mock denied=new Mock(CODE,"{\"error\":\""+error+"\",\"error_description\":\"do-not-display\"}");
            Reason reason=error.matches("access_denied|authorization_declined")?Reason.DENIED:
                error.matches("bad_verification_code|invalid_grant|expired_token")?Reason.EXPIRED:
                error.matches("unauthorized_client|invalid_client|invalid_scope")?Reason.APP_ID:Reason.SERVICE;
            fails(reason,()->denied.flow().await(denied.flow().start()));ok(denied.fields.size()==2);
        }
        Mock stop=new Mock(CODE,OK);
        MsaDeviceCode cancel=stop.flow();DeviceCode challenge=cancel.start();
        Thread.currentThread().interrupt();
        try{cancel.await(challenge);throw new AssertionError();}catch(InterruptedException e){Thread.interrupted();}
        ok(stop.fields.size()==1);
        Mock refresh=new Mock(OK,"{\"access_token\":\"ok\"}");
        ok("rotated".equals(refresh.flow().refresh("old +&").refresh));
        ok(refresh.fields.get(0).contains("grant_type=refresh_token&refresh_token=old+%2B%26"));
        ok("keep".equals(refresh.flow().refresh("keep").refresh));
        fails(Reason.EXPIRED,()->refresh.flow().refresh(""));
        Mock incomplete=new Mock(CODE,"{\"access_token\":\"temporary\"}");
        fails(Reason.SERVICE,()->incomplete.flow().await(incomplete.flow().start()));
        List<String> chain=new ArrayList<>();
        String minecraft=XboxSession.exchange(token,(endpoint,request)->{
            chain.add(endpoint);
            if(endpoint.equals("https://user.auth.xboxlive.com/user/authenticate")){
                ok(request.getAsJsonObject("Properties").get("RpsTicket").getAsString().equals("d=synthetic"));
                return json("{\"Token\":\"xbl\"}");
            }
            if(endpoint.equals("https://xsts.auth.xboxlive.com/xsts/authorize")){
                ok(request.get("RelyingParty").getAsString().equals("rp://api.minecraftservices.com/"));
                ok(request.getAsJsonObject("Properties").getAsJsonArray("UserTokens").get(0).getAsString().equals("xbl"));
                return json("{\"Token\":\"xsts\",\"DisplayClaims\":{\"xui\":[{\"uhs\":\"test\"}]}}");
            }
            ok(endpoint.equals("https://api.minecraftservices.com/authentication/login_with_xbox"));
            ok(request.get("identityToken").getAsString().equals("XBL3.0 x=test;xsts"));
            return json("{\"access_token\":\"test-result\",\"token_type\":\"Bearer\"}");
        });
        ok(chain.size()==3 && minecraft.equals("test-result"));
        fails(Reason.SERVICE,()->XboxSession.exchange(token,(uri,body)->new JsonObject()));
        fails(Reason.SERVICE,()->XboxSession.exchange(token,(uri,body)->json("{\"Token\":\"no-claims\"}")));
        System.out.println("PASS "+count+" synthetic sign-in checks: no app ID, browser host, pending, delay, expiration, cancel, refusal, refresh, XBL/XSTS/MC");
    }
}
