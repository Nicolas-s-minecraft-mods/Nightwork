package io.github.nicolasgoyon.nightwork.catchup;

import io.github.nicolasgoyon.nightwork.NightworkTags;
import io.github.nicolasgoyon.nightwork.api.SleepCatchUp;
import io.github.nicolasgoyon.nightwork.mixin.FurnaceAccessor;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Gives the missing ticks to the block entities of a chunk. */
final class BlockEntityCatchUp {
    private static final int INPUT_SLOT = 0;
    private static final int RESULT_SLOT = 2;

    private BlockEntityCatchUp() {
    }

    static void run(ServerLevel level, LevelChunk chunk, int ticks) {
        if (chunk.getBlockEntities().isEmpty()) {
            return;
        }
        // A copy: a ticker can add or remove a block entity.
        for (BlockEntity entity : List.copyOf(chunk.getBlockEntities().values())) {
            if (entity.isRemoved()) {
                continue;
            }
            SleepCatchUp handler = level.getCapability(SleepCatchUp.CAPABILITY, entity.getBlockPos(),
                    entity.getBlockState(), entity, null);
            if (handler != null) {
                handler.advance(ticks);
            } else if (entity.typeHolder().is(NightworkTags.CATCH_UP)) {
                tick(level, entity, ticks);
            }
        }
    }

    /** Calls the ticker of the block entity one time for each missing tick. */
    @SuppressWarnings("unchecked")
    private static <T extends BlockEntity> void tick(ServerLevel level, T entity, int ticks) {
        BlockPos pos = entity.getBlockPos();
        for (int i = 0; i < ticks && !entity.isRemoved(); i++) {
            BlockState state = entity.getBlockState();
            BlockEntityTicker<T> ticker = state.getTicker(level, (BlockEntityType<T>) entity.getType());
            if (ticker == null || (entity instanceof AbstractFurnaceBlockEntity furnace && waits(furnace))) {
                return;
            }
            ticker.tick(level, pos, state, entity);
        }
    }

    /**
     * Tells if a furnace waits: it has nothing to cook, its output is full, or its last tick did not cook. A furnace
     * that waits gets no missing ticks, so that its fuel does not burn for nothing before the next item comes.
     */
    private static boolean waits(AbstractFurnaceBlockEntity furnace) {
        ItemStack result = furnace.getItem(RESULT_SLOT);
        boolean full = !result.isEmpty()
                && result.getCount() >= Math.min(furnace.getMaxStackSize(), result.getMaxStackSize());
        if (full || furnace.getItem(INPUT_SLOT).isEmpty()) {
            return true;
        }
        FurnaceAccessor state = (FurnaceAccessor) furnace;
        // A lit furnace with an item cooks. With a recipe that cannot run, its timer stays at 0.
        return state.nightwork$getCookingTimer() == 0 && state.nightwork$getLitTimeRemaining() > 0
                && !canCook(furnace);
    }

    private static boolean canCook(AbstractFurnaceBlockEntity furnace) {
        if (!(furnace.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        FurnaceAccessor state = (FurnaceAccessor) furnace;
        ItemStack result = furnace.getItem(RESULT_SLOT);
        var input = new SingleRecipeInput(furnace.getItem(INPUT_SLOT));
        return state.nightwork$getQuickCheck().getRecipeFor(input, level).map(recipe -> recipe.value().assemble(input))
                .filter(output -> result.isEmpty() || (ItemStack.isSameItemSameComponents(result, output)
                        && result.getCount() + output.getCount() <= result.getMaxStackSize()))
                .isPresent();
    }
}
