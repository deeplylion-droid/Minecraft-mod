package com.dolci.registry;

import com.dolci.DolciMod;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, DolciMod.MODID);

    public static final RegistryObject<SoundEvent> REGISTER_CHING = register("register_ching");
    public static final RegistryObject<SoundEvent> REGISTER_DRAWER = register("register_drawer");
    public static final RegistryObject<SoundEvent> BANKNOTES = register("banknotes");
    public static final RegistryObject<SoundEvent> BOING = register("boing");
    public static final RegistryObject<SoundEvent> ZOOM = register("zoom");
    public static final RegistryObject<SoundEvent> INFLATE = register("inflate");
    public static final RegistryObject<SoundEvent> DEFLATE = register("deflate");
    public static final RegistryObject<SoundEvent> FIRE_BREATH = register("fire_breath");
    public static final RegistryObject<SoundEvent> SHRINK = register("shrink");
    public static final RegistryObject<SoundEvent> GROW = register("grow");
    public static final RegistryObject<SoundEvent> DISCO_LOOP = register("disco_loop");
    public static final RegistryObject<SoundEvent> STOMACH = register("stomach");
    public static final RegistryObject<SoundEvent> BURP = register("burp");
    public static final RegistryObject<SoundEvent> BLEAH = register("bleah");
    public static final RegistryObject<SoundEvent> LOVE = register("love");
    public static final RegistryObject<SoundEvent> STAMP = register("stamp");
    public static final RegistryObject<SoundEvent> TEAR = register("tear");
    public static final RegistryObject<SoundEvent> WHISTLE = register("whistle");
    public static final RegistryObject<SoundEvent> FANFARE = register("fanfare");
    public static final RegistryObject<SoundEvent> RIVAL_JINGLE = register("rival_jingle");
    public static final RegistryObject<SoundEvent> MACHINE_LOOP = register("machine_loop");
    public static final RegistryObject<SoundEvent> CANDY_POP = register("candy_pop");
    public static final RegistryObject<SoundEvent> BUBBLE = register("bubble");
    public static final RegistryObject<SoundEvent> REMOTE_CLICK = register("remote_click");
    public static final RegistryObject<SoundEvent> FAINT = register("faint");
    public static final RegistryObject<SoundEvent> DIZZY_LOOP = register("dizzy_loop");
    public static final RegistryObject<SoundEvent> POOF = register("poof");
    public static final RegistryObject<SoundEvent> MONEY_RAIN = register("money_rain");

    private static RegistryObject<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(DolciMod.id(name)));
    }

    private ModSounds() {
    }
}
