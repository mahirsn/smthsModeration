package com.smthsmoderation.config;

/** General mod settings, persisted as {@code config/smthsmoderation_config.json}. */
public class ModConfig {
    public boolean modEnabled = true;
    public boolean enableEntityClick = true;
    public boolean enableChatClick = true;
    public boolean showHistoryButton = true;
    public int historyCommandLimit = 10;
    public boolean enableLocalLogging = true;
    public int logMessageCount = 30;
    public boolean enableWebhook = true;
    public String webhookUrl = "";
    public int webhookMessageCount = 30;
    public Voice voice = new Voice();

    public static class Voice {
        public boolean enabled = true;
        /** RMS level in dBFS from which a player counts as shouting. 0 is the loudest possible. */
        public int loudDb = -10;
        public double loudSeconds = 1.5;
        public boolean showHud = true;
        public boolean glow = true;
        public boolean detectMusic = true;
        public boolean detectRepeats = true;
        public boolean toast = true;
        public boolean chatAlert = true;
        public boolean alertSound = true;
        public int cooldownSeconds = 20;
    }
}
