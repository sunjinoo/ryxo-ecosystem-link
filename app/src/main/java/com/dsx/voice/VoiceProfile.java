package com.dsx.voice;

import java.util.List;

/**
 * The six voices Lisa offers.
 *
 * A profile is not a recording and not a promised voice actor: it is a set of speech parameters (speed, pitch and
 * a preferred system voice name) handed to whatever speech engine this machine actually has. The interface says
 * which engine is in use, so a profile never claims a sound the machine cannot make.
 */
public final class VoiceProfile {

    public final String id;
    public final String name;
    public final String nameAr;
    public final String description;
    /** Words per minute, the unit every engine here understands. */
    public final int wordsPerMinute;
    /** 0-99, the espeak/Windows scale. */
    public final int pitch;
    /** Preferred system voice name, used when that voice is installed; otherwise the engine default is used. */
    public final String preferredVoice;

    private VoiceProfile(String id, String name, String nameAr, String description,
                         int wordsPerMinute, int pitch, String preferredVoice) {
        this.id = id;
        this.name = name;
        this.nameAr = nameAr;
        this.description = description;
        this.wordsPerMinute = wordsPerMinute;
        this.pitch = pitch;
        this.preferredVoice = preferredVoice;
    }

    public static final List<VoiceProfile> ALL = List.of(
            new VoiceProfile("warm", "Warm", "دافئ",
                    "The default: a natural pace at a middle pitch.", 168, 52, "english"),
            new VoiceProfile("calm", "Calm", "هادئ",
                    "Slower and lower, for long explanations.", 140, 42, "english"),
            new VoiceProfile("bright", "Bright", "مشرق",
                    "Quicker and lighter, for short answers.", 190, 62, "english"),
            new VoiceProfile("deep", "Deep", "عميق",
                    "Low and deliberate, close to a narration voice.", 132, 32, "english"),
            new VoiceProfile("precise", "Precise", "دقيق",
                    "Even and unhurried, for technical readings and numbers.", 155, 48, "english"),
            new VoiceProfile("arabic-natural", "Arabic Natural", "عربي طبيعي",
                    "Tuned for Arabic speech: a slower pace and a warmer pitch.", 145, 50, "arabic"));

    public static VoiceProfile byId(String id) {
        for (VoiceProfile p : ALL) if (p.id.equals(id)) return p;
        return ALL.get(0);
    }

    public static String defaultId() { return ALL.get(0).id; }
}
