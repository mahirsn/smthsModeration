package com.smthsmoderation.voice;

import java.util.Random;
import java.util.Arrays;

/** Reproducible synthetic RMS envelopes, not measurements of a population.
 * 100 three-second clips per case, same clips for every threshold pair.
 * 20 ms blocks with syllable attack, phrase gaps and variable microphone gain.
 */
public class VoiceCalibration {
    public static void main(String[] args) {
        for (int threshold : new int[]{-15,-13,-10}) {
            for (double duration : new double[]{0.2,0.3,0.4,0.5,1.5}) {
                int[] hits=new int[4];
                for (int type=0;type<4;type++) {
                    for(int clip=0;clip<100;clip++) {
                        if(triggered(type,clip,threshold,duration)) hits[type]++;
                    }
                }
                System.out.println(threshold+" "+duration+" normal/raised/pop/shout "+Arrays.toString(hits));
            }
        }
    }

    static boolean triggered(int type,int seed,int threshold,double duration) {
        var rng=new Random(1751L+seed*1000003L);
        double gain=rng.nextGaussian()*2.5;
        var analyzer=new VoiceAnalyzer();
        short[] pcm=new short[960];
        for(int i=0;i<150;) {
            int length=6+rng.nextInt(10);
            double peak=-22+gain+rng.nextGaussian()*3.5;
            if(type==1) peak+=5;
            for(int j=0;j<length && i<150;j++,i++) {
                double db=peak-9*Math.pow(2.0*j/length-1,2);
                if(i%50<7) db=-60;
                if(type==2 && i>=50 && i<55) db=-5;
                if(type==3 && i>=50 && i<85) db=-9+gain+rng.nextGaussian()*2;
                short amplitude=(short)Math.round(32767*Math.pow(10,Math.min(0,db)/20));
                // A bipolar signal gives exactly the desired RMS independent of pitch.
                for(int k=0;k<960;k++) pcm[k]=(k/80%2==0)?amplitude:(short)-amplitude;
                if(analyzer.push(pcm,1000+i*20,threshold,duration).contains(VoiceAnalyzer.Alert.LOUD))return true;
            }
        }
        return false;
    }
}
