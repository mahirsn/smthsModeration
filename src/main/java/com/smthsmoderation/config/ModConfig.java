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
    public HudLayout hud = new HudLayout();
    public boolean holdWheelWorld=true, holdWheelChat=true;
    public Voice voice = new Voice();

    public static class Voice {
        public boolean enabled = true;
        /** RMS level in dBFS from which a player counts as shouting. 0 is the loudest possible. */
        public int loudDb = -15;
        public double loudSeconds = 0.4;
        // LVL 2 retains the existing JSON keys so older profiles keep their settings.
        public int level1Db = -18, level3Db = -10, level4Db = -6;
        public double level1Seconds = 1.5, level3Seconds = 0.2, level4Seconds = 0.1;
        public int minAlertLevel = 2;
        public int threshold(int tier) {
            return switch(tier) {
                case 1 -> level1Db; case 2 -> loudDb; case 3 -> level3Db; case 4 -> level4Db;
                default -> throw new IllegalArgumentException();
            };
        }
        public double duration(int tier) {
            return switch(tier) {
                case 1 -> level1Seconds; case 2 -> loudSeconds; case 3 -> level3Seconds; case 4 -> level4Seconds;
                default -> throw new IllegalArgumentException();
            };
        }
        public boolean showHud = true;
        public boolean glow = true;
        public boolean limitGlow = false;
        public int glowDb = -15;
        public boolean outlineAt(double db) { return glow && (!limitGlow || db >= glowDb); }
        public boolean focusAudio = true;
        public int focusOtherVolume = 5;
        public boolean detectMusic = true;
        public boolean detectRepeats = true;
        public boolean toast = true;
        public boolean chatAlert = true;
        public boolean alertSound = true;
        public int cooldownSeconds = 3;
    }
}
