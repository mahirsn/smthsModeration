package com.smthsmoderation.gui;

import com.google.gson.Gson;
import com.smthsmoderation.action.TimeUtils;
import com.smthsmoderation.action.WheelOptions;
import com.smthsmoderation.config.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.io.IOException;
import java.util.*;
import java.util.function.*;

public class SettingsPanel extends Screen {
    private enum Page {
        ACTIONS("config.tab.actions"), GENERAL("config.tab.general"), VOICE("config.tab.voice"),
        LEVELS("voice.levels"), ALERTS("voice.alerts"), LOGS("config.tab.logs"), WHEEL("wheel.title"), DETAILS("editor.details"),
        QUICK("wheel.quick"), VARIABLES("editor.variables"), MULTIPLIER("editor.multiplier");
        final String key;
        Page(String key){this.key=key;}
    }
    private static final Gson JSON=new Gson();
    private static final int PRIMARY=0xFF314F80, DANGER=0xFF743B45;
    private final Screen parent;
    private ModConfig config=copy(ActionsManager.config,ModConfig.class);
    private final List<ModerationAction> actions=new ArrayList<>();
    private final List<IntConsumer> rows=new ArrayList<>();
    private final List<Consumer<GuiGraphicsExtractor>> decorations=new ArrayList<>();
    private Page page=Page.ACTIONS;
    private int x,y,w,h,left,area,offset,index,variable;
    private int wheelPage, picking=-1;
    private ModerationAction draft;
    private String color,problem="";
    private boolean dirty,editingChanged,deleting,discarding,replaceUrl;
    private String replacement="";
    private ActionButton saveButton;

    private static <T> T copy(T value,Class<T> type){return JSON.fromJson(JSON.toJson(value),type);}
    public SettingsPanel(Screen parent) {
        super(Component.literal("SmthsModeration"));
        this.parent=parent;
        for(var action:ActionsManager.actions) actions.add(copy(action,ModerationAction.class));
    }
    private Component tr(String key){return Component.translatable("smthsmoderation."+key);}
    private boolean changed(){return draft==null?dirty:editingChanged;}
    private void mark(){
        if(draft==null) dirty=true; else editingChanged=true;
        problem="";
        if(saveButton!=null) saveButton.active=true;
    }
    private void show(Page next){
        picking=-1;
        page=next;
        offset=0;
        problem="";
        deleting=discarding=false;
        init();
    }
    private void leave(){
        if(draft!=null){
            draft=null;
            editingChanged=false;
            show(Page.ACTIONS);
        }else Minecraft.getInstance().gui.setScreen(parent);
    }
    @Override public void onClose(){
        if(picking>=0){show(Page.WHEEL);return;}
        if(discarding || deleting){discarding=deleting=false;init();}
        else if(changed()){discarding=true;init();}
        else leave();
    }
    @Override public boolean isPauseScreen(){return false;}

    private void edit(int i){
        index=i;
        variable=0;
        editingChanged=i<0;
        draft=i<0?new ModerationAction():copy(actions.get(i),ModerationAction.class);
        if(i<0) draft.variables.add(new CommandVariable("reason","",false));
        color=String.format("#%06X",draft.buttonColor & 0xFFFFFF);
        show(Page.DETAILS);
    }
    private void fail(Page target,String key){
        show(target);
        problem=key;
    }
    private void save(){
        if(draft!=null){
            if(draft.type.isBlank() || draft.commandTemplate.isBlank() || !color.matches("#?[0-9a-fA-F]{6}")){
                fail(Page.DETAILS,"editor.invalid");return;
            }
            if(!draft.quickDuration.isBlank() && !com.smthsmoderation.action.WheelOptions.validTime(draft.quickDuration)){
                fail(Page.QUICK,"wheel.badtime");return;
            }
            if(!draft.undoCommand.isBlank() && !com.smthsmoderation.action.Undo.valid(draft.undoCommand)){
                fail(Page.DETAILS,"wheel.invalid");return;
            }
            Set<String> names=new HashSet<>();
            for(int i=0;i<draft.variables.size();i++){
                String name=draft.variables.get(i).name.trim();
                if(name.isEmpty() || name.contains("%") || name.matches(".*\\s.*") || name.equals("player") || !names.add(name)){
                    variable=i;fail(Page.VARIABLES,"editor.bad_variable");return;
                }
                draft.variables.get(i).name=name;
            }
            if(draft.smartMultiplierEnabled && (TimeUtils.parseMinutes(draft.basePenaltyTime)<=0 || !names.contains(draft.targetVariableForPM))){
                fail(Page.MULTIPLIER,"editor.bad_multiplier");return;
            }
            draft.buttonColor=0xFF000000 | Integer.parseInt(color.replace("#",""),16);
            draft.requiresReason=draft.commandTemplate.contains("%reason%");
            draft.requiresDuration=draft.commandTemplate.contains("%duration%");
            if(index<0) actions.addFirst(draft); else actions.set(index,draft);
            dirty=true;
            leave();
            return;
        }
        try {
            if(!JSON.toJson(actions).equals(JSON.toJson(ActionsManager.actions))) {
                List<ModerationAction> saved=new ArrayList<>();
                for(var a:actions) saved.add(copy(a,ModerationAction.class));
                ActionsManager.storeActions(saved);
            }
            if(!JSON.toJson(config).equals(JSON.toJson(ActionsManager.config)))
                ActionsManager.storeConfig(copy(config,ModConfig.class));
            dirty=false;
            replaceUrl=false;replacement="";
            show(page);
        } catch(IOException e){problem="config.error";}
    }

    private ActionButton button(int bx,int by,int width,int height,Component label,int fill,Runnable run){
        return addRenderableWidget(new ActionButton(font,bx,by,width,height,label,fill,run));
    }
    private ActionButton icon(int bx,int by,String key,Glyph glyph,Runnable run){
        return button(bx,by,20,20,tr(key),0,run).icon(glyph);
    }
    private void toggle(String key,boolean value,Consumer<Boolean> setter){
        rows.add(by->button(left,by,area,20,tr(key),0,()->{setter.accept(!value);mark();init();}).toggle(value));
    }
    private void caption(int by,String key,int space){
        decorations.add(g->Ui.text(g,tr(key),left+6,by+6,space-10,Ui.MUTED));
    }
    private void number(String key,double value,double min,double max,double step,String unit,DoubleConsumer setter){
        rows.add(by->{
            int end=left+area;
            caption(by,key,area-103);
            DoubleConsumer change=delta->{
                setter.accept(Math.clamp(Math.round((value+delta)*100.0)/100.0,min,max));
                mark();init();
            };
            button(end-101,by,20,20,Component.literal("-"),GuiUtil.SURFACE,()->change.accept(-step)).active=value>min;
            button(end-20,by,20,20,Component.literal("+"),GuiUtil.SURFACE,()->change.accept(step)).active=value<max;
            String text=java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()+unit;
            decorations.add(g->g.text(font,text,end-50-font.width(text)/2,by+6,Ui.TEXT,false));
        });
    }
    private void field(String key,String value,Consumer<String> setter){
        rows.add(by->{
            int label=Math.min(104,area*2/5);
            caption(by,key,label);
            PanelField input=new PanelField(font,left+label,by+1,area-label,18,tr(key));
            input.setMaxLength(Math.max(1024,value.length()));
            input.setValue(value);
            input.setCursorPosition(0);
            input.setHighlightPos(0);
            input.setResponder(s->{setter.accept(s);mark();});
            addRenderableWidget(input);
        });
    }
    private void place(ModerationAction action){
        WheelOptions.assign(actions,picking,action);
        mark();
        wheelPage=Math.min(wheelPage,WheelOptions.layout(actions).size()/4-1);
        show(Page.WHEEL);
    }

    private void wheelRows(){
        var slots=WheelOptions.layout(actions);
        int pages=slots.size()/4;
        if(picking>=0){
            var selected=picking<slots.size()?slots.get(picking):null;
            rows.add(by->button(left,by,area,20,tr("wheel.back"),GuiUtil.SURFACE,()->show(Page.WHEEL)));
            if(selected!=null)rows.add(by->button(left,by,area,20,
                tr("wheel.unpin").copy().append("  ·  "+selected.type),DANGER,()->place(null)));
            for(var a:actions){
                if(!a.isVisible)continue;
                boolean pinned=slots.contains(a);
                String suffix=!pinned?"":a==selected?"  ✓":"  ·  "+tr(selected==null?"wheel.move":"wheel.swap").getString();
                rows.add(by->{
                    var choice=button(left,by,area,20,Component.literal(a.type+suffix),0xFF86BFFF,()->place(a));
                    choice.asRow(QuickWheel.icon(a.type));
                    choice.setSelected(a==selected);
                    choice.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(a.commandTemplate)));
                });
            }
            return;
        }
        boolean canAdd=actions.stream().anyMatch(a->a.isVisible && !a.wheel);
        wheelPage=Math.min(wheelPage,canAdd?pages:pages-1);
        rows.add(by->{
            var prev=button(left,by,28,20,Component.literal("<"),GuiUtil.SURFACE,()->{wheelPage--;init();});
            prev.active=wheelPage>0;
            boolean add=wheelPage==pages-1;
            var next=button(left+area-28,by,28,20,Component.literal(add?"+":">"),GuiUtil.SURFACE,()->{wheelPage++;init();});
            next.active=wheelPage<pages-1 || (add && canAdd);
            String title=tr("wheel.layout").getString()+"   "+(wheelPage+1)+" / "+Math.max(pages,wheelPage+1);
            decorations.add(g->g.text(font,title,left+(area-font.width(title))/2,by+6,Ui.TEXT,false));
        });
        for(int n=0;n<4;n++){
            int row=n;
            rows.add(by->{
                int mid=left+area/2;
                if(row==0 || row==3){
                    String label=tr(row==0?"wheel.add":"wheel.panel").getString();
                    decorations.add(g->g.text(font,label,mid-font.width(label)/2,by+6,row==0?0xFF8CE4BE:0xFF9FC8FF,false));
                    return;
                }
                for(int side=0;side<2;side++){
                    int slot=wheelPage*4+(side==0?4-row:row-1);
                    var item=slot<slots.size()?slots.get(slot):null;
                    int size=(area-24)/2;
                    int bx=side==0?left:left+area-size;
                    String text=item==null?"+ "+tr("wheel.pin").getString():item.type+(WheelOptions.quick(item)?"  ·  "+item.quickDuration:"");
                    var b=button(bx,by,size,20,Component.literal(text),item==null?GuiUtil.SURFACE:PRIMARY,()->{
                        picking=slot;offset=0;init();
                    });
                    if(item!=null)b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(item.commandTemplate)));
                }
                if(row==1)decorations.add(g->Glyph.RING.draw(g,mid-4,by+17,0xFF86BFFF));
            });
        }
        rows.add(by->caption(by,"wheel.hint",area));
        toggle("wheel.world",config.holdWheelWorld,b->config.holdWheelWorld=b);
        toggle("wheel.hover",config.holdWheelChat,b->config.holdWheelChat=b);
        rows.add(by->caption(by,"wheel.hold",area));
    }

    private void actionRows(){
        rows.add(by->button(left,by,area,20,tr("actions.add"),PRIMARY,()->edit(-1)));
        for(int n=0;n<actions.size();n++){
            int i=n;
            var a=actions.get(i);
            rows.add(by->{
                int end=left+area;
                button(left,by,area-68,20,Component.literal(a.type+"    "+a.commandTemplate),0,()->edit(i)).aligned().setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(a.commandTemplate)));
                if(i>0) icon(end-65,by,"actions.up",Glyph.UP,()->move(i,-1));
                if(i+1<actions.size()) icon(end-43,by,"actions.down",Glyph.DOWN,()->move(i,1));
                icon(end-21,by,"editor.visible",a.isVisible?Glyph.EYE:Glyph.HIDDEN,()->{a.isVisible=!a.isVisible;mark();init();});
            });
        }
    }
    private void move(int i,int by){Collections.swap(actions,i,i+by);mark();init();}
    private void variables(){
        rows.add(by->{
            int end=left+area;
            int count=draft.variables.size();
            button(left,by,20,20,Component.literal("<"),GuiUtil.SURFACE,()->{variable--;init();}).active=variable>0;
            button(left+74,by,20,20,Component.literal(">"),GuiUtil.SURFACE,()->{variable++;init();}).active=variable+1<count;
            decorations.add(g->g.text(font,(count==0?0:variable+1)+" / "+count,left+31,by+6,Ui.TEXT,false));
            button(left+99,by,area-99,20,tr("editor.add_variable"),PRIMARY,()->{
                variable=draft.variables.size(); draft.variables.add(new CommandVariable());mark();init();
            });
        });
        if(draft.variables.isEmpty())return;
        var v=draft.variables.get(variable);
        field("editor.name",v.name,s->v.name=s);
        field("editor.presets",v.presets,s->v.presets=s);
        toggle("editor.required",v.isRequired,b->v.isRequired=b);
        rows.add(by->button(left,by,area,20,tr("editor.remove_variable"),DANGER,()->{
            draft.variables.remove(variable);variable=Math.max(0,variable-1);mark();init();
        }));
    }
    private void buildRows(){
        var voice=config.voice;
        switch(page){
            case ACTIONS -> actionRows();
            case GENERAL -> {
                rows.add(by->button(left,by,area,20,tr("hud.edit"),PRIMARY,()->
                    Minecraft.getInstance().gui.setScreen(new HudEditor(this,config.hud,layout->{config.hud=layout;mark();}))));
                toggle("general.enabled",config.modEnabled,b->config.modEnabled=b);
                toggle("general.entity_click",config.enableEntityClick,b->config.enableEntityClick=b);
                toggle("general.chat_click",config.enableChatClick,b->config.enableChatClick=b);
                toggle("general.history_button",config.showHistoryButton,b->config.showHistoryButton=b);
                number("general.history_limit",config.historyCommandLimit,1,100,1,"",n->config.historyCommandLimit=(int)n);
            }
            case VOICE -> {
                toggle("voice.enabled",voice.enabled,b->voice.enabled=b);
                toggle("voice.hud",voice.showHud,b->voice.showHud=b);
                toggle("voice.glow",voice.glow,b->voice.glow=b);
                toggle("voice.limit_glow",voice.limitGlow,b->voice.limitGlow=b);
                if(voice.limitGlow) number("voice.glow_db",voice.glowDb,-60,0,1," dB",n->voice.glowDb=(int)n);
                toggle("voice.focus",voice.focusAudio,b->voice.focusAudio=b);
                if(voice.focusAudio) number("voice.focus_volume",voice.focusOtherVolume,0,100,5,"%",n->voice.focusOtherVolume=(int)n);
                toggle("voice.music",voice.detectMusic,b->voice.detectMusic=b);
                toggle("voice.repeats",voice.detectRepeats,b->voice.detectRepeats=b);
                if(!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("voicechat"))
                    rows.add(by->caption(by,"voice.missing",area));
            }
            case LEVELS -> {
                number("voice.minimum",voice.minAlertLevel,1,4,1,"",n->voice.minAlertLevel=(int)n);
                number("voice.db1",voice.level1Db,-60,0,1," dB",n->voice.level1Db=(int)n);
                number("voice.time1",voice.level1Seconds,0.1,30,0.1," s",n->voice.level1Seconds=n);
                number("voice.db2",voice.loudDb,-60,0,1," dB",n->voice.loudDb=(int)n);
                number("voice.time2",voice.loudSeconds,0.1,30,0.1," s",n->voice.loudSeconds=n);
                number("voice.db3",voice.level3Db,-60,0,1," dB",n->voice.level3Db=(int)n);
                number("voice.time3",voice.level3Seconds,0.1,30,0.1," s",n->voice.level3Seconds=n);
                number("voice.db4",voice.level4Db,-60,0,1," dB",n->voice.level4Db=(int)n);
                number("voice.time4",voice.level4Seconds,0.1,30,0.1," s",n->voice.level4Seconds=n);
            }
            case ALERTS -> {
                toggle("voice.toast",voice.toast,b->voice.toast=b);
                toggle("voice.chat",voice.chatAlert,b->voice.chatAlert=b);
                toggle("voice.sound",voice.alertSound,b->voice.alertSound=b);
                number("voice.cooldown",voice.cooldownSeconds,1,300,1," s",n->voice.cooldownSeconds=(int)n);
            }
            case LOGS -> {
                toggle("logs.enabled",config.enableLocalLogging,b->config.enableLocalLogging=b);
                number("logs.messages",config.logMessageCount,5,200,5,"",n->config.logMessageCount=(int)n);
                toggle("logs.webhook_enabled",config.enableWebhook,b->config.enableWebhook=b);
                if(!config.webhookUrl.isBlank() && !replaceUrl) rows.add(by->button(left,by,area,20,tr("logs.clear"),DANGER,()->{config.webhookUrl="";mark();init();}));
                if(replaceUrl) field("logs.webhook_url",replacement,s->{replacement=s;config.webhookUrl=s.trim();});
                else rows.add(by->button(left,by,area,20,tr(config.webhookUrl.isBlank()?"logs.add":"logs.replace"),0,()->{
                    replaceUrl=true;init();
                }).aligned());
                number("logs.webhook_messages",config.webhookMessageCount,5,50,5,"",n->config.webhookMessageCount=(int)n);
            }
            case WHEEL -> wheelRows();
            case QUICK -> {
                toggle("wheel.include",draft.wheel,b->{draft.wheel=b;if(!b)draft.wheelSlot=-1;});
                if(draft.variables.stream().anyMatch(v->v.name.equals("duration"))){
                    field("wheel.times",draft.wheelDurations,s->draft.wheelDurations=s);
                    field("wheel.right",draft.quickDuration,s->draft.quickDuration=s.trim());
                    rows.add(by->caption(by,"wheel.example",area));
                }
            }
            case DETAILS -> {
                field("editor.name",draft.type,s->draft.type=s);
                field("editor.command",draft.commandTemplate,s->draft.commandTemplate=s);
                field("wheel.undo",draft.undoCommand,s->draft.undoCommand=s);
                rows.add(by->caption(by,"wheel.undo_hint",area));
                field("editor.description",draft.description,s->draft.description=s);
                field("editor.color",color,s->color=s);
                toggle("editor.visible",draft.isVisible,b->draft.isVisible=b);
                toggle("editor.confirm",draft.requiresConfirmation,b->draft.requiresConfirmation=b);
                toggle("editor.webhook",draft.sendWebhook,b->draft.sendWebhook=b);
                if(index>=0) rows.add(by->button(left,by,area,20,tr("editor.delete"),DANGER,()->{deleting=true;init();}));
            }
            case VARIABLES -> variables();
            case MULTIPLIER -> {
                toggle("editor.multiplier.enabled",draft.smartMultiplierEnabled,b->draft.smartMultiplierEnabled=b);
                field("editor.multiplier.keyword",draft.multiplierKeyword,s->draft.multiplierKeyword=s);
                field("editor.multiplier.reduction",draft.reductionKeyword,s->draft.reductionKeyword=s);
                field("editor.multiplier.base",draft.basePenaltyTime,s->draft.basePenaltyTime=s);
                number("editor.multiplier.step",draft.multiplierStep,0.01,10,0.01,"",n->draft.multiplierStep=n);
                number("editor.multiplier.max",draft.multiplierMax,1,100,0.5,"x",n->draft.multiplierMax=n);
                field("editor.multiplier.target",draft.targetVariableForPM,s->draft.targetVariableForPM=s);
            }
        }
    }

    @Override protected void init(){
        clearWidgets();rows.clear();decorations.clear();
        w=Math.min(438,width-12); h=Math.min(270,height-10);
        x=(width-w)/2; y=(height-h)/2;
        left=x+Math.min(130,w/3); area=x+w-left-9;
        if(discarding || deleting){
            int mid=x+w/2;
            button(mid-97,y+h/2,94,21,tr("moderate.cancel"),GuiUtil.SURFACE,this::onClose);
            button(mid+3,y+h/2,94,21,tr(deleting?"editor.delete":"config.discard"),DANGER,()->{
                if(deleting){actions.remove(index);dirty=true;}
                leave();
            });
            return;
        }
        icon(x+w-28,y+6,draft==null?"close":"editor.back",draft==null?Glyph.CLOSE:Glyph.BACK,this::onClose);
        int nav=y+39;
        for(Page item:Page.values()){
            if((draft!=null)!=(item.ordinal()>=Page.DETAILS.ordinal()))continue;
            var b=button(x+6,nav,left-x-20,21,tr(item.key),0xFF76A9DE,()->show(item));
            b.asRow(switch(item){
                case ACTIONS->Glyph.GRID;
                case GENERAL,DETAILS->Glyph.SETTINGS;
                case VOICE->Glyph.MUTE;
                case LEVELS,MULTIPLIER->Glyph.LEVELS;
                case ALERTS->Glyph.WARN;
                case LOGS,VARIABLES->Glyph.LOG;
                case WHEEL,QUICK->Glyph.RING;
            }); b.setSelected(item==page); nav+=23;
        }
        buildRows();
        int count=Math.max(1,(h-70)/22);
        offset=Math.clamp(offset,0,Math.max(0,rows.size()-count));
        if(rows.size()>count){
            area-=8;
            addRenderableWidget(new ScrollRail(x+w-11,y+39,count*22-2,rows.size(),count,()->offset,n->{offset=n;init();}));
        }
        for(int i=offset;i<Math.min(rows.size(),offset+count);i++) rows.get(i).accept(y+39+22*(i-offset));
        int right=x+w-8,bottom=y+h-26;
        button(right-148,bottom,70,19,tr("moderate.cancel"),GuiUtil.SURFACE,this::onClose);
        saveButton=button(right-74,bottom,74,19,tr(draft==null?"config.save":"editor.apply"),PRIMARY,this::save);
        saveButton.active=changed();
    }
    @Override public boolean mouseScrolled(double mx,double my,double dx,double dy){
        if(mx<left || discarding || deleting)return false;
        int max=Math.max(0,rows.size()-Math.max(1,(h-70)/22));
        int next=Math.clamp(offset-(int)Math.signum(dy),0,max);
        if(next!=offset){offset=next;init();}
        return true;
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float dt){
        g.fill(0,0,width,height,0x65000000);
        Ui.box(g,x,y,w,h,Ui.BACKGROUND,Ui.OUTLINE);
        g.fill(x+1,y+1,x+w-1,y+33,0xFF1F2127);
        String heading=draft==null?getTitle().getString():index<0?tr("actions.add").getString():actions.get(index).type;
        Ui.text(g,Component.literal(heading+"   /   "+tr(page.key).getString()),x+11,y+12,w-48,Ui.TEXT);
        if(discarding || deleting){
            Component prompt=tr(deleting?"editor.delete_confirm":"config.discard_question");
            g.text(font,prompt,x+(w-font.width(prompt))/2,y+h/2-22,Ui.TEXT,false);
        }else{
            g.fill(x+1,y+33,left-8,y+h-1,0xFF1B1D23);
            g.fill(left-9,y+33,left-8,y+h-1,Ui.OUTLINE);
            g.fill(left,y+h-32,x+w-8,y+h-31,Ui.OUTLINE);
            decorations.forEach(draw->draw.accept(g));
            if(!problem.isEmpty() || changed())
                Ui.text(g,tr(problem.isEmpty()?"config.unsaved":problem),x+10,y+h-20,w-174,problem.isEmpty()?Ui.MUTED:Ui.RED);
        }
        super.extractRenderState(g,mx,my,dt);
    }
}
