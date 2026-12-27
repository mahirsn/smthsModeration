package com.smthsmoderation.voice;

import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import net.minecraft.client.Minecraft;

import java.util.UUID;

/** Loaded by Simple Voice Chat only, so the mod works without it. Never changes the audio. */
public class VoicePlugin implements VoicechatPlugin {

    @Override
    public String getPluginId() {
        return "smthsmoderation";
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(ClientReceiveSoundEvent.EntitySound.class, e -> push(e.getEntityId(), e.getRawAudio()));
        // Group members arrive as static sound with their own id; other static sounds match no player.
        registration.registerEvent(ClientReceiveSoundEvent.StaticSound.class, e -> push(e.getId(), e.getRawAudio()));
    }

    private static void push(UUID speaker, short[] pcm) {
        if (!speaker.equals(Minecraft.getInstance().getUser().getProfileId())) VoiceMonitor.push(speaker, pcm);
    }
}
