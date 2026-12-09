package org.silentcrown.sentinel;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
public final class SovereignSounds {
 private static SoundEvent sound(String path){var id=SentinelMod.id(path);return Registry.register(BuiltInRegistries.SOUND_EVENT,id,SoundEvent.createVariableRangeEvent(id));}
 public static final SoundEvent AWAKEN=sound("sovereign.awaken"),CHARGE=sound("sovereign.charge"),LOCK=sound("sovereign.lock"),BEAM=sound("sovereign.beam"),CAPTURE=sound("sovereign.capture"),THROW=sound("sovereign.throw"),FRACTURE=sound("sovereign.fracture"),IMPACT=sound("sovereign.impact"),TELL=sound("sovereign.tell");
 public static void init(){}
}