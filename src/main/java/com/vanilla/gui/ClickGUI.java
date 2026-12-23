package com.vanilla.gui;

import com.vanilla.Vanilla;
import com.vanilla.loader.Log;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

public final class ClickGUI {
    public boolean isOpen = false;
    
    public void initialise() {
        Log.info("ClickGUI ready");
        
        HudRenderCallback.EVENT.register((context, delta) -> {
            if (isOpen) {
                render(context);
            }
        });
    }
    
    public void toggle() {
        isOpen = !isOpen;
        Log.info("GUI " + (isOpen ? "opened" : "closed"));
    }
    
    private void render(DrawContext context) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int centerX = mc.getWindow().getScaledWidth() / 2;
        int y = 50;
        
        // Draw background box
        context.fill(centerX - 150, y, centerX + 150, y + 80, 0xFF202025);
        
        // Draw title
        context.drawCenteredTextWithShadow(mc.textRenderer, "VANILLA CLIENT", 
            centerX, y + 10, 0xFF00FF00);
        
        // Draw module count
        context.drawCenteredTextWithShadow(mc.textRenderer, 
            "Modules: " + Vanilla.MODULES.all().size(), 
            centerX, y + 35, 0xFFFFFFFF);
        
        // Draw toggle hint
        context.drawCenteredTextWithShadow(mc.textRenderer, 
            "Press Right Shift to close", 
            centerX, y + 55, 0xFFAAAAAA);
    }
    
    public void dispose() {
        isOpen = false;
    }
    
    public void render() {}
}
