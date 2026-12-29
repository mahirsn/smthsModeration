package com.smthsmoderation.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.smthsmoderation.voice.VoiceMonitor;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Optional Simple Voice Chat integration. Only tint the existing talking sprite. */
@Pseudo
@Mixin(targets="de.maxhenkel.voicechat.voice.client.GroupChatManager",remap=false)
public abstract class GroupVoiceMixin {
    // renderIcons checks each member immediately before drawing its speaking frame.
    @Unique private static UUID smthsMember;

    @ModifyArg(method="renderIcons",at=@At(value="INVOKE",
        target="Lde/maxhenkel/voicechat/voice/client/TalkCache;isTalking(Ljava/util/UUID;)Z"),
        index=0,require=0,remap=false)
    private static UUID smthsRememberMember(UUID id){
        smthsMember=id;
        return id;
    }

    @Redirect(method="renderIcons",at=@At(value="INVOKE",
        target="Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIIIIII)V",
        ordinal=0),require=0,remap=false)
    private static void smthsTintFrame(GuiGraphicsExtractor g,RenderPipeline pipeline,Identifier sprite,
            int tw,int th,int u,int v,int x,int y,int w,int h){
        int color=VoiceMonitor.groupColor(smthsMember);
        smthsMember=null;
        g.blitSprite(pipeline,sprite,tw,th,u,v,x,y,w,h,color);
    }
}
