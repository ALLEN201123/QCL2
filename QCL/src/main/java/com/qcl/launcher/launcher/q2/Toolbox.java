package com.qcl.launcher.launcher.q2;

import android.app.AlertDialog;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;
import com.qcl.launcher.R;
import com.qcl.launcher.auth.Account;
import com.qcl.launcher.launcher.MainActivity;
import com.qcl.launcher.launcher.dialogs.JavaManageDialog;
import com.qcl.launcher.launcher.launch.check.LaunchPreflightChecks;
import com.qcl.launcher.launcher.uis.main.GameSelection;
import com.qcl.launcher.launcher.uis.main.MainUI;
import com.qcl.launcher.manifest.AppManifest;
import com.qcl.launcher.utils.LocaleUtils;
import com.qcl.launcher.utils.game.QclJavaManager;
import com.qcl.launcher.utils.gson.GsonUtils;
import java.util.ArrayList;
import java.util.List;

/** Small individual tools, not a registry of automatically loaded CE plugins. */
public final class Toolbox {
    private final MainActivity a;
    private final MainUI home;
    public Toolbox(MainActivity activity,MainUI home){this.a=activity;this.home=home;}
    public void bind(){
        View rust=a.findViewById(R.id.q2_rust_home);
        if(rust!=null)rust.setOnClickListener(v->com.qcl.launcher.launcher.starling.StarlingHub.open(a));
        View migrate=a.findViewById(R.id.q2_migrate);
        if(migrate!=null)migrate.setOnClickListener(v->TransferDialog.show(a,null));
        View tools=a.findViewById(R.id.q2_open_tools);
        if(tools!=null)tools.setOnClickListener(v->open());
        View account=a.findViewById(R.id.start_ui_account);
        if(account!=null)account.setOnLongClickListener(v->{quickAccounts();return true;});
        View classic=a.findViewById(R.id.classic_news_button);
        if(classic!=null)classic.setOnLongClickListener(v->{open();return true;});
    }
    private void quickAccounts(){
        if(a.uiManager==null || a.uiManager.accountUI==null || a.publicGameSetting==null)return;
        List<Account> list=a.uiManager.accountUI.accounts;
        if(list==null || list.isEmpty()){
            Toast.makeText(a,R.string.q2_no_accounts,Toast.LENGTH_SHORT).show();
            a.uiManager.switchMainUI(a.uiManager.accountUI);return;
        }
        Sheet d=new Sheet(a,R.string.q2_switch);
        for(Account account:new ArrayList<>(list)){
            if(account==null || account.auth_player_name==null || account.auth_player_name.trim().isEmpty())continue;
            int type=account.loginType==3?R.string.item_account_type_microsoft
                    :account.loginType==1?R.string.item_account_type_offline
                    :account.loginType==2?R.string.item_account_type_mojang:R.string.item_account_type_auth_lib;
            d.item(R.drawable.q2_person,account.auth_player_name+"   ·   "+a.getString(type),()->{
                if(a.uiManager.accountUI.accounts==null || !a.uiManager.accountUI.accounts.contains(account))return;
                a.publicGameSetting.account=account;
                GsonUtils.savePublicGameSetting(a.publicGameSetting,AppManifest.SETTING_DIR+"/public_game_setting.json");
                if(a.uiManager.accountUI.accountListAdapter!=null)a.uiManager.accountUI.accountListAdapter.notifyDataSetChanged();
                home.refreshAccount();
            });
        }
        d.item(R.drawable.qcl_line_settings,a.getString(R.string.q2_account),()->a.uiManager.switchMainUI(a.uiManager.accountUI));
        d.show();
    }
    private void diagnose(){
        String path=a.publicGameSetting.currentVersion;
        String root=a.launcherSetting.gameFileDirectory;
        Sheet.load(a,R.string.q2_diagnose,()->{
            List<String> report=new ArrayList<>();
            report.add("Java   ·   "+QclJavaManager.scan().size());
            if(GameSelection.forRoot(root,path).isEmpty())report.add(a.getString(R.string.q2_select));
            else {
                for(LaunchPreflightChecks.Result result:new LaunchPreflightChecks.Result[]{
                        LaunchPreflightChecks.checkGameVersion(a,path),LaunchPreflightChecks.checkMods(a,path)}){
                    if(result==null)continue;
                    report.add((result.ok?"✓    ":"!    ")+result.summary);
                    if(result.details!=null)report.addAll(result.details);
                }
            }
            return report;
        },lines->{
            Sheet d=new Sheet(a,R.string.q2_diagnose);
            for(String line:lines)d.label(line);
            d.show();
        },R.string.q2_error);
    }
    private void language(){
        CharSequence[] labels={a.getText(R.string.q2_system),"English","简体中文","繁體中文"};
        int lang=a.getSharedPreferences("lang",0).getInt("lang",0);
        new AlertDialog.Builder(a).setTitle(R.string.q2_language).setSingleChoiceItems(labels,lang,(dialog,i)->{
            dialog.dismiss();
            if(i!=lang){LocaleUtils.changeLanguage(a,i);a.recreate();}
        }).setNegativeButton(R.string.q2_cancel,null).show();
    }
    private void tasks(){
        View download=a.findViewById(R.id.start_ui_download);
        if(a.findViewById(R.id.download_panel_host)==null)a.findViewById(R.id.classic_tasks_button).performClick();
        else if(!download.performLongClick())Toast.makeText(a,R.string.q2_no_tasks,Toast.LENGTH_SHORT).show();
    }
    private LinearLayout group;
    private void tile(Sheet d,int icon,int label,Runnable action){
        if(group==null || group.getChildCount()==2){
            group=d.row();d.body.addView(group,-1,-2);
        }
        LinearLayout cell=d.item(icon,a.getString(label),action);
        d.body.removeView(cell);
        LinearLayout.LayoutParams card=new LinearLayout.LayoutParams(0,-1,1);
        card.setMargins(d.dp(3),d.dp(3),d.dp(3),d.dp(3));
        group.addView(cell,card);
    }
    public void open(){
        Sheet d=new Sheet(a,R.string.q2_more);group=null;
        tile(d,R.drawable.q2_starling,R.string.q2s_entry,()->com.qcl.launcher.launcher.starling.StarlingHub.open(a));
        tile(d,R.drawable.q2_move,R.string.q2_migrate,()->TransferDialog.show(a,null));
        tile(d,R.drawable.q2_stack,R.string.q2_worlds,()->new LibraryTools(a).worlds());
        tile(d,R.drawable.q2_folder,R.string.q2_storage,()->new LibraryTools(a).space());
        tile(d,R.drawable.q2_pulse,R.string.q2_diagnose,this::diagnose);
        tile(d,R.drawable.qcl_line_jar,R.string.q2_runtime,()->new JavaManageDialog(a,
                ()->a.uiManager.switchMainUI(a.uiManager.jarLauncherUI)).show());
        tile(d,R.drawable.q2_pad,R.string.q2_controls,()->{
            a.uiManager.switchMainUI(a.uiManager.settingUI);
            View v=a.findViewById(R.id.manage_control_layout);
            if(v!=null)v.performClick();
        });
        tile(d,R.drawable.q2_zh,R.string.q2_zh,()->com.qcl.launcher.localization.ClassicChinese.show(a,null));
        tile(d,R.drawable.q2_zh_save,R.string.q2_zh_picker,()->com.qcl.launcher.localization.ClassicChinese.picker(a));
        tile(d,R.drawable.q2_person,R.string.q2_switch,this::quickAccounts);
        tile(d,R.drawable.qcl_line_download,R.string.q2_tasks,this::tasks);
        tile(d,R.drawable.qcl_line_group,R.string.q2_language,this::language);
        tile(d,R.drawable.q2_bell,R.string.q2_updates,()->{
            android.content.SharedPreferences p=a.getSharedPreferences("qcl2_update",0);
            new AlertDialog.Builder(a).setTitle(a.getString(R.string.q2_update_about)
                    +" · "+a.getString(R.string.q2_build_version))
                .setMultiChoiceItems(new String[]{a.getString(R.string.q2_update_auto)},
                        new boolean[]{p.getBoolean("automatic",true)},
                        (m,i,on)->p.edit().putBoolean("automatic",on).apply())
                .setNeutralButton(R.string.q2_update_versions,(m,i)->PublicReleases.open(a))
                .setPositiveButton(R.string.q2_updates,(m,i)->{
                    if(a.updateChecker!=null)a.updateChecker.checkManually(null);
                }).setNegativeButton(android.R.string.ok,null).show();
        });
        tile(d,R.drawable.flow_i_link,R.string.flow_release,()->PublicReleases.open(a));
        group=null;d.show();
    }
}
