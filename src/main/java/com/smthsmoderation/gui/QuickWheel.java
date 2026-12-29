package com.smthsmoderation.gui;

import com.smthsmoderation.action.WheelOptions;
import com.smthsmoderation.config.ActionsManager;
import com.smthsmoderation.config.ModerationAction;
import com.smthsmoderation.util.PlayerLookup;
import com.smthsmoderation.voice.PlayerFocus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.*;

/** A held overlay. It never replaces the chat screen or releases the game mouse. */
public final class QuickWheel {
    public static KeyMapping key;
    private static QuickWheel current;
    private final Screen parent;
    private final UUID id;
    private final String name;
    private final int cx,cy;
    private double x,y;
    private final int width,height;
    private final List<ModerationAction> choices=WheelOptions.layout(ActionsManager.actions);
    private static final int[] X={0,76,76,0,-76,-76},Y={-63,-31,31,63,31,-31};
    private final Item[] items=new Item[6];
    private record Item(String label,Glyph icon,int color,Runnable run,ModerationAction action){}
    private final LinkedHashMap<String,String> values=new LinkedHashMap<>();
    private List<String> options=List.of();
    private ModerationAction action;
    private String step;
    private boolean confirm;
    private int page,rootPage;
    private QuickWheel(Screen parent,String name,UUID id,int x,int y,int w,int h){
        this.parent=parent;this.name=name;this.id=id;
        width=w;height=h;
        int margin=114;
        cx=Math.clamp(x,margin,w-margin);
        cy=Math.clamp(y,Math.min(98,h-76),h-76);
        this.x=x;this.y=y;
        populate();
    }
    private static String tr(String key){return Component.translatable("smthsmoderation.wheel."+key).getString();}
    public static boolean active(){return current!=null;}
    public static void cancel(){current=null;}

    public static void begin(){
        var mc=Minecraft.getInstance();
        var cfg=ActionsManager.config;
        if(active() || !cfg.modEnabled || mc.level==null || mc.player==null || mc.getConnection()==null
            || mc.gui.overlay()!=null || !mc.isWindowActive())return;
        var window=mc.getWindow();
        int w=window.getGuiScaledWidth(),h=window.getGuiScaledHeight();
        if(w<228 || h<152)return;
        var parent=mc.gui.screen();
        int x=w/2,y=h/2;
        String name;
        if(parent instanceof ChatScreen && cfg.holdWheelChat){
            x=(int)mc.mouseHandler.getScaledXPos(window);
            y=(int)mc.mouseHandler.getScaledYPos(window);
            name=ChatTarget.at(mc,x,y);
        }else if(parent==null && cfg.holdWheelWorld && !mc.gui.hud.isHidden()){
            var player=PlayerFocus.aimed(mc);
            name=player==null?null:player.getGameProfile().name();
        }else return;
        if(name==null)return;
        var p=PlayerLookup.byName(name);
        if(p==null || p.getProfile().id().equals(mc.player.getUUID()))return;
        current=new QuickWheel(parent,p.getProfile().name(),p.getProfile().id(),x,y,w,h);
    }

    private boolean valid(Minecraft mc){
        return mc.gui.screen()==parent && mc.level!=null && mc.player!=null && mc.isWindowActive()
            && mc.gui.overlay()==null && mc.getConnection()!=null && mc.getConnection().getPlayerInfo(id)!=null
            && ActionsManager.config.modEnabled && mc.getWindow().getGuiScaledWidth()==width
            && mc.getWindow().getGuiScaledHeight()==height;
    }
    public static void tick(Minecraft mc){
        while(key.consumeClick()){} // KeyboardHandler handles press and release, including in chat.
        if(active() && !current.valid(mc))cancel();
    }
    public static boolean move(double dx,double dy){
        if(!active() || current.parent!=null)return false;
        var window=Minecraft.getInstance().getWindow();
        var a=current;
        a.x=Math.clamp(a.x+dx*a.width/window.getWidth(),a.cx-99,a.cx+99);
        a.y=Math.clamp(a.y+dy*a.height/window.getHeight(),a.cy-68,a.cy+68);
        return true;
    }
    private int pages(){
        int size=action==null?choices.size():options.size();
        int per=action==null?4:6;
        return Math.max(1,(size+per-1)/per);
    }
    public static void scroll(double amount){
        var a=current;
        if(a==null || a.pages()==1)return;
        a.page=Math.floorMod(a.page-(int)Math.signum(amount),a.pages());
        a.populate();
    }
    private void add(int slot,String label,Glyph glyph,int color,Runnable run){
        items[slot]=new Item(label,glyph,color,run,null);
    }
    static Glyph icon(String type){
        return switch(type.toLowerCase(Locale.ROOT)){
            case "mute","voice mute","voicemute"->Glyph.MUTE;
            case "ipban"->Glyph.SHIELD;
            case "ban","kick"->Glyph.BAN;
            case "warn"->Glyph.WARN;
            default->Glyph.GRID;
        };
    }
    private void populate(){
        if(parent==null){x=cx;y=cy;}
        Arrays.fill(items,null);
        if(action==null){
            boolean selected=PlayerFocus.selected(name);
            add(0,selected?tr("remove"):tr("add"),selected?Glyph.CLOSE:Glyph.PLUS,
                selected?0xFFFFAD87:0xFF8CE4BE,()->{
                    cancel();
                    var mc=Minecraft.getInstance();
                    if(!PlayerFocus.change(mc,name,parent!=null))
                        mc.gui.hud.setOverlayMessage(Component.translatable("smthsmoderation.focus.aim"),false);
                });
            add(3,tr("panel"),Glyph.GRID,0xFF9FC8FF,()->show(null));
            int[] slots={1,2,4,5};
            for(int j=0;j<4 && 4*page+j<choices.size();j++){
                var a=choices.get(4*page+j);
                if(a==null)continue;
                items[slots[j]]=new Item(a.type,icon(a.type),0xFFE0E9F7,()->start(a,false),a);
            }
        }else if(confirm){
            add(0,tr("confirm"),Glyph.CHECK,0xFFFFAD87,this::send);
            add(3,tr("back"),Glyph.BACK,Ui.TEXT,this::back);
        }else{
            for(int j=0;j<6 && page*6+j<options.size();j++){
                String value=options.get(page*6+j);
                add(j,value,step.equals("duration")?Glyph.CLOCK:Glyph.CHAT,0xFFB4D7FF,()->{
                    values.put(step,value);
                    advance();
                });
            }
        }
    }
    private void start(ModerationAction a,boolean quick){
        rootPage=page;
        action=a;
        if(quick)values.put("duration",a.quickDuration);
        if(quick)finish();else advance();
    }
    private void advance(){
        step=WheelOptions.next(action,values);
        if(step==null){finish();return;}
        options=WheelOptions.options(action,step);
        if(options.isEmpty()){show(action);return;}
        page=0;
        populate();
    }
    private void finish(){
        if(!WheelOptions.complete(action,values)){show(action);return;}
        if(!action.requiresConfirmation){send();return;}
        confirm=true;
        page=0;
        options=List.of();
        populate();
    }
    private void back(){
        confirm=false;
        if(!values.isEmpty()){
            values.pollLastEntry();
            advance();
        }else{
            action=null;
            page=rootPage;
            populate();
        }
    }
    private void send(){
        cancel();
        ModerationScreen.execute(name,action,Map.copyOf(values));
    }
    private void show(ModerationAction preset){
        cancel();
        var form=new ModerationScreen(name,id);
        if(preset!=null)form.preset(preset,values);
        Minecraft.getInstance().gui.setScreen(form);
    }
    private int halfWidth(int slot){return action==null && slot==0?49:36;}
    private boolean center(){return Math.abs(x-cx)<=35 && Math.abs(y-cy)<=23;}
    private Item hover(){
        if(center())return null;
        double dx=x-cx,dy=y-cy;
        for(int i=0;i<6;i++){
            if(Math.abs(dx-X[i])<=halfWidth(i) && Math.abs(dy-Y[i])<=11)return items[i];
        }
        if(parent!=null || Math.hypot(dx,dy)<32)return null;
        int slot=Math.floorMod((int)Math.round(Math.atan2(dx,-dy)*3/Math.PI),6);
        return items[slot];
    }
    public static void click(boolean right){
        var a=current;
        var mc=Minecraft.getInstance();
        if(a==null || !a.valid(mc)){cancel();return;}
        if(a.parent!=null){
            a.x=mc.mouseHandler.getScaledXPos(mc.getWindow());
            a.y=mc.mouseHandler.getScaledYPos(mc.getWindow());
        }
        var item=a.hover();
        if(item==null){
            if(!right && a.center()){
                if(a.action==null)cancel();else a.back();
            }
        }else if(!right)item.run.run();
        else if(item.action!=null && WheelOptions.quick(item.action))a.start(item.action,true);
    }
    public static void release(){cancel();}
    public static void draw(GuiGraphicsExtractor g,DeltaTracker dt){
        if(active() && current.parent==null && Minecraft.getInstance().gui.screen()==null)current.paint(g);
    }
    public static void chatDraw(GuiGraphicsExtractor g,int x,int y){
        if(active() && current.parent!=null){
            current.x=x;current.y=y;current.paint(g);
        }
    }
    private void paint(GuiGraphicsExtractor g){
        var font=Minecraft.getInstance().font;
        var hot=hover();
        if(cy>=97 && (action!=null || pages()>1 || hot!=null && font.width(hot.label)>51)){
            String caption=action==null?"":confirm?
                com.smthsmoderation.action.CommandTemplate.fill(action.commandTemplate,name,values):
                tr(step)+"  ·  "+action.type+" "+values.getOrDefault("duration","");
            if(!confirm && hot!=null && font.width(hot.label)>51)caption=hot.label;
            if(pages()>1)caption+=(caption.isEmpty()?"":"   ")+(page+1)+"/"+pages();
            caption=font.plainSubstrByWidth(caption,208);
            int size=font.width(caption)+14;
            Ui.box(g,cx-size/2,cy-96,size,17,Ui.BACKGROUND,confirm?Ui.RED:Ui.OUTLINE);
            g.text(font,caption,cx-size/2+7,cy-91,confirm?0xFFFFBBAC:Ui.TEXT,false);
        }
        for(int i=0;i<52;i++){
            double angle=i*Math.PI/26;
            int px=cx+(int)Math.round(Math.cos(angle)*42),py=cy+(int)Math.round(Math.sin(angle)*42);
            int slot=Math.floorMod((int)Math.round((angle+Math.PI/2)*3/Math.PI),6);
            boolean active=hot!=null && items[slot]==hot;
            int dot=active?2:1;
            g.fill(px,py,px+dot,py+dot,active?hot.color:0xB6BACDE6);
        }
        String label=font.plainSubstrByWidth(name,62);
        Ui.box(g,cx-34,cy-22,68,44,0xF6141921,action!=null && center()?0xFF80ACDE:0xFF495569);
        var info=Minecraft.getInstance().getConnection().getPlayerInfo(id);
        if(info!=null)Ui.head(g,info.getSkin().body().texturePath(),cx-8,cy-19,16);
        g.text(font,label,cx-font.width(label)/2,cy,Ui.TEXT,false);
        String hint="";
        if(action!=null)hint=tr("back");
        else if(hot!=null && hot.action!=null && WheelOptions.quick(hot.action))
            hint=tr("rmb")+" "+hot.action.quickDuration;
        else if(pages()>1)hint=(page+1)+"/"+pages();
        else hint=tr("select");
        hint=font.plainSubstrByWidth(hint,action==null?62:48);
        if(action!=null)Glyph.BACK.draw(g,cx-30,cy+10,0xFF95B9E6);
        g.text(font,hint,cx+(action==null?0:5)-font.width(hint)/2,cy+11,0xFF95B9E6,false);
        for(int i=0;i<6;i++){
            var item=items[i];
            if(item==null)continue;
            int half=halfWidth(i);
            int bx=cx+X[i]-half,by=cy+Y[i]-11;
            boolean on=item==hot;
            Ui.box(g,bx,by,half*2,22,on?0xFF274363:0xF5161B24,on?item.color:0xFF4C5869);
            item.icon.draw(g,bx+5,by+6,item.color);
            String text=font.width(item.label)>half*2-21?font.plainSubstrByWidth(item.label,half*2-30)+"…":item.label;
            g.text(font,text,bx+18,by+7,item.color,false);
        }
        if(parent==null){
            int px=(int)x,py=(int)y;
            if(hot!=null){
                for(int i=0;i<6;i++)if(items[i]==hot){px=cx+X[i];py=cy+Y[i]+10;break;}
            }
            g.fill(px-2,py-2,px+3,py+3,0xFF10141A);
            g.fill(px-1,py-1,px+2,py+2,0xFFFFFFFF);
        }
    }
}
