package com.qcl.launcher.auth.microsoft;

import android.content.Context;
import com.qcl.launcher.R;

/** Public application IDs only. A provisioned build never accepts an override. */
public final class OAuthClient {
    private OAuthClient(){}
    public static String provisioned(Context context) {
        String id=context.getString(R.string.oauth_api_key).trim();
        return MsaDeviceCode.validClient(id)?id:"";
    }
    public static String clientId(Context context) {
        String id=provisioned(context);
        if(!id.isEmpty())return id;
        if(!context.getString(R.string.q2_build_version).startsWith("Alpha "))return "";
        String local=context.getSharedPreferences("qcl2_auth",0).getString("application_id","");
        return MsaDeviceCode.validClient(local)?local:"";
    }
    public static void savePreviewId(Context context,String id){
        if(provisioned(context).isEmpty() && context.getString(R.string.q2_build_version).startsWith("Alpha ")
                && MsaDeviceCode.validClient(id))
            context.getSharedPreferences("qcl2_auth",0).edit().putString("application_id",id).apply();
    }
}
