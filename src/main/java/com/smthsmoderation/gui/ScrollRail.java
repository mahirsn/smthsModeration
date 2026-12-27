package com.smthsmoderation.gui;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Keep the hit area wider than the visible thumb for touch input. */
final class ScrollRail extends AbstractWidget {
    private final int max, thumb;
    private final IntSupplier position;
    private final IntConsumer change;

    ScrollRail(int x,int y,int height,int total,int visible,IntSupplier position,IntConsumer change) {
        super(x,y,10,height,Component.translatable("gui.scrollbar"));
        this.max=total-visible;
        this.thumb=Math.clamp(height*visible/total,12,height-1);
        this.position=position;
        this.change=change;
    }
    private void move(double y) {
        int next=Math.clamp(Math.round((y-getY()-thumb*0.5)*max/(height-thumb)),0,max);
        if(next!=position.getAsInt()) change.accept(next);
    }
    @Override public void onClick(MouseButtonEvent e,boolean twice){move(e.y());}
    @Override protected void onDrag(MouseButtonEvent e,double dx,double dy){move(e.y());}
    @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        int top=getY()+(height-thumb)*position.getAsInt()/max;
        g.fill(getX()+4,getY(),getX()+6,getY()+height,0xFF30343C);
        g.fill(getX()+3,top,getX()+7,top+thumb,isHovered()?0xFFAEBED7:0xFF667285);
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput out){defaultButtonNarrationText(out);}
}
