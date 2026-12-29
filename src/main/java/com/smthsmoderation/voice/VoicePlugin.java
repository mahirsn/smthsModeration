package com.smthsmoderation.voice;

import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import net.minecraft.client.Minecraft;

import java.util.UUID;

/** Loaded by Simple Voice Chat only, so the mod works without it. Filters playback only after analysis. */
public class VoicePlugin implements VoicechatPlugin {

    @Override
    public String getPluginId() {
        return "smthsmoderation";
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(de.maxhenkel.voicechat.api.events.ClientVoicechatConnectionEvent.class, e -> PlayerFocus.connected(e.isConnected()));
        registration.registerEvent(de.maxhenkel.voicechat.api.events.ClientSoundEvent.class,
            e -> VoiceMonitor.microphone(e.getRawAudio()));
        registration.registerEvent(ClientReceiveSoundEvent.EntitySound.class, e -> receive(e.getEntityId(), e));
        // Group members arrive as static sound with their own id; other static sounds match no player.
        registration.registerEvent(ClientReceiveSoundEvent.StaticSound.class, e -> receive(e.getId(), e));
    }

    private static void receive(UUID speaker, ClientReceiveSoundEvent event) {
        if (speaker==null || speaker.equals(Minecraft.getInstance().getUser().getProfileId())) return;
        short[] audio=event.getRawAudio();
        VoiceMonitor.push(speaker,audio);
        short[] output=PlayerFocus.filter(speaker,audio);
        if(output!=audio)event.setRawAudio(output);
    }
}
