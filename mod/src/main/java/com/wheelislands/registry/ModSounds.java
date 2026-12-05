package com.wheelislands.registry;

import com.wheelislands.WheelIslands;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/**
 * Custom sound events. assets/wheelislands/sounds.json maps them onto vanilla sound events so the mod needs no
 * audio files - drop .ogg files into assets/wheelislands/sounds/ and edit sounds.json to replace them.
 */
public final class ModSounds {
	public static SoundEvent WHEEL_SPIN, WHEEL_STOP, MECHANISM, EVENT_GOOD, EVENT_BAD, EVENT_SEA, EVENT_SPECIAL, WAR_DECLARE, ALARM, RECRUIT, CAPTURE, CANNON_FIRE, CANNON_LOAD;

	private ModSounds() {
	}

	private static SoundEvent reg(String id) {
		Identifier i = new Identifier(WheelIslands.MOD_ID, id);
		return Registry.register(Registries.SOUND_EVENT, i, SoundEvent.of(i));
	}

	public static void register() {
		WHEEL_SPIN = reg("wheel.spin");
		WHEEL_STOP = reg("wheel.stop");
		MECHANISM = reg("mechanism");
		EVENT_GOOD = reg("event.good");
		EVENT_BAD = reg("event.bad");
		EVENT_SEA = reg("event.sea");
		EVENT_SPECIAL = reg("event.special");
		WAR_DECLARE = reg("war.declare");
		ALARM = reg("alarm");
		RECRUIT = reg("recruit");
		CAPTURE = reg("capture");
		CANNON_FIRE = reg("cannon.fire");
		CANNON_LOAD = reg("cannon.load");
	}
}
