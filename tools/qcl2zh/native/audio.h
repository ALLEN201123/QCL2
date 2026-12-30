/* Only loaded for clients verified in Catalog. Method lengths are checked before setting
 * a breakpoint. Guard offsets follow ASTORE 4 (the nullable result of the music lookup).
 * The resource worker runs once, not in the world tick loop. No exception interception. */
typedef struct { const char *signature; int workerSize, musicSize, guard; } AudioPlan;
static const AudioPlan audioPlans[]={
    {NULL,0,0,0},
    {"Lcom/mojang/minecraft/c;",344,0,0}, /* 1 */
    {"Lnet/minecraft/client/h;",330,0,0}, /* 2 */
    {"Lnet/minecraft/client/h;",355,0,0}, /* 3 */
    {"Lnet/minecraft/client/i;",355,0,0}, /* 4 */
    {"Lnet/minecraft/client/j;",355,0,0}, /* 5 */
    {"Lnet/minecraft/client/j;",355,71,34}, /* 6 */
    {"Lnet/minecraft/client/j;",355,78,41}, /* 7 */
    {"Lnet/minecraft/client/i;",250,0,0}, /* 8 */
    {"Lnet/minecraft/client/l;",250,0,0}, /* 9 */
    {"Lct;",250,0,0}, /* 10 */
    {"Lct;",260,0,0}, /* 11 */
    {"Lcw;",130,0,0}, /* 12 */
    {"Lcx;",130,0,0}, /* 13 */
    {"Lcz;",130,0,0}, /* 14 */
    {"Lba;",130,0,0}, /* 15 */
    {"Laz;",130,0,0}, /* 16 */
    {"Lbb;",130,0,0}, /* 17 */
    {"Lbb;",147,0,0}, /* 18 */
    {"Lbe;",147,0,0}, /* 19 */
    {"Lbf;",147,0,0}, /* 20 */
    {"Lbf;",225,0,0}, /* 21 */
    {"Lbl;",225,0,0}, /* 22 */
    {"Lbn;",225,0,0}, /* 23 */
    {"Lbp;",225,0,0}, /* 24 */
    {"Lbw;",225,0,0}, /* 25 */
    {"Lnet/minecraft/client/BackgroundDownloader;",225,0,0}, /* 26 */
    {"Lbz;",225,0,0}, /* 27 */
    {"Lce;",225,0,0}, /* 28 */
    {"Lcr;",225,0,0}, /* 29 */
    {"Lcx;",225,0,0}, /* 30 */
    {"Lcz;",225,0,0}, /* 31 */
    {"Lbo;",225,0,0}, /* 32 */
    {"Lbt;",225,0,0}, /* 33 */
    {"Lbu;",225,0,0}, /* 34 */
    {"Lby;",225,0,0}, /* 35 */
    {"Lng;",225,0,0}, /* 36 */
};
static int audioId;
static jmethodID registerAudio, resourceEntry, musicEntry;
static jclass resourceClass, musicClass;
static int parseAudio(const char **cursor) {
    const char *s=*cursor;
    if (!*s || s[1]!='a' || s[2]!='u' || s[3]!='d' || s[4]!='i' || s[5]!='o') return 1;
    s+=6;
    if (*s<'1'||*s>'9') return 0;
    int id=*s++-'0';
    if (*s>='0'&&*s<='9') id=10*id+*s++-'0';
    if ((*s && *s!=',') || (size_t)id>=sizeof(audioPlans)/sizeof(audioPlans[0])) return 0;
    audioId=id;
    *cursor=s;
    return 1;
}
static int audioReady(void) {
    return !audioId || (resourceEntry && (!audioPlans[audioId].guard || musicEntry));
}
static void installAudio(jvmtiEnv *ti,JNIEnv *env,jclass type,int isMusic){
    const AudioPlan *p=&audioPlans[audioId];
    jclass *hold=isMusic?&musicClass:&resourceClass;
    jmethodID *slot=isMusic?&musicEntry:&resourceEntry;
    jint count=0;
    jmethodID *ids=NULL,match=NULL;
    jlocation start=0,end=0;
    if (*slot || (*ti)->GetClassMethods(ti,type,&count,&ids)) return;
    for (jint i=0;i<count;i++){
        char *name=NULL,*desc=NULL;
        jint flags=0;
        if ((*ti)->GetMethodModifiers(ti,ids[i],&flags) || (flags&(0x0008|0x0100|0x0400))) continue;
        if ((*ti)->GetMethodName(ti,ids[i],&name,&desc,NULL)) continue;
        int accept=same(name,isMusic?"a":"run") && same(desc,isMusic?"(FFF)V":"()V");
        drop(ti,name);drop(ti,desc);
        if(!accept) continue;
        if(match){match=NULL;break;}
        match=ids[i];
    }
    drop(ti,ids);
    if (!match || (*ti)->GetMethodLocation(ti,match,&start,&end) || start!=0 ||
        end+1!=(isMusic?p->musicSize:p->workerSize)) return;
    *hold=(jclass)(*env)->NewGlobalRef(env,type);
    if (failed(env)||!*hold) return;
    *slot=match;
    if ((*ti)->SetBreakpoint(ti,match,isMusic?p->guard:0)!=JVMTI_ERROR_NONE){
        *slot=NULL;
        (*env)->DeleteGlobalRef(env,*hold);
        *hold=NULL;
    }
}
static void guardMusic(jvmtiEnv *ti,JNIEnv *env,jthread thread,jlocation loc){
    if (loc!=audioPlans[audioId].guard) return;
    jobject song=NULL;
    if ((*ti)->GetLocalObject(ti,thread,0,4,&song)!=JVMTI_ERROR_NONE) return;
    if (!song) {
        (*ti)->ForceEarlyReturnVoid(ti,thread);
    } else {
        // This client only appends to the pool. Once populated, no further audio cost.
        (*env)->DeleteLocalRef(env,song);
        (*ti)->ClearBreakpoint(ti,musicEntry,loc);
    }
}
