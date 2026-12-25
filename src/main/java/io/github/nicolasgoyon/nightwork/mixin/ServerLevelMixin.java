package io.github.nicolasgoyon.nightwork.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.nicolasgoyon.nightwork.night.FastNights;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Replaces the jump to the morning with a fast night. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    // Mixin calls the method.
    @SuppressWarnings("UnusedMethod")
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/SleepStatus;areEnoughDeepSleeping(ILjava/util/List;)Z"))
    private boolean nightwork$startFastNight(boolean enoughPlayersSleep) {
        return enoughPlayersSleep && FastNights.canEndNight((ServerLevel) (Object) this);
    }
}
