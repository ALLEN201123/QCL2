package dev.qcl2.zh;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

/** Only strings submitted to the old font renderer are considered. No game properties or String pool edits. */
final class Labels {
    private final Map<String,String> book=new HashMap<>();
    private final boolean fontOnly,classic;
    private static final Pattern SLOT=Pattern.compile("^(World|Level|Slot) ([0-9]{1,3})(.*)$");
    private static final Pattern NUMBER=Pattern.compile("^[+-]?[0-9]{1,9}(?:[.][0-9]{1,2})?%?$");
    private static final String[] DYNAMIC={"World Name","Score","Seed","Level name","Server IP","IP address",
        "Generating level","Building terrain","Loading level","Saving chunks","Time","World","Level","Server Name"};
    private static final String[] PROGRESS={"Generating level","Building terrain","Saving chunks","Generating terrain",
        "Preparing spawn area","Loading level","Loading world","Saving world","Downloading terrain",
        "Creating world","Loading","Saving","Connecting","Generating world","Connecting to the server"};
    Labels(InputStream src,int mode)throws IOException{
        classic=(mode&3)==0;fontOnly=(mode&4)!=0;
        try(BufferedReader r=new BufferedReader(new InputStreamReader(src,StandardCharsets.UTF_8))){
            for(String row;(row=r.readLine())!=null;){
                if(row.isEmpty()||row.charAt(0)=='#')continue;
                int tab=row.indexOf('\t');
                if(tab<1||tab==row.length()-1||row.indexOf('\t',tab+1)>=0)throw new IOException("Invalid label");
                if(book.put(row.substring(0,tab),row.substring(tab+1))!=null)throw new IOException("Duplicate label");
            }
        }
        if(book.size()<1000)throw new IOException("Incomplete label data");
        if((mode&3)<2){
            book.put("tile.grass.name","草");book.put("Grass","草");
            book.put("tile.stoneSlab.cobble.name","石台阶");
        }
        if((mode&3)<3)book.put("menu.mods","模组与材质包");
        else book.put("menu.mods","材质包");
        book.put("Level","关卡");book.put("Slot","槽位");book.put("Seed","种子");
        book.put("Time","时间");book.put("Level name","关卡名称");
        book.put("Server IP","服务器 IP");book.put("IP address","IP 地址");
        book.put("Saving","正在保存");book.put("Loading","正在载入");
        book.put("Connecting","正在连接");book.put("Connecting to the server","正在连接服务器");
        book.put("Downloading terrain","正在下载地形");
    }
    static boolean cjk(char c){
        return c>='\u2e80' && c<='\u9fff'||c>='\uf900'&&c<='\ufaff'||c>='\uff01'&&c<='\uffef';
    }
    int color(String s,int i){
        if(i+1>=s.length())return -1;
        char c=s.charAt(i);
        if(c!='§' && !(classic && c=='&'))return -1;
        char v=Character.toLowerCase(s.charAt(i+1));
        return v=='r'?16:"0123456789abcdef".indexOf(v);
    }
    private static boolean in(String key,String[] set){
        for(String value:set)if(value.equals(key))return true;
        return false;
    }
    private String label(String s){
        String direct=book.get(s);
        if(direct!=null)return direct;
        if(s.endsWith("...")||s.endsWith("..")||s.endsWith("…")){
            int n=s.endsWith("...")?3:s.endsWith("..")?2:1;
            String key=s.substring(0,s.length()-n);
            String stem=book.get(key);
            if(stem!=null && !stem.endsWith("…"))return stem+"…";
        }
        int i=s.indexOf(':');
        if(i>=2 && i<=32){
            String key=s.substring(0,i);
            String head=book.get(key);
            if(head!=null){
                String right=s.substring(i+1).trim();
                if(right.isEmpty())return head+"：";
                String translated=book.get(right);
                if(in(key,DYNAMIC))return head+"："+right;
                if(translated!=null)return head+"："+translated;
                if(NUMBER.matcher(right).matches())return head+"："+right;
                if(color(right,0)>=0) {
                    String tail=right.substring(2);
                    String value=book.get(tail);
                    if(value!=null || NUMBER.matcher(tail).matches())return head+"："+right.substring(0,2)+(value==null?tail:value);
                }
            }
        }
        if(s.startsWith("World ")||s.startsWith("Level ")||s.startsWith("Slot ")){
            Matcher m=SLOT.matcher(s);
            if(m.matches()){
                String extra=m.group(3);
                if(extra.isEmpty() || extra.startsWith(" (") || extra.startsWith(" - "))
                    return book.get(m.group(1))+" "+m.group(2)+extra;
            }
        }
        if(s.endsWith("%")){
            int pos=s.lastIndexOf(' ');
            if(pos>0){
                String key=s.substring(0,pos);
                if(in(key,PROGRESS)&&NUMBER.matcher(s.substring(pos+1)).matches())return book.get(key)+s.substring(pos);
            }
        }
        return null;
    }
    String resolve(String input) {
        if(input==null || input.isEmpty() || input.length()>4096)return null;
        boolean hasCjk=false;
        for(int i=0;i<input.length();i++){
            char c=input.charAt(i);
            if(c=='\n'||c=='\r'||c=='\0')return null;
            if(cjk(c))hasCjk=true;
        }
        // Preserve player text; only display existing CJK in chat, don't translate it.
        if(hasCjk)return input;
        if(fontOnly||input.length()>256)return null;
        int left=0,right=input.length();
        while(left<right){
            if(input.charAt(left)==' ')left++;
            else if(color(input,left)>=0)left+=2;
            else break;
        }
        while(right>left){
            if(input.charAt(right-1)==' ')right--;
            else if(right-left>=2 && color(input,right-2)>=0)right-=2;
            else break;
        }
        if(left>=right || input.charAt(left)=='<' || input.charAt(left)=='/' || input.charAt(left)=='[')return null;
        String word=label(input.substring(left,right));
        if(word==null)return null;
        return left==0 && right==input.length()?word:input.substring(0,left)+word+input.substring(right);
    }
}
