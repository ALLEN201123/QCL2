package com.qcl.launcher.launcher.dialogs.account;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import com.qcl.launcher.R;
import com.qcl.launcher.auth.Account;
import com.qcl.launcher.auth.microsoft.MsaDeviceCode;
import com.qcl.launcher.auth.microsoft.OAuthClient;

/** Both the account page and the launch-time prompt enter the same flow. */
public final class AddMicrosoftAccountDialog {
    public interface OnMicrosoftAccountAddListener { void onPositive(Account account); }
    private final Activity activity;
    private final OnMicrosoftAccountAddListener listener;
    public AddMicrosoftAccountDialog(Context context,Activity activity,OnMicrosoftAccountAddListener listener){
        this.activity=activity;this.listener=listener;
    }
    public void show(){
        if(activity.isFinishing() || activity.isDestroyed())return;
        String id=OAuthClient.clientId(activity);
        if(!id.isEmpty())start(id);else configure();
    }
    public void configure(){
        if(!OAuthClient.provisioned(activity).isEmpty()){show();return;}
        if(!activity.getString(R.string.q2_build_version).startsWith("Alpha ")){
            new AlertDialog.Builder(activity).setMessage(R.string.q2_msa_unavailable)
                .setPositiveButton(android.R.string.ok,null).show();
            return;
        }
        EditText input=new EditText(activity);
        input.setHint(R.string.q2_msa_id);
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        }
        input.setSingleLine(true);input.setText(OAuthClient.clientId(activity));
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(64)});
        int margin=Math.round(20*activity.getResources().getDisplayMetrics().density);
        android.widget.FrameLayout wrap=new android.widget.FrameLayout(activity);
        wrap.setPadding(margin,0,margin,0);
        wrap.addView(input,-1,-2);
        AlertDialog d=new AlertDialog.Builder(activity).setTitle(R.string.q2_msa_title)
            .setMessage(R.string.q2_msa_info).setView(wrap)
            .setNegativeButton(R.string.q2_cancel,null)
            .setPositiveButton(R.string.q2_msa_continue,null).create();
        d.setOnShowListener(visible->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String id=input.getText().toString().trim();
            if(!MsaDeviceCode.validClient(id)){input.setError(activity.getString(R.string.q2_msa_bad_id));return;}
            d.dismiss();
            start(id);
        }));
        d.show();
    }
    private void start(String id){
        new DeviceCodeLoginDialog(activity,id,account->{
            OAuthClient.savePreviewId(activity,id);
            listener.onPositive(account);
        }).show();
    }
}
