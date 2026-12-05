package com.hyrostudio.naves.mixin;

import com.hyrostudio.naves.cliente.ClienteNaves;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Aleja la camara en tercera persona cuando vas dentro de una nave volando (las naves son grandes). */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @ModifyVariable(method = "getMaxZoom", at = @At("HEAD"), argsOnly = true)
    private float desafionaves$zoom(float distancia) {
        return distancia * ClienteNaves.factorZoom();
    }
}
