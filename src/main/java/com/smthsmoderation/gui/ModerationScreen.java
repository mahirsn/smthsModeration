package com.smthsmoderation.gui;

import com.smthsmoderation.action.CommandTemplate;
import com.smthsmoderation.action.PenaltyMultiplier;
import com.smthsmoderation.action.TimeUtils;
import com.smthsmoderation.chat.ChatBacklog;
import com.smthsmoderation.config.ActionsManager;
import com.smthsmoderation.config.CommandVariable;
import com.smthsmoderation.config.ModerationAction;
import com.smthsmoderation.log.PunishmentLogger;
import com.smthsmoderation.webhook.DiscordWebhook;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import com.smthsmoderation.util.PlayerLookup;

public class ModerationScreen extends Screen {
    private static ModerationScreen instance;
    private final String playerName;
    private final List<ModerationAction> configActions = new ArrayList<>();
    private final Map<String, EditBox> varFields = new HashMap<>();
    private final Map<String, String> values = new HashMap<>();
    private final Map<String, Integer> infractionCounts = new HashMap<>();
    private final List<String> historyLines = new ArrayList<>();
    private final List<AbstractWidget> rows = new ArrayList<>();
    private ModerationAction currentAction;
    private boolean showingConfirmation, awaitingHistory, history;
    private int x,y,w,h,split,offset,scroll,contentHeight;
    private EditBox search;
    private ActionButton executeButton;
    private String query = "";

    public ModerationScreen(String name, UUID uuid) {
        super(Component.translatable("smthsmoderation.moderate.title",name));
        playerName = name;
        configActions.addAll(ActionsManager.actions.stream().filter(a -> a.isVisible).toList());
        if (!configActions.isEmpty()) currentAction = configActions.getFirst();
    }

    private Component label(String key,Object... args) {
        return Component.translatable("smthsmoderation.moderate."+key,args);
    }

    private ActionButton button(int bx,int by,int width,int height,Component title,int color,Runnable run) {
        return addRenderableWidget(new ActionButton(font,bx,by,width,height,title,color,run));
    }

    @Override protected void init() {
        instance = this;
        configActions.clear();
        configActions.addAll(ActionsManager.actions.stream().filter(a -> a.isVisible).toList());
        if(!configActions.contains(currentAction)){
            currentAction=configActions.isEmpty()?null:configActions.getFirst();
            values.clear();
            showingConfirmation=history=false;
            scroll=0;
        }
        w = Math.min(438,width-12);
        h = Math.min(270,height-10);
        x = (width-w)/2;
        y = (height-h)/2;
        split = x+w/3;
        clearWidgets();
        rows.clear();
        varFields.clear();
        executeButton = null;
        button(x+w-28,y+6,21,21,Component.translatable("smthsmoderation.close"),0,this::onClose).icon(Glyph.CLOSE);
        button(x+w-54,y+6,21,21,label("settings"),0,
            () -> Minecraft.getInstance().gui.setScreen(new SettingsPanel(this))).icon(Glyph.SETTINGS);
        button(x+w-80,y+6,21,21,label("players"),0,
            () -> Minecraft.getInstance().gui.setScreen(new PlayerSelectorScreen())).icon(Glyph.BACK);
        search = new EditBox(font,x+24,y+45,split-x-35,10,label("search"));
        search.setBordered(false);
        search.setHint(label("search"));
        search.setValue(query);
        search.setResponder(q -> {query=q; offset=0; rebuildRows();});
        addRenderableWidget(search);
        rebuildRows();
        if(currentAction==null) return;
        int left=split+8, right=x+w-8, area=right-left, bottom=y+h-25;
        if(history) {
            int count=(h-86)/12;
            if(historyLines.size()>count) addRenderableWidget(new ScrollRail(right-6,y+53,h-86,historyLines.size(),count,()->scroll,v->scroll=v));
            button(left,bottom,area,18,label("back"),GuiUtil.SURFACE,() -> {history=false;scroll=0;init();});
            return;
        }
        int top=y+53;
        int fy=top-scroll;
        for(CommandVariable v:currentAction.variables) {
            EditBox field=new PanelField(font,left,fy,area-8,18,Component.literal(v.name));
            field.setMaxLength(128);
            field.setHint(Component.literal(v.name));
            field.setValue(values.getOrDefault(v.name,""));
            field.setResponder(s -> {values.put(v.name,s); updateExecuteButtonState();});
            field.setEditable(!showingConfirmation);
            varFields.put(v.name,field);
            if(fy>=top && fy+18<=bottom-34) addRenderableWidget(field);
            fy+=20;
            int cx=left;
            List<String> presets=new ArrayList<>(v.getPresetList());
            if(currentAction.smartMultiplierEnabled && currentAction.targetVariableForPM.equalsIgnoreCase(v.name))
                presets.add(null);
            for(String preset:presets) {
                String s=preset==null?label("auto").getString():preset;
                int cw=Math.min(area-8,font.width(s)+12);
                if(cx+cw>right-8){cx=left;fy+=18;}
                if(fy>=top && fy+14<=bottom-34) {
                    var chip=button(cx,fy,cw,14,Component.literal(font.plainSubstrByWidth(s,cw-6)),GuiUtil.SURFACE,()->{
                        if(preset==null) applyPenaltyMultiplier(field);
                        else field.setValue(field.getValue().equals(preset)?"":preset);
                        init();
                    });
                    chip.active=!showingConfirmation;
                    chip.setSelected(preset!=null && preset.equals(field.getValue()));
                }
                cx+=cw+3;
            }
            if(!presets.isEmpty()) fy+=18;
            fy+=4;
        }
        contentHeight=fy+scroll-top;
        if(contentHeight>h-112){
            addRenderableWidget(new ScrollRail(right-6,top,h-112,contentHeight,h-112,()->scroll,v->{scroll=v;init();}));
        }
        if(showingConfirmation || ActionsManager.config.showHistoryButton){
            int bw=Math.min(80,area/3);
            button(left,bottom,bw,18,label(showingConfirmation?"cancel":"history"),GuiUtil.SURFACE,()->{
                if(showingConfirmation) showingConfirmation=false;
                else {history=true; scroll=0; requestHistory();}
                init();
            });
            left+=bw+5;
        }
        executeButton=button(left,bottom,right-left,18,showingConfirmation?label("confirm",currentAction.type):label("execute"),
            showingConfirmation?0xFF77383D:0xFF314F80,()->{
                if(currentAction.requiresConfirmation && !showingConfirmation){showingConfirmation=true;init();return;}
                executeButton.active=false;
                executeCurrentAction();
                onClose();
            });
        updateExecuteButtonState();
    }

    private void updateExecuteButtonState(){
        if(executeButton!=null) executeButton.active=currentAction.variables.stream()
            .noneMatch(v -> v.isRequired && values.getOrDefault(v.name,"").isBlank());
    }

    private int capacity(){return Math.max(1,(h-68)/22);}
    private List<ModerationAction> matches(){
        return configActions.stream().filter(a -> a.type.toLowerCase(Locale.ROOT)
            .contains(query.toLowerCase(Locale.ROOT))).toList();
    }
    private void rebuildRows(){
        rows.forEach(this::removeWidget);
        rows.clear();
        var list=matches();
        offset=Math.clamp(offset,0,Math.max(0,list.size()-capacity()));
        if(list.size()>capacity()) rows.add(addRenderableWidget(new ScrollRail(split-11,y+63,capacity()*22-1,list.size(),capacity(),()->offset,v->{offset=v;rebuildRows();})));
        for(int i=offset;i<Math.min(list.size(),offset+capacity());i++){
            var action=list.get(i);
            int rw=split-x-(list.size()>capacity()?17:12);
            var row=button(x+6,y+63+22*(i-offset),rw,21,Component.literal(font.plainSubstrByWidth(action.type,rw-26)),
                action.getColor(),()->{
                    if(currentAction!=action) values.clear();
                    currentAction=action;
                    showingConfirmation=history=false;
                    scroll=0;
                    init();
                });
            row.asRow();
            row.setSelected(action==currentAction);
            rows.add(row);
        }
    }

    @Override public boolean mouseScrolled(double mx,double my,double dx,double dy){
        int dir=-(int)Math.signum(dy);
        if(mx<split){offset+=dir;rebuildRows();}
        else if(history) scroll=Math.clamp(scroll+dir,0,Math.max(0,historyLines.size()-(h-86)/12));
        else {scroll=Math.clamp(scroll+dir*18,0,Math.max(0,contentHeight-(h-112)));init();}
        return true;
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        g.fill(0,0,width,height,0x65000000);
        Ui.box(g,x,y,w,h,Ui.BACKGROUND,Ui.OUTLINE);
        g.fill(x+1,y+1,x+w-1,y+33,0xFF1F2127);
        g.fill(x+1,y+33,split,y+h-1,0xFF1B1D23);
        Ui.box(g,x+6,y+39,split-x-12,19,0xFF121419,search.isFocused()?0xFF50759A:0xFF303641);
        Glyph.SEARCH.draw(g,x+11,y+44,0xFF929DAE);
        if(rows.isEmpty()) Ui.text(g,label("no_actions"),x+10,y+69,split-x-16,Ui.MUTED);
        g.fill(split,y+33,split+1,y+h-1,Ui.OUTLINE);
        Ui.head(g,PlayerLookup.skin(playerName),x+8,y+6,21);
        g.text(font,playerName,x+36,y+6,Ui.TEXT,false);
        int ping=PlayerLookup.ping(playerName);
        String status=Component.translatable("smthsmoderation.players."+(ping<0?"offline":"online")).getString();
        g.text(font,status+(ping<0?"":" · "+ping+" ms"),x+36,y+18,ping<0?Ui.MUTED:0xFF69DAA0,false);
        int left=split+8, area=x+w-left-8;
        if(currentAction!=null){
            Ui.text(g,history?label("history.title",playerName):Component.literal(currentAction.description),left,y+39,history || contentHeight>h-112 ? area-44 : area,Ui.MUTED);
            if(history){
                for(int i=scroll;i<Math.min(historyLines.size(),scroll+(h-86)/12);i++)
                    Ui.text(g,Component.literal(historyLines.get(i)),left,y+54+12*(i-scroll),area-9,Ui.TEXT);
            }else{
                String cmd=CommandTemplate.fill(currentAction.commandTemplate,playerName,currentVariableValues());
                int available=area-8;
                String first=font.plainSubstrByWidth(cmd,available);
                if(first.length()<cmd.length()){
                    int space=first.lastIndexOf(" ");
                    if(space>0) first=first.substring(0,space);
                    String second=cmd.substring(first.length()).stripLeading();
                    Ui.box(g,left,y+h-57,area,28,0xFF101116,Ui.OUTLINE);
                    g.text(font,first,left+4,y+h-53,Ui.TEXT,false);
                    if(font.width(second)>available) second=font.plainSubstrByWidth(second,available-10)+"...";
                    g.text(font,second,left+4,y+h-42,Ui.TEXT,false);
                }else{
                    Ui.box(g,left,y+h-46,area,17,0xFF101116,Ui.OUTLINE);
                    g.text(font,cmd,left+4,y+h-42,Ui.TEXT,false);
                }
            }
        }
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){instance=null;super.onClose();}
    private void applyPenaltyMultiplier(EditBox field) {
        int count = infractionCounts.getOrDefault(currentAction.type, 0);
        long minutes = PenaltyMultiplier.applyToBaseDuration(currentAction.basePenaltyTime, count,
                currentAction.multiplierStep, currentAction.multiplierMax);
        if (minutes > 0) field.setValue(TimeUtils.formatMinutes(minutes));
        updateExecuteButtonState();
    }

    private Map<String, String> currentVariableValues() {
        Map<String, String> values = new HashMap<>();
        varFields.forEach((name, field) -> values.put(name, field.getValue().trim()));
        return values;
    }

    private void executeCurrentAction() {
        if (currentAction == null) return;
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return;

        Map<String, String> values = currentVariableValues();
        String command = CommandTemplate.fill(currentAction.commandTemplate, playerName, values);
        connection.sendCommand(CommandTemplate.stripLeadingSlash(command));

        if (ActionsManager.config.enableLocalLogging) {
            try {
                var logDir = FabricLoader.getInstance().getGameDir().resolve("smthsmoderations-logs");
                PunishmentLogger.write(logDir, playerName, currentAction.type,
                        values.getOrDefault("duration", ""), values.getOrDefault("reason", ""),
                        command, ChatBacklog.snapshot(ActionsManager.config.logMessageCount));
            } catch (IOException e) {
                var player = Minecraft.getInstance().player;
                if (player != null) {
                    player.sendSystemMessage(Component.literal("§c[SmthsModeration] Log write failed: " + e.getMessage()));
                }
            }
        }

        if (ActionsManager.config.enableWebhook && currentAction.sendWebhook) {
            DiscordWebhook.sendEmbed(playerName, currentAction.type, values.getOrDefault("duration", ""),
                    values.getOrDefault("reason", ""), command, ChatBacklog.snapshot(ActionsManager.config.webhookMessageCount));
        }
    }

    // --- History panel (right column) ---

    private void requestHistory() {
        awaitingHistory = true;
        infractionCounts.clear();
        historyLines.clear();
        historyLines.add(label("history.waiting").getString());
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null) {
            connection.sendCommand("history " + playerName + " " + ActionsManager.config.historyCommandLimit);
        }
    }

    public static void appendHistoryLine(String rawMessage) {
        if (instance == null || !instance.awaitingHistory) return;
        if (instance.historyLines.size()==1 && instance.historyLines.getFirst().equals(instance.label("history.waiting").getString())) instance.historyLines.clear();
        instance.historyLines.add(rawMessage);
        if(instance.history && instance.historyLines.size()>(instance.h-86)/12) instance.init();

        String lower = rawMessage.toLowerCase(Locale.ROOT);
        for (ModerationAction action : instance.configActions) {
            if (!action.smartMultiplierEnabled) continue;
            String reduceKw = action.reductionKeyword.toLowerCase(Locale.ROOT);
            String addKw = action.multiplierKeyword.toLowerCase(Locale.ROOT);
            if (!reduceKw.isEmpty() && lower.contains(reduceKw)) {
                instance.infractionCounts.merge(action.type, -1, Integer::sum);
            } else if (!addKw.isEmpty() && lower.contains(addKw)) {
                instance.infractionCounts.merge(action.type, 1, Integer::sum);
            }
        }
    }

}
