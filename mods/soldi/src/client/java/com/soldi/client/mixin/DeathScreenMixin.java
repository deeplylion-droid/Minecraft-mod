package com.soldi.client.mixin;

import com.soldi.client.ClientMatch;
import com.soldi.client.Faces;
import com.soldi.net.Net;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What coming back costs, written over the respawn button (in red if it is more than you have). */
@Mixin(DeathScreen.class)
public abstract class DeathScreenMixin extends Screen {
    protected DeathScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void soldi$price(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
        Net.Entry me = ClientMatch.mine();
        int price = ClientMatch.cost(ClientMatch.prices().respawn());
        if (!ClientMatch.playing() || me == null || price <= 0) {
            return;
        }
        boolean deadly = me.balance() <= price;
        Component c = Component.translatable(deadly ? "soldi.death.deadly" : "soldi.death.price", ClientMatch.euros(price), ClientMatch.euros(me.balance()));
        int w = this.font.width(c) + 20;
        int x = this.width / 2 - w / 2;
        int y = this.height / 4 + 124;
        g.fill(x - 3, y - 4, x + w + 3, y + 14, 0xA0000000);
        Faces.icon(g, "rinascere", x, y - 2, 14.0F, -1);
        g.text(this.font, c, x + 18, y + 2, deadly ? 0xFFFF5040 : 0xFFFFE0B0);
    }
}
