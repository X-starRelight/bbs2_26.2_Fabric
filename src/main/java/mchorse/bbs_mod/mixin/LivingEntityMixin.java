package mchorse.bbs_mod.mixin;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.actions.types.AttackActionClip;
import mchorse.bbs_mod.actions.types.SwipeActionClip;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.morphing.IMorphProvider;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityDimensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityMixin
{
    @Inject(method = "actuallyHurt", at = @At("HEAD"))
    public void onApplyDamage(ServerLevel level, DamageSource source, float amount, CallbackInfo info)
    {
        Entity attacker = source.getEntity();

        if (source.getDirectEntity() == attacker && attacker != null && attacker.getClass() == ServerPlayer.class)
        {
            BBSMod.getActions().addAction((ServerPlayer) attacker, () ->
            {
                AttackActionClip clip = new AttackActionClip();

                clip.damage.set(amount);

                return clip;
            });
        }
    }

    @Inject(method = "swing(Lnet/minecraft/world/InteractionHand;Z)V", at = @At("RETURN"))
    private void bbs$recordSwing(InteractionHand hand, boolean sendToSwingingEntity, CallbackInfo info)
    {
        if ((Object) this instanceof ServerPlayer player && player.swingTime == -1)
        {
            BBSMod.getActions().addAction(player, SwipeActionClip::new);

            if (BBSSettings.recordingSwipeDamage.get())
            {
                BBSMod.getActions().addAction(player, () ->
                {
                    AttackActionClip clip = new AttackActionClip();

                    clip.damage.set(2F);

                    return clip;
                });
            }
        }
    }

    @Inject(method = "getDimensions", at = @At("RETURN"), cancellable = true)
    private void bbs$getMorphDimensions(CallbackInfoReturnable<EntityDimensions> info)
    {
        if (this instanceof IMorphProvider provider && provider.getMorph() != null)
        {
            Form form = provider.getMorph().getForm();

            if (form != null && form.hitbox.get())
            {
                LivingEntity entity = (LivingEntity) (Object) this;
                EntityDimensions dimensions = info.getReturnValue();
                float height = form.hitboxHeight.get() * (entity.isShiftKeyDown() ? form.hitboxSneakMultiplier.get() : 1F);
                EntityDimensions hitbox = dimensions.fixed()
                    ? EntityDimensions.fixed(form.hitboxWidth.get(), height)
                    : EntityDimensions.scalable(form.hitboxWidth.get(), height);

                info.setReturnValue(hitbox.withEyeHeight(form.hitboxEyeHeight.get() * height));
            }
        }
    }
}
