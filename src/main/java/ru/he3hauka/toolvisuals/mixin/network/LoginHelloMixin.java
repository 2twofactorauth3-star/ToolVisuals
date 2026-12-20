package ru.he3hauka.toolvisuals.mixin.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.login.ClientboundHelloPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ClientboundHelloPacket.class)
public abstract class LoginHelloMixin {
    @Redirect(method = "<init>(Lnet/minecraft/network/FriendlyByteBuf;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/FriendlyByteBuf;readBoolean()Z"),
            require = 1, allow = 1)
    boolean toolvisuals$readAuthenticationFlag(FriendlyByteBuf input) {
        return !input.isReadable() || input.readBoolean();
    }
}
