package com.qcl.launcher.auth.microsoft;

import android.os.Build;
import android.util.*;

import androidx.annotation.RequiresApi;

import com.google.gson.JsonParseException;
import com.google.gson.annotations.SerializedName;
import com.qcl.launcher.auth.AuthenticationException;
import com.qcl.launcher.auth.yggdrasil.Texture;
import com.qcl.launcher.auth.yggdrasil.TextureType;
import com.qcl.launcher.utils.gson.JsonUtils;
import com.qcl.launcher.utils.gson.tools.TolerableValidationException;
import com.qcl.launcher.utils.gson.tools.Validation;
import com.qcl.launcher.auth.Account;
import com.qcl.launcher.auth.yggdrasil.TextureModel;
import com.qcl.launcher.skin.utils.Avatar;
import android.content.Context;
import android.graphics.BitmapFactory;

import java.io.*;
import java.net.*;
import java.util.*;

/** An account only exists after the Minecraft profile endpoint has accepted the session. */
public final class Msa {
    private static final String PROFILE="https://api.minecraftservices.com/minecraft/profile";
    private Msa() {}

    public static Account refresh(Context context,Account previous) throws IOException, AuthenticationException {
        MsaDeviceCode flow=new MsaDeviceCode(OAuthClient.clientId(context));
        return account(context,flow.refresh(previous.refresh_token),previous);
    }

    public static Account account(Context context,MsaDeviceCode.Tokens session,Account previous)
            throws IOException, AuthenticationException {
        String mcToken=XboxSession.exchange(session,(url,json)->
            MsaDeviceCode.exchange(url,"application/json",json.toString(),null,false));
        MinecraftProfileResponse profile=getMinecraftProfile("Bearer",mcToken);
        String id=profile.id.toString();
        if (previous!=null && !id.equalsIgnoreCase(previous.auth_uuid))
            throw new MsaDeviceCode.Failure(MsaDeviceCode.Reason.SERVICE);
        Map<TextureType,Texture> textures=getTextures(profile).orElse(Collections.emptyMap());
        String skin=download(textures.get(TextureType.SKIN));
        if(skin==null && previous!=null)skin=previous.texture;
        if(skin==null || skin.isEmpty()){
            try(InputStream in=context.getAssets().open("img/alex.png")){
                skin=Avatar.bitmapToString(BitmapFactory.decodeStream(in));
            }
        }
        Account account=new Account(3,"","","mojang","0",profile.name,id,mcToken,
                "00000000-0000-0000-0000-000000000000",session.refresh,"",skin);
        account.capeTexture=download(textures.get(TextureType.CAPE));
        if(account.capeTexture==null && textures.containsKey(TextureType.CAPE) && previous!=null)
            account.capeTexture=previous.capeTexture;
        Boolean slim=getActiveSkinSlim(profile);
        if(previous!=null && previous.model!=null)account.model=previous.model;
        else if(slim!=null)account.model=slim?TextureModel.ALEX:TextureModel.STEVE;
        return account;
    }

    private static String download(Texture texture) throws InterruptedIOException {
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        if(texture==null || texture.getUrl()==null ||
                !texture.getUrl().matches("https?://textures[.]minecraft[.]net/texture/[a-fA-F0-9]{32,128}"))return null;
        return Account.downloadTextureAsBase64(texture);
    }

    public static Boolean getActiveSkinSlim(MinecraftProfileResponse profile) {
        if (profile == null || profile.skins == null || profile.skins.isEmpty()) {
            return null;
        }
        MinecraftProfileResponseSkin picked = null;
        for (MinecraftProfileResponseSkin s : profile.skins) {
            if (s == null || s.url == null) {
                continue;
            }
            if ("ACTIVE".equals(s.state)) {
                picked = s;
                break;
            }
            if (picked == null) {
                picked = s;   // 服务端没标 ACTIVE 就回退第一个有效项
            }
        }
        if (picked == null || picked.variant == null) {
            return null;
        }
        if ("SLIM".equalsIgnoreCase(picked.variant)) {
            return Boolean.TRUE;
        }
        if ("CLASSIC".equalsIgnoreCase(picked.variant)) {
            return Boolean.FALSE;
        }
        return null;   // 未知取值 ⇒ 不猜
    }

    @RequiresApi(api = Build.VERSION_CODES.N)
    public static Optional<Map<TextureType, Texture>> getTextures(MinecraftProfileResponse profile) {
        Objects.requireNonNull(profile);

        Map<TextureType, Texture> textures = new EnumMap<>(TextureType.class);

        // ★★★★★ 2026-10-11【重大修复】必须取 **state == "ACTIVE"** 的那一项，
        //   不能取 `get(0)`！
        //
        //   真实原因（用户实测「切换披风主界面一直都是这个图案，从没变过」）：
        //   微软 profile 返回的数组**顺序 ≠ 激活项在第一位**。实测该账号返回：
        //       capes[0] = Menace   (state=INACTIVE)
        //       capes[1] = Home     (state=ACTIVE)   ← 真正在用的
        //       capes[2] = Purple Heart (state=INACTIVE)
        //       ...
        //   而这里原来写的是 `profile.capes.get(0)` ⇒ **永远取到列表第 0 件**，
        //   于是玩家无论怎么切披风，客户端拿到的永远是同一张
        //   ⇒「主界面披风从来没变过」。皮肤同理（skins[0] 未必是激活项）。
        //
        //   现在先找 ACTIVE；万一服务端没标（老接口/字段缺失）再回退到第 0 项。
        String skinUrl = null;
        if (profile.skins != null && !profile.skins.isEmpty()) {
            for (MinecraftProfileResponseSkin s : profile.skins) {
                if (s == null || s.url == null) {
                    continue;
                }
                if ("ACTIVE".equals(s.state)) {
                    skinUrl = s.url;
                    break;
                }
                if (skinUrl == null) {
                    skinUrl = s.url;   // 回退：先记住第一个有效的
                }
            }
        }
        if (skinUrl != null) {
            textures.put(TextureType.SKIN, new Texture(skinUrl, null));
        }

        // ★ 1.5.0 恢复：微软账号的披风此前被注释掉 ⇒ 从没拉下来过 ⇒ 人物背后永远没披风。
        //   （Account 里同时新增了 capeTexture 字段来存，见 Account.capeTexture。）
        String capeUrl = null;
        if (profile.capes != null && !profile.capes.isEmpty()) {
            for (MinecraftProfileResponseCape c : profile.capes) {
                if (c == null || c.url == null) {
                    continue;
                }
                if ("ACTIVE".equals(c.state)) {
                    capeUrl = c.url;
                    break;
                }
                if (capeUrl == null) {
                    capeUrl = c.url;   // 回退
                }
            }
        }
        if (capeUrl != null) {
            textures.put(TextureType.CAPE, new Texture(capeUrl, null));
        }

        return Optional.of(textures);
    }

    public static MinecraftProfileResponse getMinecraftProfile(String tokenType, String accessToken)
            throws IOException, AuthenticationException {
        if(!"Bearer".equalsIgnoreCase(tokenType) || accessToken==null || accessToken.trim().isEmpty())
            throw new MsaDeviceCode.Failure(MsaDeviceCode.Reason.EXPIRED);
        try {
            com.google.gson.JsonObject profile=MsaDeviceCode.exchange(PROFILE,null,null,accessToken,false);
            MsaDeviceCode.required(profile,"id");
            MsaDeviceCode.required(profile,"name");
            if(!profile.has("capes"))profile.add("capes",new com.google.gson.JsonArray());
            if(!profile.has("skins"))profile.add("skins",new com.google.gson.JsonArray());
            return JsonUtils.fromNonNullJson(profile.toString(),MinecraftProfileResponse.class);
        } catch(MsaDeviceCode.Failure e) {
            if(e.reason==MsaDeviceCode.Reason.NO_PROFILE)throw new NoMinecraftJavaEditionProfileException();
            throw e;
        } catch(RuntimeException e){
            throw new MsaDeviceCode.Failure(MsaDeviceCode.Reason.SERVICE);
        }
    }

    public static class MinecraftProfileResponseSkin implements Validation {
        public String id;
        public String state;
        public String url;
        public String variant; // CLASSIC, SLIM
        public String alias;

        @Override
        public void validate() throws JsonParseException, TolerableValidationException {
            Validation.requireNonNull(id, "id cannot be null");
            Validation.requireNonNull(state, "state cannot be null");
            Validation.requireNonNull(url, "url cannot be null");
            Validation.requireNonNull(variant, "variant cannot be null");
        }
    }

    public static class MinecraftProfileResponseCape {
        // ★★★ 1.1.6：补全披风字段（照 FCL，供微软换皮对话框读取披风列表）
        public String id;
        public String state;
        public String url;
        public String alias;
    }

    public static class MinecraftProfileResponse extends MinecraftErrorResponse implements Validation {
        @SerializedName("id")
        public UUID id;
        @SerializedName("name")
        public String name;
        @SerializedName("skins")
        public List<MinecraftProfileResponseSkin> skins;
        @SerializedName("capes")
        public List<MinecraftProfileResponseCape> capes;

        @Override
        public void validate() throws JsonParseException, TolerableValidationException {
            Validation.requireNonNull(id, "id cannot be null");
            Validation.requireNonNull(name, "name cannot be null");
            Validation.requireNonNull(skins, "skins cannot be null");
            Validation.requireNonNull(capes, "capes cannot be null");
        }
    }

    private static class MinecraftErrorResponse {
        public String path;
        public String errorType;
        public String error;
        public String errorMessage;
        public String developerMessage;
    }

    public static class NoMinecraftJavaEditionProfileException extends AuthenticationException {
    }

}
