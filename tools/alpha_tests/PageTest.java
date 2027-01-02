package com.qcl.launcher.launcher.dialogs.account;
public final class PageTest {
  public static void main(String[] args){
    String ok="https://www.microsoft.com/link";
    assert MicrosoftPages.host(ok).equals("www.microsoft.com");
    for(String path:new String[]{"https://microsoft.com/devicelogin","https://login.microsoftonline.com/common/oauth2/deviceauth","https://LOGIN.LIVE.COM/oauth20_authorize.srf","https://account.live.com/","https://consent.live.com/"})
        assert MicrosoftPages.host(path)!=null:path;
    for(String x:new String[]{null,"","javascript:alert(1)","http://www.microsoft.com/link","intent://abc","file:///logo","https://login.live.com.example.org/","https://microsoft.com/login","https://www.microsoft.com/linkx","https://login.live.com:443/","https://login.live.com:80/","https://login.live.com\\evil","https://x@"+ "login.live.com/","https://login.live.com:/","https://login.live.com./","https://www.microsoft.com//link","https://example.org/#https://login.live.com","content://example","data:chrome","https:///login.live.com/"})
        assert MicrosoftPages.host(x)==null:x;
    System.out.println("Microsoft sign-in: six destinations admitted, 20 malformed or unauthorized origins rejected OK");
  }
}
