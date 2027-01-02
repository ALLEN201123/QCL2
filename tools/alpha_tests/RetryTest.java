package com.qcl.launcher.auth.microsoft;
import com.google.gson.JsonObject;
import java.net.SocketTimeoutException;
import java.util.*;
import static com.qcl.launcher.auth.microsoft.MsaDeviceCode.*;
public final class RetryTest {
  static class Clock implements MsaDeviceCode.Timer {
    long ms;
    List<Long> intervals=new ArrayList<>();
    public void sleep(long step){intervals.add(step);ms+=step;}
    public long now(){return ms;}
  }
  static MsaDeviceCode trial(Clock clock, boolean down)throws Exception{
    return new MsaDeviceCode(UUID.randomUUID().toString(), (endpoint,fields)->{
        JsonObject json=new JsonObject();
        if(endpoint.endsWith("/devicecode")){
          json.addProperty("user_code","MOCK");json.addProperty("verification_uri","https://www.microsoft.com/link");
          json.addProperty("device_code","synthetic");json.addProperty("interval",2);json.addProperty("expires_in",300);
        } else {
          if(down||clock.intervals.size()==1)throw new SocketTimeoutException();
          if(clock.intervals.size()==2)json.addProperty("error","temporarily_unavailable");
          else if(clock.intervals.size()==3)json.addProperty("error","authorization_pending");
          else {json.addProperty("access_token","yes");json.addProperty("refresh_token","done");}
        }
        return json;
    },clock);
  }
  public static void main(String[] args)throws Exception{
    Clock test=new Clock();MsaDeviceCode flow=trial(test,false);
    assert flow.await(flow.start()).refresh.equals("done");
    assert test.intervals.equals(Arrays.asList(2000L,4000L,9000L,9000L));
    Clock disconnected=new Clock();flow=trial(disconnected,true);
    try{flow.await(flow.start());throw new AssertionError();}catch(Failure f){assert f.reason==Reason.NETWORK;}
    assert disconnected.intervals.equals(Arrays.asList(2000L,4000L,8000L,16000L));
    System.out.println("Recoverable errors, retry limits and cadence OK");
  }
}
