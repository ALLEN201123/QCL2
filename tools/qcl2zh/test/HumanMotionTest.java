package dev.qcl2.zh;

import java.util.Random;

/** Standalone CPU regression for the launch-time phase correction. No client classes or assets required. */
public final class HumanMotionTest {
    private static double phase(long ns,float seed) {
        return ns / 1.0e9 * 10.0 + seed;
    }
    private static void check(boolean ok,String what){
        if(!ok)throw new AssertionError(what);
    }
    public static void main(String[] args) {
        final double[] rates={1,.83,.6662,.2312,.2812};
        final Random rng=new Random(161348);
        int checks=0,before=0,after=0;
        for(int hours:new int[]{-720,0,1,24,72,168,720,4320,8760}) {
            long ns=hours*3600000000000L+12345678L;
            for(int sample=0;sample<100;sample++){
                float seed=sample==0?0:sample==1?1239813:rng.nextFloat()*1239813;
                float fixed=HumanMotion.offset(ns,seed);
                double value=phase(ns,fixed);
                check(Math.abs(value)<=15708.0+Math.ulp(fixed),"bounded origin");
                for(double rate:rates){
                    double shifted=((double)fixed-seed)*rate;
                    double error=Math.abs(Math.IEEEremainder(shifted,2*Math.PI));
                    check(error<=.501*Math.ulp(fixed)*rate+1e-6,"only float rounding left");
                }
                for(int hz:new int[]{30,60,90,120,144}) {
                    for(int age:new int[]{0,1,6,12}) {
                        long start=ns+age*3600000000000L;
                        float last=(float)phase(start,fixed);
                        for(int f=1;f<=hz;f++) {
                            long t=start+Math.round(f*1.0e9/hz);
                            float next=(float)phase(t,fixed);
                            check(next>last,"repeated pose "+hours+"h "+age+"h "+hz+"Hz");
                            check(Math.abs((next-last)-10.0/hz)<=Math.ulp(next)+Math.ulp(last),"speed");
                            last=next;
                            checks++;
                        }
                    }
                }
                if(hours==720){
                    for(int i=1;i<=60;i++){
                        long a=ns+Math.round((i-1)*1e9/60),b=ns+Math.round(i*1e9/60);
                        if((float)phase(a,seed)!=(float)phase(b,seed))before++;
                        if((float)phase(a,fixed)!=(float)phase(b,fixed))after++;
                    }
                }
            }
        }
        check(before==500 && after==6000,"30-day control");
        System.out.println("PASS HumanMotion: "+checks+" transitions; 30-day initial clock @60Hz: "+before+" -> "+after+" / 6000");
    }
}
