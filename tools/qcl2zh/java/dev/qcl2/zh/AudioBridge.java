package dev.qcl2.zh;

/** Audio domain entry: legacy resource remap. Self-contained in its own JAR. */
public final class AudioBridge {
    public static boolean resources(Object worker,int profile){
        return LocalAudio.register(worker,profile);
    }
}
