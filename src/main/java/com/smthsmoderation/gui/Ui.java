package com.smthsmoderation.gui;

import com.smthsmoderation.voice.VoiceAnalyzer.Alert;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class Ui {
    public static final int BACKGROUND = 0xF518191E, OUTLINE = 0xFF383B44, TEXT = 0xFFF3F4FA,
        MUTED = 0xFFB8BCCA, CARD_HOVER = 0xFF292B32, OUTLINE_HOVER = 0xFF464953,
        RED = 0xFFFF8888, PURPLE = 0xFFBEAEFF;
    public static void box(GuiGraphicsExtractor g,int x,int y,int w,int h,int fill,int border) {
        g.fill(x,y,x+w,y+h,border);
        g.fill(x+1,y+1,x+w-1,y+h-1,fill);
    }
    public static void head(GuiGraphicsExtractor g,Identifier skin,int x,int y,int size) {
        for (int u : new int[]{8,40})
            g.blit(RenderPipelines.GUI_TEXTURED,skin,x,y,u,8,size,size,8,8,64,64);
    }
    public static void text(GuiGraphicsExtractor g,Component label,int x,int y,int width,int color) {
        var font = Minecraft.getInstance().font;
        g.text(font,font.plainSubstrByWidth(label.getString(),Math.max(0,width)),x,y,color,false);
    }
    public static void alertIcon(GuiGraphicsExtractor g,Alert alert,int x,int y,int color) {
        for(int i=0;i<4;i++){
            int height = alert == Alert.LOUD ? 2+i*2 : (i%2==0 ? 4 : 7);
            g.fill(x+i*3,y+8-height,x+i*3+2,y+8,color);
        }
    }
}
