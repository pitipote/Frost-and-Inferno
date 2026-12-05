package org.frostinferno.mixin;

import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import org.frostinferno.worldgen.CitySurveyCoordinator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public abstract class ServerLevelSurveyMixin {
    @Inject(method="save",at=@At("HEAD"))
    private void frostinferno$checkpointOnSave(CallbackInfo ci) {
        CitySurveyCoordinator.checkpointOnSave((ServerLevel)(Object)this);
    }
    @Inject(method="tick",at=@At("TAIL"))
    private void frostinferno$surveyTick(BooleanSupplier hasTime,CallbackInfo ci) {
        CitySurveyCoordinator.tick((ServerLevel)(Object)this);
    }
}
