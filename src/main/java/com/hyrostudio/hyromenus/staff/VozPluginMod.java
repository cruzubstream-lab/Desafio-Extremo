package com.hyrostudio.hyromenus.staff;

import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;

/** Version mod (NeoForge) de Simple Voice Chat: la encuentra el propio mod por la anotacion. */
@ForgeVoicechatPlugin
public class VozPluginMod implements VoicechatPlugin {
    @Override
    public String getPluginId() {
        return "hyromenus";
    }

    @Override
    public void registerEvents(EventRegistration reg) {
        Voz.conectado = true;
        Voz.modo = "mod";
        reg.registerEvent(MicrophonePacketEvent.class, ev -> {
            if (ev.getSenderConnection() == null) return;
            var id = ev.getSenderConnection().getPlayer().getUuid();
            if (!Voz.puedeHablar(id)) {
                ev.cancel();
                Voz.avisar(id);
            }
        });
    }
}
