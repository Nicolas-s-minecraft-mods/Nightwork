package io.github.nicolasgoyon.nightwork.night;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.nicolasgoyon.nightwork.Nightwork;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * The initial rate of the clock during a fast night. Minecraft saves the fast rate in the world. After a crash, the
 * next start of the server restores the initial rate with this data.
 */
final class SavedClockRate extends SavedData {
    private record Entry(Holder<WorldClock> clock, float rate) {
        private static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                WorldClock.CODEC.fieldOf("clock").forGetter(Entry::clock),
                Codec.FLOAT.fieldOf("rate").forGetter(Entry::rate)).apply(instance, Entry::new));
    }

    private static final Codec<SavedClockRate> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Entry.CODEC.optionalFieldOf("initial").forGetter(data -> data.entry)).apply(instance, SavedClockRate::new));
    private static final SavedDataType<SavedClockRate> TYPE = new SavedDataType<>(Nightwork.id("clock_rate"),
            () -> new SavedClockRate(Optional.empty()), CODEC, DataFixTypes.SAVED_DATA_WORLD_CLOCKS);

    private Optional<Entry> entry;

    private SavedClockRate(Optional<Entry> entry) {
        this.entry = entry;
    }

    /** Saves the initial rate of a clock at the start of a fast night. */
    static void save(MinecraftServer server, Holder<WorldClock> clock, float rate) {
        get(server).set(Optional.of(new Entry(clock, rate)));
    }

    /** Gives the clock its initial rate, if a fast night saved it. */
    static void restore(MinecraftServer server) {
        SavedClockRate data = get(server);
        data.entry.ifPresent(entry -> server.clockManager().setRate(entry.clock(), entry.rate()));
        data.set(Optional.empty());
    }

    private static SavedClockRate get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    private void set(Optional<Entry> value) {
        if (!entry.equals(value)) {
            entry = value;
            setDirty();
        }
    }
}
