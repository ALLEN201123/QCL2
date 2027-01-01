/*
 * QCL 2 / Classic Chinese text layer. The embedded game VM loads this library at
 * startup, never by attaching to a running process. There is no class transformer.
 * Text: two entry breakpoints, width and draw. Optional world picker: suppress the
 * obsolete remote-list request and present a native sheet at the list frame.
 * No transformation, replacement classes, input hooks or client-file edits.
 */
#include <jni.h>
#include <jvmti.h>
#include <stddef.h>

static char target[192], jarText[1024], jarSaves[1024], jarAudio[1024], jarMotion[1024], menu[192], save[192], directory[1024];
static int mode;
static int humanOnly;
static jmethodID humanCtor, onSpawn;
static jclass bridgeText, bridgeSaves, bridgeAudio, bridgeMotion;
static jmethodID measure, resolve, paint, widthEntry, drawEntry;
static jclass pinned, menuClass;
static jmethodID listEntry, frameEntry, saveFrame, frame;
static jclass saveClass,pauseClass;
static jmethodID pauseEntry,pause24;
static int local24;
static int saveSeen;
static int textEnabled, menuEnabled;
static jrawMonitorID lock;
static jvmtiCapabilities caps;
static jvmtiEventCallbacks callbacks;
static char occupied;

static int same(const char *s,const char *t) {
    if (!s || !t) return 0;
    while (*s && *s==*t) { ++s; ++t; }
    return *s==*t;
}
static const char *namepart(const char *s,char *out) {
    size_t n=1;
    out[0]='L';
    while (*s && *s!=',') {
        char c=*s++;
        if (!((c>='a'&&c<='z') || (c>='A'&&c<='Z') || (c>='0'&&c<='9') || c=='_' || c=='/')) return NULL;
        if (n>=190 || (c=='/' && (n==1 || out[n-1]=='/'))) return NULL;
        out[n++]=c;
    }
    if (n<=1 || out[n-1]=='/' || *s!=',') return NULL;
    out[n++]=';';out[n]=0;
    return s+1;
}
static const char *pathpart(const char *p,char *out) {
    size_t n=0;
    while (*p && *p!=',') {
        if (n>=1023 || (unsigned char)*p<33 || (unsigned char)*p>126) return NULL;
        out[n++]=*p++;
    }
    out[n]=0;
    return n>0?p:NULL;
}
static int failed(JNIEnv *env);
static void drop(jvmtiEnv *ti,void *v);
#include "audio.h"
static int jarok(const char *p) {
    size_t n=0;
    if (same(p,"-")) return 1;
    while (p[n]) ++n;
    return n>=5 && same(p+n-4,".jar");
}
static int parse(const char *s) {
    if (!s || s[0]<'0' || s[0]>'8' || s[1]!=',') return 0;
    mode=s[0]-'0';
    s=namepart(s+2,target);
    if (!s) return 0;
    s=pathpart(s,jarText);
    if (!s || !*s || !jarok(jarText)) return 0;
    s=pathpart(s+1,jarSaves);
    if (!s || !*s || !jarok(jarSaves)) return 0;
    s=pathpart(s+1,jarAudio);
    if (!s || !*s || !jarok(jarAudio)) return 0;
    s=pathpart(s+1,jarMotion);
    if (!s || !jarok(jarMotion)) return 0;
    if (mode==8 && same(s,",human1") &&
        same(target,"Lcom/mojang/minecraft/character/Zombie;")) {
        if (same(jarMotion,"-")) return 0;
        humanOnly=1;
        return 1;
    }
    if (!parseAudio(&s)) return 0;
    if (!*s) return mode<8 || audioId;
    s=namepart(s+1,menu);
    if (!s) return 0;
    s=namepart(s,save);
    if (!s || same(menu,save) || same(target,menu)) return 0;
    s=pathpart(s,directory);
    if (s && *s && same(directory,"local24")) {
        if (!same(menu,"Lcom/mojang/minecraft/c/o;") || !same(save,"Lcom/mojang/minecraft/c/j;") ||
            !same(target,"Lcom/mojang/minecraft/c/k;")) return 0;
        local24=1;
        s=pathpart(s+1,directory);
    }
    return s && !*s;
}
static int failed(JNIEnv *env) {
    if (!(*env)->ExceptionCheck(env)) return 0;
    (*env)->ExceptionClear(env);
    return 1;
}
static void drop(jvmtiEnv *ti,void *v) {
    if (v) (*ti)->Deallocate(ti,(unsigned char *)v);
}
static void JNICALL entry(jvmtiEnv *ti,JNIEnv *env,jthread thread,jmethodID fn,jlocation loc) {
    if ((!bridgeText && !bridgeSaves && !bridgeAudio && !bridgeMotion) || (*env)->ExceptionCheck(env)) return;
    if (humanOnly) {
        // A single callback per new entity. Never suppress the constructor or trap a frame.
        jobject instance=NULL;
        if (fn==humanCtor && loc==58 && !(*ti)->GetLocalObject(ti,thread,0,0,&instance) && instance) {
            (*env)->CallStaticVoidMethod(env,bridgeMotion,onSpawn,instance);
            failed(env);
            (*env)->DeleteLocalRef(env,instance);
        }
        return;
    }
    if (fn==musicEntry) { guardMusic(ti,env,thread,loc);return; }
    if (loc && fn!=pauseEntry) return;
    if (fn==listEntry) {
        (*ti)->ForceEarlyReturnVoid(ti,thread);
        return;
    }
    if (fn!=widthEntry && fn!=drawEntry && fn!=frameEntry && fn!=saveFrame && fn!=pauseEntry && fn!=resourceEntry) return;
    void *active=NULL;
    if ((*ti)->GetThreadLocalStorage(ti,thread,&active) || active) return;
    if ((*ti)->SetThreadLocalStorage(ti,thread,&occupied)) return;
    jobject self=NULL,text=NULL,translated=NULL;
    jint handled=-1;
    if (fn==resourceEntry) {
        if ((*ti)->GetLocalObject(ti,thread,0,0,&self) || !self) goto cleanup;
        jboolean ok=(*env)->CallStaticBooleanMethod(env,bridgeAudio,registerAudio,self,(jint)audioId);
        if (!failed(env) && ok) handled=0;
        goto cleanup;
    }
    if (fn==pauseEntry) {
        if (!pause24 || (*ti)->GetLocalObject(ti,thread,0,0,&self) || !self) goto cleanup;
        if (!menuClass || !saveSeen) {
            (*env)->CallStaticVoidMethod(env,bridgeSaves,pause24,self,JNI_FALSE);
            if (failed(env)) goto cleanup;
        }
        if (menuClass && listEntry && frameEntry && saveSeen) {
            (*env)->CallStaticVoidMethod(env,bridgeSaves,pause24,self,JNI_TRUE);
            failed(env);
        }
        // The original pause initializer returns normally; never suppress a click or rendering here.
        goto cleanup;
    }
    if (fn==frameEntry || fn==saveFrame) {
        if ((*ti)->GetLocalObject(ti,thread,0,0,&self) || !self) goto cleanup;
        jboolean ok=(*env)->CallStaticBooleanMethod(env,bridgeSaves,frame,self);
        if (!failed(env) && ok) handled=0;
        goto cleanup;
    }
    if ((*ti)->GetLocalObject(ti,thread,0,1,&text) || !text) goto cleanup;
    if (fn==widthEntry) {
        jint value=(*env)->CallStaticIntMethod(env,bridgeText,measure,text);
        if (!failed(env) && value>=0) handled=value;
    } else {
        // Ordinary HUD counters and debug rows need no drawing arguments. On HotSpot
        // accessing each local from a breakpoint can require an additional VM operation.
        translated=(*env)->CallStaticObjectMethod(env,bridgeText,resolve,text);
        if (failed(env) || !translated) goto cleanup;
        jint x=0,y=0,color=0,shade=0;
        if ((*ti)->GetLocalObject(ti,thread,0,0,&self) || !self ||
            (*ti)->GetLocalInt(ti,thread,0,2,&x) ||
            (*ti)->GetLocalInt(ti,thread,0,3,&y) ||
            (*ti)->GetLocalInt(ti,thread,0,4,&color) ||
            (*ti)->GetLocalInt(ti,thread,0,5,&shade)) goto cleanup;
        jboolean ok=(*env)->CallStaticBooleanMethod(env,bridgeText,paint,self,translated,x,y,color,shade!=0);
        if (!failed(env) && ok) handled=0;
    }
cleanup:
    if (translated) (*env)->DeleteLocalRef(env,translated);
    if (text) (*env)->DeleteLocalRef(env,text);
    if (self) (*env)->DeleteLocalRef(env,self);
    (*ti)->SetThreadLocalStorage(ti,thread,NULL);
    if (handled<0) return;
    if (fn==widthEntry) (*ti)->ForceEarlyReturnInt(ti,thread,handled);
    else (*ti)->ForceEarlyReturnVoid(ti,thread);
}
static void JNICALL ready(jvmtiEnv *ti,JNIEnv *env,jthread thread,jclass type) {
    (void)thread;
    if ((*env)->ExceptionCheck(env)) return;
    char *signature=NULL;
    if ((*ti)->GetClassSignature(ti,type,&signature,NULL)) return;
    int isMenu=menuEnabled && same(menu,signature);
    int isSave=menuEnabled && same(save,signature);
    int isPause=menuEnabled && local24 && same(signature,"Lcom/mojang/minecraft/c/m;");
    int isResource=audioId && same(signature,audioPlans[audioId].signature);
    int isMusic=audioId && audioPlans[audioId].guard && same(signature,"Lnet/minecraft/client/e/c;");
    int match=isResource || isMusic || isPause || isMenu || isSave || ((textEnabled || humanOnly) && same(target,signature));
    drop(ti,signature);
    if (!match || (*ti)->RawMonitorEnter(ti,lock)) return;
    jint count=0;
    jmethodID *ids=NULL,one=NULL,two=NULL;
    if (isResource || isMusic) {
        installAudio(ti,env,type,isMusic);
        goto done;
    }
    jclass *hold=isMenu?&menuClass:&pinned;
    jmethodID *first=isMenu?&listEntry:&widthEntry;
    jmethodID *second=isMenu?&frameEntry:&drawEntry;
    if ((isPause?pauseClass!=NULL:(isSave?saveSeen:*hold!=NULL)) || (*ti)->GetClassMethods(ti,type,&count,&ids)) goto done;
    for (jint i=0;i<count;i++) {
        jint flags=0;
        char *name=NULL,*desc=NULL;
        if ((*ti)->GetMethodModifiers(ti,ids[i],&flags) || (flags&(0x0008|0x0100|0x0400))) continue;
        if ((*ti)->GetMethodName(ti,ids[i],&name,&desc,NULL)) continue;
        int a=(isMenu || isSave)?(same(name,"run") && same(desc,"()V")):same(desc,"(Ljava/lang/String;)I");
        int b=(isMenu || isSave)?(same(name,"a") && (same(desc,"(II)V") || same(desc,"(IIF)V"))):
                       same(desc,"(Ljava/lang/String;IIIZ)V");
        if (humanOnly) {
            a=same(name,"<init>") && same(desc,"(Lcom/mojang/minecraft/level/Level;FFF)V");
            b=same(name,"render") && same(desc,"(F)V");
        }
        if (isPause) { a=same(name,"a") && same(desc,"()V");b=0; }
        drop(ti,name);drop(ti,desc);
        if ((a && one) || (b && two)) goto done;
        if (a) one=ids[i];
        if (b) two=ids[i];
    }
    if (humanOnly) {
        // Exact rd-161348 constructor return and renderer shape, including the last BCI.
        jlocation begin=0,end=0;
        if (!one || !two || (*ti)->GetMethodLocation(ti,two,&begin,&end) || begin!=0 || end!=186 ||
            (*ti)->GetMethodLocation(ti,one,&begin,&end) || begin!=0 || end!=58) goto done;
        pinned=(jclass)(*env)->NewGlobalRef(env,type);
        if (failed(env) || !pinned) goto done;
        humanCtor=one;
        if ((*ti)->SetBreakpoint(ti,one,end)!=JVMTI_ERROR_NONE) {
            humanCtor=NULL;
            (*env)->DeleteGlobalRef(env,pinned);
            pinned=NULL;
        }
        goto done;
    }
    if (isPause) {
        jlocation begin=0,end=0;
        // The one known 0.24 pause initializer ends with return at BCI 291.
        if (!one || (*ti)->GetMethodLocation(ti,one,&begin,&end) || begin!=0 || end!=291) goto done;
        pauseClass=(jclass)(*env)->NewGlobalRef(env,type);
        if (failed(env) || !pauseClass) goto done;
        pauseEntry=one;
        if ((*ti)->SetBreakpoint(ti,one,end)!=JVMTI_ERROR_NONE) {
            pauseEntry=NULL;
            (*env)->DeleteGlobalRef(env,pauseClass);
            pauseClass=NULL;
        }
        goto done;
    }
    if (isSave) {
        // Classic 0.30 continues drawing a second panel after super. Intercept that override too.
        saveSeen=1;
        if (!two || !menuClass) goto done;
        saveClass=(jclass)(*env)->NewGlobalRef(env,type);
        if (failed(env) || !saveClass) goto done;
        saveFrame=two;
        if ((*ti)->SetBreakpoint(ti,two,0)!=JVMTI_ERROR_NONE) {
            saveFrame=NULL;
            (*env)->DeleteGlobalRef(env,saveClass);
            saveClass=NULL;
        }
        goto done;
    }
    if (!one || !two) goto done;
    *hold=(jclass)(*env)->NewGlobalRef(env,type);
    if (failed(env) || !*hold) goto done;
    *first=one;*second=two;
    if ((*ti)->SetBreakpoint(ti,one,0)!=JVMTI_ERROR_NONE) goto undo;
    if ((*ti)->SetBreakpoint(ti,two,0)!=JVMTI_ERROR_NONE) {
        (*ti)->ClearBreakpoint(ti,one,0);
        goto undo;
    }
    goto done;
undo:
    (*env)->DeleteGlobalRef(env,*hold);
    *hold=NULL; *first=NULL; *second=NULL;
done:
    if (audioReady() && (!textEnabled || pinned) && (!menuEnabled || (menuClass && saveSeen && (!local24 || pauseEntry))))
        (*ti)->SetEventNotificationMode(ti,JVMTI_DISABLE,JVMTI_EVENT_CLASS_PREPARE,NULL);
    drop(ti,ids);
    (*ti)->RawMonitorExit(ti,lock);
}
static int startMenu(JNIEnv *env,jclass type) {
    jmethodID init=(*env)->GetStaticMethodID(env,type,"worlds","(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Z");
    if (failed(env) || !init) return 0;
    frame=(*env)->GetStaticMethodID(env,type,"frame","(Ljava/lang/Object;)Z");
    if (failed(env) || !frame) return 0;
    if (local24) {
        pause24=(*env)->GetStaticMethodID(env,type,"pause24","(Ljava/lang/Object;Z)V");
        if (failed(env) || !pause24) return 0;
    }
    jstring a=(*env)->NewStringUTF(env,menu);
    if (failed(env) || !a) return 0;
    jstring b=(*env)->NewStringUTF(env,save);
    if (failed(env) || !b) return 0;
    jstring root=(*env)->NewStringUTF(env,directory);
    if (failed(env) || !root) return 0;
    jboolean ok=(*env)->CallStaticBooleanMethod(env,type,init,a,b,root);
    return !failed(env) && ok;
}
static void JNICALL start(jvmtiEnv *ti, JNIEnv *env,jthread thread) {
    (void)thread;
    if ((*env)->ExceptionCheck(env)) return;
    if (humanOnly) {
        jclass helper=(*env)->FindClass(env,"dev/qcl2/zh/HumanMotion");
        if (failed(env) || !helper) return;
        onSpawn=(*env)->GetStaticMethodID(env,helper,"spawned","(Ljava/lang/Object;)V");
        if (failed(env) || !onSpawn) return;
        bridgeMotion=(jclass)(*env)->NewGlobalRef(env,helper);
        if (failed(env) || !bridgeMotion) return;
        if ((*ti)->SetEventNotificationMode(ti,JVMTI_ENABLE,JVMTI_EVENT_BREAKPOINT,NULL)) return;
        (*ti)->SetEventNotificationMode(ti,JVMTI_ENABLE,JVMTI_EVENT_CLASS_PREPARE,NULL);
        return;
    }
    jclass type=NULL;
    if (!same(jarText,"-")) {
        type=(*env)->FindClass(env,"dev/qcl2/zh/TextBridge");
        if (failed(env)) type=NULL;
    }
    if (type && mode<8) {
        jmethodID setup=(*env)->GetStaticMethodID(env,type,"setup","(Ljava/lang/String;I)Z");
        if (!failed(env) && setup) measure=(*env)->GetStaticMethodID(env,type,"measure","(Ljava/lang/String;)I");
        if (!failed(env) && measure) resolve=(*env)->GetStaticMethodID(env,type,"resolve","(Ljava/lang/String;)Ljava/lang/String;");
        if (!failed(env) && resolve) paint=(*env)->GetStaticMethodID(env,type,"paintResolved","(Ljava/lang/Object;Ljava/lang/String;IIIZ)Z");
        if (!failed(env) && paint) {
            jstring path=(*env)->NewStringUTF(env,jarText);
            if (!failed(env) && path) {
                jboolean ok=(*env)->CallStaticBooleanMethod(env,type,setup,path,mode);
                textEnabled=!failed(env) && ok;
            }
        }
        if (!textEnabled) measure=resolve=paint=NULL;
    }
    jclass saves=NULL;
    if (menu[0] && !same(jarSaves,"-")) {
        saves=(*env)->FindClass(env,"dev/qcl2/zh/SavesBridge");
        if (failed(env)) saves=NULL;
    }
    menuEnabled=saves && startMenu(env,saves);
    jclass voice=NULL;
    if (audioId && !same(jarAudio,"-")) {
        voice=(*env)->FindClass(env,"dev/qcl2/zh/AudioBridge");
        if (failed(env)) voice=NULL;
        if (voice) {
            registerAudio=(*env)->GetStaticMethodID(env,voice,"resources","(Ljava/lang/Object;I)Z");
            if (failed(env) || !registerAudio) voice=NULL;
        }
        if (!voice) audioId=0;
    } else audioId=0;
    // A failed global reference disables only its own profile.
    if (textEnabled) {
        bridgeText=(jclass)(*env)->NewGlobalRef(env,type);
        if (failed(env) || !bridgeText) { textEnabled=0; measure=resolve=paint=NULL; }
    }
    if (menuEnabled) {
        bridgeSaves=(jclass)(*env)->NewGlobalRef(env,saves);
        if (failed(env) || !bridgeSaves) { menuEnabled=0; frame=pause24=NULL; }
    }
    if (audioId) {
        bridgeAudio=(jclass)(*env)->NewGlobalRef(env,voice);
        if (failed(env) || !bridgeAudio) { audioId=0; registerAudio=NULL; }
    }
    if (!textEnabled && !menuEnabled && !audioId) return;
    if ((*ti)->SetEventNotificationMode(ti,JVMTI_ENABLE,JVMTI_EVENT_BREAKPOINT,NULL)) return;
    (*ti)->SetEventNotificationMode(ti,JVMTI_ENABLE,JVMTI_EVENT_CLASS_PREPARE,NULL);
}
// Preserve the positional protocol. A rejected JAR must never reach FindClass.
static int addJar(jvmtiEnv *ti,char *path) {
    if (same(path,"-")) return 0;
    if ((*ti)->AddToBootstrapClassLoaderSearch(ti,path)==JVMTI_ERROR_NONE) return 1;
    path[0]='-'; path[1]=0;
    return 0;
}
JNIEXPORT jint JNICALL Agent_OnLoad(JavaVM *vm,char *options,void *reserved) {
    (void)reserved;
    jvmtiEnv *ti=NULL;
    if (lock || !parse(options)) return JNI_OK;
    if ((*vm)->GetEnv(vm,(void**)&ti,JVMTI_VERSION_1_2)!=JNI_OK || !ti) return JNI_OK;
    caps.can_access_local_variables=1;
    caps.can_generate_breakpoint_events=1;
    caps.can_force_early_return=!humanOnly;
    if ((*ti)->AddCapabilities(ti,&caps)) return JNI_OK;
    if ((*ti)->CreateRawMonitor(ti,"qcl2.zh",&lock)) return JNI_OK;
    if (humanOnly) {
        if (!addJar(ti,jarMotion)) return JNI_OK;
    } else {
        int active=0;
        if (mode<8) active+=addJar(ti,jarText);
        if (menu[0]) active+=addJar(ti,jarSaves);
        if (audioId) active+=addJar(ti,jarAudio);
        if (!active) return JNI_OK;
    }
    callbacks.VMInit=&start;callbacks.ClassPrepare=&ready;callbacks.Breakpoint=&entry;
    if ((*ti)->SetEventCallbacks(ti,&callbacks,sizeof(callbacks))) return JNI_OK;
    (*ti)->SetEventNotificationMode(ti,JVMTI_ENABLE,JVMTI_EVENT_VM_INIT,NULL);
    return JNI_OK;
}
