package io.github.nicolasgoyon.nightwork;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** The tags that select the objects that get the missing ticks of a fast night. */
public final class NightworkTags {
    /** The block entities whose ticker gets the missing ticks. */
    public static final TagKey<BlockEntityType<?>> CATCH_UP =
            TagKey.create(Registries.BLOCK_ENTITY_TYPE, Nightwork.id("catch_up"));
    /** The blocks whose random tick gets the missing ticks. */
    public static final TagKey<Block> GROWS = TagKey.create(Registries.BLOCK, Nightwork.id("grows"));
    /** The animals whose age gets the missing ticks. */
    public static final TagKey<EntityType<?>> AGES = TagKey.create(Registries.ENTITY_TYPE, Nightwork.id("ages"));
    /** The mobs that move faster while all the players sleep. */
    public static final TagKey<EntityType<?>> FASTER_MOVEMENT =
            TagKey.create(Registries.ENTITY_TYPE, Nightwork.id("faster_movement"));

    private NightworkTags() {
    }
}
