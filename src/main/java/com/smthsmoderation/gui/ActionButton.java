package com.smthsmoderation.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Flat colored button used for actions, chips, and player-list rows.
 * Vanilla's {@code Button} draws its own 9-slice texture and doesn't offer
 * a clean hook to replace that look, so this is a direct
 * {@link AbstractWidget} instead of a Button subclass.
 */
public class ActionButton extends AbstractWidget {

    private final Font font;
    private final int baseColor;
    private final Runnable onPress;
    private boolean selected;
    private Glyph icon;
    private boolean row;
    private Boolean switchValue;
    private boolean leftAligned;
    ActionButton aligned() { leftAligned=true; return this; }
    ActionButton toggle(boolean value) { switchValue=value; return this; }

    ActionButton icon(Glyph glyph) {
        this.icon=glyph;
        setTooltip(net.minecraft.client.gui.components.Tooltip.create(getMessage()));
        return this;
    }

    private Glyph rowIcon;
    void asRow(Glyph symbol) { row=true;rowIcon=symbol; }
    void asRow() { row=true; }

    public ActionButton(Font font, int x, int y, int width, int height, Component label,
                         int baseColor, Runnable onPress) {
        super(x, y, width, height, label);
        this.font = font;
        this.baseColor = baseColor;
        this.onPress = onPress;
        if(font.width(label)>width-8)setTooltip(net.minecraft.client.gui.components.Tooltip.create(label));
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        boolean hot=isHovered() || isFocused() && net.minecraft.client.Minecraft.getInstance().getLastInputType().isKeyboard();
        if(switchValue!=null || leftAligned){
            int x=getX(),y=getY();
            graphics.fill(x,y,x+width,y+height,hot?0xFF303642:0xFF21242B);
            int space=width-(switchValue==null?12:40);
            String title=getMessage().getString();
            if(font.width(title)>space) title=font.plainSubstrByWidth(title,space-10)+"...";
            graphics.text(font,title,x+7,y+(height-9)/2,active?Ui.TEXT:Ui.MUTED,false);
            if(switchValue!=null){
                int tx=x+width-29,ty=y+(height-11)/2;
                graphics.fill(tx,ty,tx+22,ty+11,switchValue?0xFF4685CD:0xFF474D58);
                int knob=tx+(switchValue?13:2);
                graphics.fill(knob,ty+2,knob+7,ty+9,switchValue?0xFFFFFFFF:0xFFBFC5CF);
            }
            return;
        }
        if(icon!=null){
            if(hot) graphics.fill(getX(),getY(),getX()+width,getY()+height,icon==Glyph.CLOSE?0xFF85414A:0xFF394354);
            icon.draw(graphics,getX()+(width-9)/2,getY()+(height-9)/2,hot?0xFFFFFFFF:0xFFB7C0CE);
            return;
        }
        if(row){
            int x=getX(),y=getY();
            if(selected || hot) graphics.fill(x,y,x+width,y+height,selected?0xFF253B57:0xFF282D36);
            if(selected) graphics.fill(x,y,x+2,y+height,0xFF79B9FF);
            int mid=y+height/2;
            if(rowIcon==null)graphics.fill(x+9,mid-2,x+14,mid+3,baseColor | 0xFF000000);
            else rowIcon.draw(graphics,x+7,mid-5,selected?0xFFACD5FF:GuiUtil.lighten(baseColor,0.42));
            Ui.text(graphics,getMessage(),x+21,y+(height-font.lineHeight)/2,width-24,selected?0xFFD5E9FF:hot?0xFFFFFFFF:0xFFB9C1CE);
            return;
        }
        GuiUtil.drawButton(graphics,getX(),getY(),width,height,baseColor,hot,active,selected);

        int textColor = active ? GuiUtil.TEXT_PRIMARY : GuiUtil.TEXT_MUTED;
        String title = font.plainSubstrByWidth(getMessage().getString(), Math.max(0,width-4));
        int textX = getX() + (width - font.width(title)) / 2;
        int textY = getY() + (height - font.lineHeight) / 2;
        graphics.text(font, title, textX, textY, textColor, false);
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        onPress.run();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput builder) {
        builder.add(net.minecraft.client.gui.narration.NarratedElementType.TITLE, getMessage());
    }
}
