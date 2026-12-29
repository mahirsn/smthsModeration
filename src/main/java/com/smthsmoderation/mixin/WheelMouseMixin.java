package com.smthsmoderation.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.smthsmoderation.gui.QuickWheel;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class WheelMouseMixin {
    @Shadow private double accumulatedDX;
    @Shadow private double accumulatedDY;

    @Inject(method="turnPlayer",at=@At("HEAD"),cancellable=true)
    private void smthsAim(double elapsed,CallbackInfo ci){
        if(QuickWheel.move( accumulatedDX,accumulatedDY))ci.cancel();
    }

    @Inject(method="onButton",at=@At("HEAD"),cancellable=true)
    private void smthsClick(long window,MouseButtonInfo info,int action,CallbackInfo ci){
        if(!QuickWheel.active() || action!=InputConstants.PRESS)return;
        if(window!=0 && window!=Minecraft.getInstance().getWindow().handle())return;
        if(info.button()==InputConstants.MOUSE_BUTTON_LEFT)QuickWheel.click(false);
        else if(info.button()==InputConstants.MOUSE_BUTTON_RIGHT)QuickWheel.click(true);
        else QuickWheel.cancel();
        ci.cancel();
    }

    @Inject(method="onScroll",at=@At("HEAD"),cancellable=true)
    private void smthsScroll(long window,double dx,double dy,CallbackInfo ci){
        if(QuickWheel.active()){
            QuickWheel.scroll(dy);
            ci.cancel();
        }
    }
}
