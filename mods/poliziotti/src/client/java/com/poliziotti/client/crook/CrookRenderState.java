package com.poliziotti.client.crook;

import com.poliziotti.crime.CrimeKind;
import com.poliziotti.entity.Crook;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What a crook looks like in this frame: the villager, plus what it is doing and wearing. */
public class CrookRenderState extends VillagerRenderState {
    public int id;
    public Crook.Phase phase = Crook.Phase.PROWL;
    /** Ticks (with the partial tick) since the phase / the action started. */
    public float phaseAge;
    public Crook.Action action = Crook.Action.NONE;
    public float actionAge = 1000.0F;
    public CrimeKind crime = CrimeKind.BURGLARY;
    public boolean masked;
    /** 0 none, 1 string, 2 gold. */
    public int cuffs;
    public boolean sack;
    public boolean bat;
    public boolean spray;
    /** A stolen animal held up over the head. */
    public boolean holdsAnimal;
    /** Grit left, 0..1 (at 0 it is stunned). */
    public float grit = 1.0F;
    public float hitAge = 1000.0F;
    /** Moving fast (running away). */
    public boolean running;
    public boolean jailed;
    /** What it holds in the free right hand (bat, spray can). */
    public final ItemStackRenderState handItem = new ItemStackRenderState();
    /** The nickname over the head (null: hidden, it looks like any villager). */
    public @Nullable Component nickname;
    public int nicknameColor = 0xFFFFFFFF;
    public boolean showGrit;
    /** The handcuffs' string or chain, from the hands to the cop's hand (world positions). */
    public @Nullable Vec3 tetherFrom;
    public @Nullable Vec3 tetherTo;

    /** Arms crossed like any villager: disguised, cuffed or in a prison. */
    public boolean crossedArms() {
        return this.phase == Crook.Phase.CUFFED || this.phase == Crook.Phase.JAILED
                || (this.phase == Crook.Phase.PROWL || this.phase == Crook.Phase.HIDE) && !this.masked;
    }
}
