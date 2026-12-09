package org.silentcrown.arena;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
public final class ArenaSounds{
 private static SoundEvent sound(String n){var id=ArenaMod.id(n);return Registry.register(BuiltInRegistries.SOUND_EVENT,id,SoundEvent.createVariableRangeEvent(id));}
 public static final SoundEvent AWAKEN=sound("awaken"),TELL=sound("tell"),IMPACT=sound("impact"),FRACTURE=sound("fracture"),VOLLEY=sound("volley"),CHARGE=sound("charge");
 public static void init(){}
}