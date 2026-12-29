package com.smthsmoderation.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Search + click-to-select list of online players; the first of the mod's three entry channels. */
public class PlayerSelectorScreen extends Screen {

    private static final int PANEL_WIDTH = 270;
    private int panelHeight;
    private static final int PADDING = 14;
    private static final int ROW_HEIGHT = 24;
    private static final int ROW_GAP = 3;
    private int visibleRows;

    private record PlayerData(String name, UUID uuid) {
    }

    private final List<PlayerData> allPlayers = new ArrayList<>();
    private List<PlayerData> filtered = new ArrayList<>();
    private int scrollOffset = 0;

    private EditBox searchField;
    private final List<AbstractWidget> rowWidgets = new ArrayList<>();
    private int panelX;
    private int panelY;

    public PlayerSelectorScreen() {
        super(Component.literal("Player Selector"));
    }

    @Override
    protected void init() {
        visibleRows = Math.clamp((height - 94) / (ROW_HEIGHT + ROW_GAP),1,7);
        panelHeight = 78 + visibleRows * (ROW_HEIGHT + ROW_GAP);
        panelX = (this.width - PANEL_WIDTH) / 2;
        panelY = (this.height - panelHeight) / 2;

        searchField = new EditBox(font,panelX+PADDING+18,panelY+45,PANEL_WIDTH-PADDING*2-24,10,Component.translatable("smthsmoderation.players.search"));
        searchField.setBordered(false);
        searchField.setHint(Component.translatable("smthsmoderation.players.search"));
        addRenderableWidget(new ActionButton(font,panelX+PANEL_WIDTH-29,panelY+5,21,21,Component.translatable("smthsmoderation.close"),0,this::onClose).icon(Glyph.CLOSE));
        searchField.setMaxLength(64);
        searchField.setResponder(this::filterPlayers);
        this.addRenderableWidget(searchField);

        loadOnlinePlayers();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0,0,width,height,0x65000000);
        Ui.box(graphics,panelX,panelY,PANEL_WIDTH,panelHeight,Ui.BACKGROUND,Ui.OUTLINE);
        graphics.fill(panelX+1,panelY+1,panelX+PANEL_WIDTH-1,panelY+33,0xFF1F2127);
        Ui.box(graphics,panelX+PADDING,panelY+39,PANEL_WIDTH-2*PADDING,19,0xFF121419,searchField.isFocused()?0xFF50759A:0xFF303641);
        Glyph.SEARCH.draw(graphics,panelX+PADDING+5,panelY+44,0xFF929DAE);
        graphics.text(this.font, Component.translatable("smthsmoderation.players.title"), panelX + 14, panelY + 12, GuiUtil.TEXT_PRIMARY, false);
        String count=filtered.size()+" / "+allPlayers.size();
        graphics.text(font,count,panelX+PANEL_WIDTH-38-font.width(count),panelY+12,Ui.MUTED,false);
        if (filtered.isEmpty()) {
            graphics.text(this.font, Component.translatable(searchField.getValue().isBlank()?"smthsmoderation.players.empty":"smthsmoderation.players.no_match"), panelX + 14, panelY + 70, GuiUtil.TEXT_MUTED, false);
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        boolean enter = event.isConfirmation();
        if (enter && searchField.isFocused() && com.smthsmoderation.util.PlayerLookup.isValidName(searchField.getValue().trim())) {
            openModerationScreen(searchField.getValue().trim(), null);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int maxOffset = Math.max(0, filtered.size() - visibleRows);
        scrollOffset = Math.clamp(scrollOffset - (int) Math.signum(scrollY), 0, maxOffset);
        rebuildVisibleRows();
        return true;
    }

    private void loadOnlinePlayers() {
        allPlayers.clear();
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null) {
            for (PlayerInfo info : connection.getOnlinePlayers()) {
                allPlayers.add(new PlayerData(info.getProfile().name(), info.getProfile().id()));
            }
        }
        allPlayers.sort(java.util.Comparator.comparing(PlayerData::name,String.CASE_INSENSITIVE_ORDER));
        filterPlayers(searchField == null ? "" : searchField.getValue());
    }

    private void filterPlayers(String query) {
        String lower = query.toLowerCase(Locale.ROOT).trim();
        filtered = lower.isEmpty()
                ? new ArrayList<>(allPlayers)
                : allPlayers.stream().filter(p -> p.name().toLowerCase(Locale.ROOT).contains(lower)).sorted(java.util.Comparator.comparingInt(p->p.name().equalsIgnoreCase(lower)?0:p.name().toLowerCase(Locale.ROOT).startsWith(lower)?1:2)).toList();
        scrollOffset = 0;
        rebuildVisibleRows();
    }

    private void rebuildVisibleRows() {
        rowWidgets.forEach(this::removeWidget);
        rowWidgets.clear();

        int listTop = panelY + 70;
        if(filtered.size()>visibleRows) rowWidgets.add(addRenderableWidget(new ScrollRail(panelX+PANEL_WIDTH-13,listTop,visibleRows*(ROW_HEIGHT+ROW_GAP),filtered.size(),visibleRows,()->scrollOffset,v->{scrollOffset=v;rebuildVisibleRows();})));
        int end = Math.min(filtered.size(), scrollOffset + visibleRows);
        for (int i = scrollOffset; i < end; i++) {
            PlayerData data = filtered.get(i);
            int rowY = listTop + (i - scrollOffset) * (ROW_HEIGHT + ROW_GAP);
            PlayerRow row = new PlayerRow(panelX + PADDING, rowY, PANEL_WIDTH - PADDING * 2, ROW_HEIGHT, data);
            rowWidgets.add(row);
            this.addRenderableWidget(row);
        }
    }

    private void openModerationScreen(String name, UUID uuid) {
        Minecraft.getInstance().gui.setScreen(new ModerationScreen(name,uuid));
    }

    private class PlayerRow extends AbstractWidget {
        private final PlayerData data;

        PlayerRow(int x, int y, int w, int h, PlayerData data) {
            super(x, y, w, h, Component.literal(data.name()));
            this.data = data;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            GuiUtil.drawButton(graphics, getX(), getY(), width, height, GuiUtil.SURFACE, isHovered(), true, false);

            Identifier skin = PlayerSkins.resolve(data.uuid());
            int iconSize = height - 6;
            Ui.head(graphics,skin,getX()+3,getY()+3,iconSize);
            var connection=Minecraft.getInstance().getConnection();
            var info=connection==null?null:connection.getPlayerInfo(data.uuid());
            int ping=info==null?-1:info.getLatency();
            if(com.smthsmoderation.voice.PlayerFocus.selected(data.name()))
                Glyph.EYE.draw(graphics,getX()+width-82,getY()+7,0xFF8CE4BE);
            String ms = ping < 0 ? "" : ping + " ms";
            graphics.text(font,ms,getX()+width-font.width(ms)-7,getY()+8,Ui.MUTED,false);
            int color = com.smthsmoderation.voice.VoiceMonitor.glowColor(data.uuid());
            if(color != 0) Ui.alertIcon(graphics,com.smthsmoderation.voice.VoiceAnalyzer.Alert.LOUD,getX()+width-66,getY()+7,color);
            graphics.text(font, data.name(), getX() + 3 + iconSize + 8, getY() + (height - font.lineHeight) / 2, GuiUtil.TEXT_PRIMARY, false);
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            openModerationScreen(data.name(), data.uuid());
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput builder) {
            builder.add(net.minecraft.client.gui.narration.NarratedElementType.TITLE, getMessage());
        }
    }
}
