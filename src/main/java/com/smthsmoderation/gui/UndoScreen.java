package com.smthsmoderation.gui;

import com.smthsmoderation.action.CommandTemplate;
import com.smthsmoderation.action.Undo;
import com.smthsmoderation.config.ActionsManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class UndoScreen extends Screen {
    private final Screen parent;
    private final Undo.Entry entry;
    private ActionButton send;
    public UndoScreen(Screen parent,Undo.Entry entry){
        super(Component.translatable("smthsmoderation.moderate.undo"));
        this.parent=parent;this.entry=entry;
    }
    @Override public void onClose(){Minecraft.getInstance().gui.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        int x=width/2,y=height/2;
        addRenderableWidget(new ActionButton(font,x-108,y+20,102,20,
            Component.translatable("smthsmoderation.moderate.cancel"),Ui.CARD_HOVER,this::onClose));
        send=addRenderableWidget(new ActionButton(font,x+6,y+20,102,20,
            Component.translatable("smthsmoderation.undo.send"),0xFF783838,()->{
                var mc=Minecraft.getInstance();
                var connection=mc.getConnection();
                if(connection==null || !ActionsManager.config.modEnabled || !Undo.SESSION.consume(entry,System.currentTimeMillis()))return;
                connection.sendCommand(CommandTemplate.stripLeadingSlash(entry.command()));
                mc.gui.setScreen(null);
            }));
        tick();
    }
    @Override public void tick(){
        send.active=Undo.SESSION.get(entry.name(),System.currentTimeMillis())==entry
            && font.width(entry.command())<=Math.min(300,width-32);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float dt){
        int w=Math.min(320,width-12),x=(width-w)/2,y=height/2;
        g.fill(0,0,width,height,0x60000000);
        Ui.box(g,x,y-56,w,108,Ui.BACKGROUND,Ui.OUTLINE);
        Ui.text(g,Component.literal(entry.name()+"    /    "+entry.action()),x+10,y-45,w-20,Ui.TEXT);
        Ui.text(g,Component.literal(entry.command()),x+10,y-25,w-20,0xFF93BEFF);
        Ui.text(g,Component.translatable(send.active?"smthsmoderation.undo.check":"smthsmoderation.undo.unavailable"),x+10,y-5,w-20,Ui.MUTED);
        super.extractRenderState(g,mx,my,dt);
    }
}
