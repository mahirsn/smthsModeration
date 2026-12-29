package com.smthsmoderation.gui;

import com.google.gson.Gson;
import com.smthsmoderation.config.HudLayout;
import com.smthsmoderation.util.PlayerLookup;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class HudEditor extends Screen {
    private final Screen parent;
    private final Consumer<HudLayout> accept;
    private HudLayout layout;
    private int selected,dx,dy;
    private boolean snapX,snapY;
    private boolean dragging,barTop;
    private static final int[] W={160,138,240},H={132,26,122};
    public HudEditor(Screen parent,HudLayout current,Consumer<HudLayout> accept){
        super(Component.literal("HUD"));
        this.parent=parent;this.accept=accept;
        var gson=new Gson();
        layout=gson.fromJson(gson.toJson(current),HudLayout.class);
    }
    private HudLayout.Slot slot(int i){return i==0?layout.speakers:i==1?layout.focus:layout.alerts;}
    private float scale(int i){return slot(i).scale(width,height,W[i],H[i]);}
    private int left(int i){return slot(i).left(width,W[i],scale(i),switch(i){
        case 0->5;case 1->(width-Math.round(W[i]*scale(i)))/2;default->width-Math.round(W[i]*scale(i))-6;});}
    private int top(int i){return slot(i).top(height,H[i],scale(i),i==0?height/2-40-Math.round(22*scale(i)):i==1?7:30);}
    private int bar(){return barTop?4:height-29;}
    private void key(int x,int w,String text,Runnable run){
        addRenderableWidget(new ActionButton(font,x,bar()+2,w,20,text.startsWith("smths")?Component.translatable(text):Component.literal(text),Ui.CARD_HOVER,run));
    }
    @Override protected void init(){
        clearWidgets();
        int x=width/2-143;
        key(x,23,"-",()->zoom(-5));
        key(x+63,23,"+",()->zoom(5));
        key(x+90,24,barTop?"v":"^",()->{barTop=!barTop;init();});
        key(x+118,53,"smthsmoderation.hud.reset",()->layout=new HudLayout());
        key(x+175,52,"smthsmoderation.moderate.cancel",this::onClose);
        key(x+231,55,"smthsmoderation.editor.apply",()->{accept.accept(layout);onClose();});
    }
    private void zoom(int n){slot(selected).percent=Math.clamp(slot(selected).percent+n,60,150);}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){Minecraft.getInstance().gui.setScreen(parent);}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(super.mouseClicked(e,twice))return true;
        if(e.button()!=com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT)return false;
        for(int n=0;n<3;n++){
            int i=(selected+n)%3;
            int x=(int)e.x()-left(i),y=(int)e.y()-top(i);
            if(x>=0 && x<W[i]*scale(i) && y>=0 && y<(i==0?44:H[i])*scale(i)){
                selected=i; dragging=true;dx=x;dy=y;return true;
            }
        }
        return false;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double mx,double my){
        if(!dragging)return super.mouseDragged(e,mx,my);
        int midX=(width-Math.round(W[selected]*scale(selected)))/2;
        int midY=(height-Math.round((selected==0?44:H[selected])*scale(selected)))/2;
        snapX=Math.abs(e.x()-dx-midX)<=4;
        snapY=Math.abs(e.y()-dy-midY)<=4;
        slot(selected).move(snapX?midX:e.x()-dx,snapY?midY:e.y()-dy,width,height,W[selected],H[selected]);
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){
        dragging=snapX=snapY=false;
        return super.mouseReleased(e);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float dt){
        g.fill(0,0,width,height,0x49000000);
        if(snapX)g.fill(width/2,0,width/2+1,height,0xB579B9FF);
        if(snapY)g.fill(0,height/2,width,height/2+1,0xB579B9FF);
        for(int j=1;j<=3;j++){
            int i=(selected+j)%3;
            g.pose().pushMatrix();
            g.pose().translate(left(i),top(i)).scale(scale(i),scale(i));
            int border=i==selected?0xFF83B8FF:Ui.OUTLINE_HOVER;
            int count=i==0?2:i==1?1:3;
            int h=i==0?22:i==1?26:42;
            for(int k=0;k<count;k++){
                int y=k*h;
                Ui.box(g,0,y,W[i],h-2,Ui.BACKGROUND,border);
                String name=k==0?"Atlas":k==1?"Mira":"Deniz";
                if(i!=1)Ui.head(g,PlayerLookup.skin(name),5,y+4,i==2?24:12);
                if(i==2){
                    g.text(font,name,36,y+7,Ui.TEXT,false);
                    g.text(font,Component.translatable("smthsmoderation.alert.loud"),36,y+21,Ui.MUTED,false);
                    g.text(font,"LVL "+(4-k),200,y+7,com.smthsmoderation.voice.AlertWindow.color(4-k),false);
                }else if(i==1){
                    Ui.head(g,PlayerLookup.skin("Atlas"),6,3,18);
                    Ui.head(g,PlayerLookup.skin("Mira"),28,3,18);
                    g.text(font,Component.translatable("smthsmoderation.focus.target"),52,8,Ui.TEXT,false);
                    g.text(font,com.smthsmoderation.voice.PlayerFocus.key.getTranslatedKeyMessage(),W[i]-19,8,0xFF94C8FF,false);
                }
                else{
                    g.text(font,name,23,y+4,Ui.TEXT,false);
                    g.text(font,k==0?"-6 dB":"-24 dB",110,y+4,Ui.MUTED,false);
                    g.fill(23,y+14,k==0?151:86,y+16,k==0?Ui.RED:Ui.TEXT);
                }
            }
            g.pose().popMatrix();
        }
        String title=Component.translatable("smthsmoderation.hud.part"+selected).getString();
        int tw=font.width(title)+18,ty=barTop?bar()+26:bar()-19;
        Ui.box(g,(width-tw)/2,ty,tw,18,Ui.BACKGROUND,Ui.OUTLINE);
        g.text(font,title,(width-tw)/2+9,ty+5,0xFF94C8FF,false);
        Ui.box(g,width/2-146,bar(),292,25,Ui.BACKGROUND,Ui.OUTLINE);
        g.text(font,slot(selected).percent+"%",width/2-113,bar()+8,Ui.TEXT,false);
        super.extractRenderState(g,mx,my,dt);
    }
}
