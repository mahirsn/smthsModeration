package com.smthsmoderation.config;

/** Coordinates are fractions of the usable area, independent of GUI scale. */
public final class HudLayout {
    public Slot focus=new Slot(), speakers=new Slot(), alerts=new Slot();
    public static final class Slot {
        public double x=-1,y=-1;
        public int percent=100;
        public float scale(int width,int height,int w,int h){
            return Math.min(Math.clamp(percent,60,150)/100f,Math.min(width/(float)w,height/(float)h));
        }
        public int left(int width,int w,float scale,int fallback){
            return coordinate(x,width,w,scale,fallback);
        }
        public int top(int height,int h,float scale,int fallback){
            return coordinate(y,height,h,scale,fallback);
        }
        private int coordinate(double value,int size,int length,float scale,int fallback){
            int free=Math.max(0,size-(int)Math.ceil(length*scale));
            return value<0?Math.clamp(fallback,0,free):(int)Math.round(Math.clamp(value,0,1)*free);
        }
        public void move(double left,double top,int width,int height,int w,int h){
            float scale=scale(width,height,w,h);
            x=Math.clamp(left/Math.max(1,width-Math.ceil(w*scale)),0,1);
            y=Math.clamp(top/Math.max(1,height-Math.ceil(h*scale)),0,1);
        }
    }
}
