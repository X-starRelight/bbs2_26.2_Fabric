package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.BBSRendering;
import net.minecraft.client.ClientClockManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.WorldClock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientClockManager.class)
public class ClientWorldPropertiesMixin
{
    @Inject(method = "getTotalTicks", at = @At("RETURN"), cancellable = true)
    private void bbs$timeOfDay(Holder<WorldClock> clock, CallbackInfoReturnable<Long> info)
    {
        Long time = BBSRendering.getTimeOfDay();
        ClientLevel level = Minecraft.getInstance().level;

        if (time != null && level != null && level.dimensionType().defaultClock().map(clock::equals).orElse(false))
        {
            info.setReturnValue(time);
        }
    }
}
