package org.silentcrown.oracle;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
public final class OracleSounds {
 private static SoundEvent sound(String name){var id=OracleMod.id(name);return Registry.register(BuiltInRegistries.SOUND_EVENT,id,SoundEvent.createVariableRangeEvent(id));}
 public static final SoundEvent GAZE=sound("gaze"),CURSE=sound("curse"),WAVE=sound("wave");
 public static final SoundEvent[] GUIDE={sound("guide.start"),sound("guide.notice"),sound("guide.breathe"),sound("guide.imagine"),sound("guide.rest"),sound("guide.return")};
 public static void init(){}
}