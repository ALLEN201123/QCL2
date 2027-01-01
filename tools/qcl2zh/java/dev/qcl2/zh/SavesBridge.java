package dev.qcl2.zh;

/** Saves domain entry: the native world picker sheet. Self-contained in its own JAR. */
public final class SavesBridge {
    private static volatile WorldPicker picker;
    public static synchronized boolean worlds(String menu,String saving,String folder){
        if(picker!=null)return false;
        try{
            picker=new WorldPicker(menu,saving,folder);
            System.err.println("[QCL2-SAVES] local picker ready");
            return true;
        }catch(Exception|LinkageError unavailable){
            System.err.println("[QCL2-SAVES] inactive: "+unavailable.getClass().getSimpleName());
            return false;
        }
    }
    /** Only reached for the SHA-pinned Classic 0.24 survival test, with the picker enabled. */
    public static void pause24(Object screen,boolean armed){
        if(picker==null||screen==null)return;
        try{ClassicIndex.pause(screen,armed);}
        catch(ReflectiveOperationException|RuntimeException|LinkageError mismatch){
            System.err.println("[QCL2-SAVES] Original pause menu: "+mismatch.getClass().getSimpleName());
        }
    }
    public static boolean frame(Object screen){
        WorldPicker p=picker;
        return p!=null && p.frame(screen);
    }
}
