package com.smthsmoderation.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Text input shared by the command form and all settings pages. */
final class PanelField extends EditBox {
    PanelField(Font font,int x,int y,int width,int height,Component label) {
        super(font,x+5,y+(height-9)/2,width-10,10,label);
        setBordered(false);
        setTextShadow(false);
        setTextColor(Ui.TEXT);
    }

    @Override public void extractWidgetRenderState(GuiGraphicsExtractor g,int mx,int my,float dt) {
        Ui.box(g,getX()-5,getY()-4,getWidth()+10,18,0xFF121419,isFocused()?0xFF50759A:0xFF343943);
        super.extractWidgetRenderState(g,mx,my,dt);
    }

    @Override public boolean isMouseOver(double mx,double my) {
        return visible && active && mx>=getX()-5 && mx<getX()+getWidth()+5 && my>=getY()-4 && my<getY()+14;
    }
}
