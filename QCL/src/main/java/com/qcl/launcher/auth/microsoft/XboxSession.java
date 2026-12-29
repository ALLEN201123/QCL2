package com.qcl.launcher.auth.microsoft;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import static com.qcl.launcher.auth.microsoft.MsaDeviceCode.required;

/** Shares the same Xbox/XSTS → Minecraft exchange for new sign-in and token refresh. */
final class XboxSession {
    private static final String XBL="https://user.auth.xboxlive.com/user/authenticate";
    private static final String XSTS="https://xsts.auth.xboxlive.com/xsts/authorize";
    private static final String MINECRAFT="https://api.minecraftservices.com/authentication/login_with_xbox";
    interface Post { JsonObject run(String endpoint,JsonObject request) throws IOException; }

    private static JsonObject ticket(String audience,JsonObject properties) {
        JsonObject data=new JsonObject();
        data.add("Properties",properties);data.addProperty("RelyingParty",audience);
        data.addProperty("TokenType","JWT");return data;
    }

    static String exchange(MsaDeviceCode.Tokens session,Post post) throws IOException {
        try {
            JsonObject rps=new JsonObject();
            rps.addProperty("AuthMethod","RPS");
            rps.addProperty("SiteName","user.auth.xboxlive.com");
            rps.addProperty("RpsTicket","d="+session.access);
            JsonObject xbl=post.run(XBL,ticket("http://auth.xboxlive.com",rps));
            JsonArray tokens=new JsonArray();tokens.add(required(xbl,"Token"));
            JsonObject props=new JsonObject();
            props.addProperty("SandboxId","RETAIL");props.add("UserTokens",tokens);
            JsonObject xsts=post.run(XSTS,ticket("rp://api.minecraftservices.com/",props));
            String user=required(xsts.getAsJsonObject("DisplayClaims").getAsJsonArray("xui")
                    .get(0).getAsJsonObject(),"uhs");
            JsonObject auth=new JsonObject();
            auth.addProperty("identityToken","XBL3.0 x="+user+";"+required(xsts,"Token"));
            JsonObject response=post.run(MINECRAFT,auth);
            if(!"Bearer".equalsIgnoreCase(required(response,"token_type")))
                throw new MsaDeviceCode.Failure(MsaDeviceCode.Reason.SERVICE);
            return required(response,"access_token");
        } catch(RuntimeException invalid) {
            throw new MsaDeviceCode.Failure(MsaDeviceCode.Reason.SERVICE);
        }
    }
    private XboxSession(){}
}
