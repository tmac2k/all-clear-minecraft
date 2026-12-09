package com.tmac2k.allclear.registry;

import com.tmac2k.allclear.AllClear;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * All Clear's own sound events. assets/allclear/sounds.json says what plays for each; for now they are
 * built from pitched and mixed vanilla samples, so swapping in recorded sounds later needs no code.
 */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, AllClear.MODID);

    // R5: the Restless.
    public static final DeferredHolder<SoundEvent, SoundEvent> RESTLESS_AMBIENT = event("entity.restless.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> RESTLESS_HURT = event("entity.restless.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> RESTLESS_DEATH = event("entity.restless.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> RESTLESS_STEP = event("entity.restless.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> RESTLESS_SNIFF = event("entity.restless.sniff");
    public static final DeferredHolder<SoundEvent, SoundEvent> RESTLESS_LUNGE = event("entity.restless.lunge");
    /** Fun review P1-11: the Caller's call, heard far off. */
    public static final DeferredHolder<SoundEvent, SoundEvent> RESTLESS_CALL = event("entity.restless.call");

    // Fun review backlog 15: voices of our own (vanilla sounds remixed in sounds.json), each with a subtitle.
    public static final DeferredHolder<SoundEvent, SoundEvent> ANDROID_HURT = event("entity.facsimile.android_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANDROID_DEATH = event("entity.facsimile.android_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> CUSTODIAN_HURT = event("entity.custodian.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> CUSTODIAN_DEATH = event("entity.custodian.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> CUSTODIAN_WINDUP = event("entity.custodian.windup");
    public static final DeferredHolder<SoundEvent, SoundEvent> CUSTODIAN_SLAM = event("entity.custodian.slam");
    public static final DeferredHolder<SoundEvent, SoundEvent> CREW_HURT = event("entity.crew.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> CREW_DEATH = event("entity.crew.death");

    // The Forgotten: wordless, muffled cries; the subtitles carry the words.
    public static final DeferredHolder<SoundEvent, SoundEvent> FORGOTTEN_CRY_PLEASE = event("entity.forgotten.cry_please");
    public static final DeferredHolder<SoundEvent, SoundEvent> FORGOTTEN_CRY_DONT = event("entity.forgotten.cry_dont");
    public static final DeferredHolder<SoundEvent, SoundEvent> FORGOTTEN_CRY_GIVE_BACK = event("entity.forgotten.cry_give_back");
    public static final DeferredHolder<SoundEvent, SoundEvent> FORGOTTEN_DEATH = event("entity.forgotten.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> FORGOTTEN_STARTLED = event("entity.forgotten.startled");
    public static final DeferredHolder<SoundEvent, SoundEvent> FORGOTTEN_RUMMAGE = event("entity.forgotten.rummage");

    // Act 0 opening cinematic: the placeholder ambient bed and the signal cue (synthesized, not final).
    public static final DeferredHolder<SoundEvent, SoundEvent> CINEMATIC_ACT0_AMBIENT = event("cinematic.act0.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> CINEMATIC_ACT0_SIGNAL = event("cinematic.act0.signal");

    // 11.1: the recall tone motif (story/Motif.java plays these note by note) and the per-chapter ambience (story/Ambience.java).
    public static final DeferredHolder<SoundEvent, SoundEvent> RECALL_TONE = event("story.recall.tone");
    public static final DeferredHolder<SoundEvent, SoundEvent> RECALL_SHIMMER = event("story.recall.shimmer");
    public static final DeferredHolder<SoundEvent, SoundEvent> RECALL_SWELL = event("story.recall.swell");
    public static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_WIND = event("ambient.chapter.wind");
    public static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_RESTLESS_FAR = event("ambient.chapter.restless_far");
    public static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_HUM = event("ambient.chapter.hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_CYAN = event("ambient.chapter.cyan");

    // STEWARD's perimeter: vanilla sounds under our own names, so the subtitles say what it is ("Spire fires", not "Warden booms").
    public static final DeferredHolder<SoundEvent, SoundEvent> PERIMETER_TELL = event("perimeter.tell");
    // E S6: the story's voices (rendered by ./gradlew renderSfx)
    public static final DeferredHolder<SoundEvent, SoundEvent> STEWARD_VOICE_2 = event("story.steward_voice_2");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEWARD_VOICE_3 = event("story.steward_voice_3");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEWARD_VOICE_4 = event("story.steward_voice_4");
    public static final DeferredHolder<SoundEvent, SoundEvent> MARIAN_RADIO = event("story.marian_radio");
    public static final DeferredHolder<SoundEvent, SoundEvent> CREW_RADIO = event("story.crew_radio");
    public static final DeferredHolder<SoundEvent, SoundEvent> PERIMETER_SHOT = event("perimeter.shot");
    /** Proposal D4: the Choir, far off at dusk (interim: vanilla samples pitched low). */
    public static final DeferredHolder<SoundEvent, SoundEvent> CHOIR_FAR = event("story.choir_far");

    private static DeferredHolder<SoundEvent, SoundEvent> event(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(AllClear.id(name)));
    }

    private ModSounds() {}
}
