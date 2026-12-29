package com.smthsmoderation.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.smthsmoderation.gui.QuickWheel;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public class WheelKeyboardMixin {
    @Inject(method="keyPress",at=@At("HEAD"),cancellable=true)
    private void smthsKey(long window,int action,KeyEvent event,CallbackInfo ci){
        if(window!=0 && window!=Minecraft.getInstance().getWindow().handle())return;
        if(event.key()==InputConstants.KEY_ESCAPE && action==InputConstants.PRESS && QuickWheel.active()){
            QuickWheel.cancel();
            ci.cancel();
        }else if(QuickWheel.key!=null && QuickWheel.key.matches(event)){
            if(action==InputConstants.PRESS)QuickWheel.begin();
            if(action==InputConstants.RELEASE)QuickWheel.release();
        }
    }
}
