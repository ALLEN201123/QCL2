package com.qcl.launcher.launcher.dialogs.account;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.os.PersistableBundle;
import android.view.*;
import android.widget.TextView;
import android.widget.Toast;
import com.qcl.launcher.R;
import com.qcl.launcher.auth.Account;
import com.qcl.launcher.auth.microsoft.Msa;
import com.qcl.launcher.auth.microsoft.MsaDeviceCode;

/** The user signs in in a browser. This dialog displays the short code, never the device token. */
final class DeviceCodeLoginDialog implements View.OnAttachStateChangeListener {
    private final Activity a;
    private final String client;
    private final AddMicrosoftAccountDialog.OnMicrosoftAccountAddListener listener;
    private volatile boolean closed;
    private AlertDialog dialog;
    private Thread worker;
    DeviceCodeLoginDialog(Activity a,String client,AddMicrosoftAccountDialog.OnMicrosoftAccountAddListener listener){
        this.a=a;this.client=client;this.listener=listener;
    }
    void show(){
        if(a.isFinishing() || a.isDestroyed())return;
        dialog=new AlertDialog.Builder(a).setTitle(R.string.q2_msa_title)
                .setMessage(R.string.q2_msa_start)
                .setPositiveButton(R.string.q2_msa_browser,null)
                .setNeutralButton(R.string.q2_msa_copy,null)
                .setNegativeButton(R.string.q2_cancel,null).create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnDismissListener(d->stop());
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        actions(false);
        a.getWindow().getDecorView().addOnAttachStateChangeListener(this);
        worker=new Thread(this::run,"QCL2-device-login");
        worker.start();
    }
    private void actions(boolean on){
        for(int id:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEUTRAL})
            dialog.getButton(id).setVisibility(on?View.VISIBLE:View.GONE);
    }
    private void stop(){
        closed=true;
        if(worker!=null)worker.interrupt();
        a.getWindow().getDecorView().removeOnAttachStateChangeListener(this);
    }
    @Override public void onViewAttachedToWindow(View v){}
    @Override public void onViewDetachedFromWindow(View v){stop();}
    private void post(Runnable action){
        if(!closed)a.runOnUiThread(()->{
            if(!closed && !a.isFinishing() && !a.isDestroyed() && dialog.isShowing())action.run();
        });
    }
    private void message(int res){post(()->{actions(false);dialog.setMessage(a.getString(res));});}
    private void present(MsaDeviceCode.DeviceCode code){
        dialog.setMessage(a.getString(R.string.q2_msa_code,code.userCode,code.verificationUri));
        TextView message=dialog.findViewById(android.R.id.message);
        if(message!=null)message.setTextIsSelectable(true);
        actions(true);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try {
                a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(code.verificationUri))
                        .addCategory(Intent.CATEGORY_BROWSABLE));
            } catch(ActivityNotFoundException|SecurityException e){
                Toast.makeText(a,R.string.q2_msa_no_browser,Toast.LENGTH_LONG).show();
            }
        });
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{
            ClipboardManager manager=a.getSystemService(ClipboardManager.class);
            if(manager==null)return;
            ClipData clip=ClipData.newPlainText("Microsoft",code.userCode);
            if(Build.VERSION.SDK_INT>=33){
                PersistableBundle hints=new PersistableBundle();
                hints.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE,true);
                clip.getDescription().setExtras(hints);
            }
            manager.setPrimaryClip(clip);
            if(Build.VERSION.SDK_INT<33)Toast.makeText(a,R.string.q2_msa_copied,Toast.LENGTH_SHORT).show();
        });
    }
    private void run(){
        try {
            MsaDeviceCode flow=new MsaDeviceCode(client);
            MsaDeviceCode.DeviceCode code=flow.start();
            if(closed)return;
            post(()->present(code));
            MsaDeviceCode.Tokens tokens=flow.await(code);
            if(closed)return;
            message(R.string.q2_msa_profile);
            Account account=Msa.account(a.getApplicationContext(),tokens,null);
            post(()->{dialog.dismiss();listener.onPositive(account);});
        }catch(InterruptedException e){
            Thread.currentThread().interrupt();
        }catch(Msa.NoMinecraftJavaEditionProfileException e){
            message(R.string.q2_msa_no_profile);
        }catch(MsaDeviceCode.Failure e){
            switch(e.reason){
                case APP_ID:message(R.string.q2_msa_denied_id);break;
                case EXPIRED:message(R.string.q2_msa_expired);break;
                case DENIED:message(R.string.q2_msa_denied);break;
                case NO_PROFILE:message(R.string.q2_msa_no_profile);break;
                default:message(R.string.q2_msa_service);
            }
        }catch(Exception e){message(R.string.q2_msa_network);}
    }
}
