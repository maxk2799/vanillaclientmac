package com.vanilla.gui;

import com.vanilla.Vanilla;
import com.vanilla.loader.Log;
import com.vanilla.module.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

import java.util.ArrayList;
import java.util.List;

public final class ClickGUI {
    public boolean isOpen = false;
    private int startX = 100;
    private int startY = 100;
    private int width = 250;
    private int height = 400;
    private List<ModuleButton> buttons = new ArrayList<>();
    
    public boolean isOpen() { return isOpen; }
    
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
        if (isOpen) {
            createButtons();
            Log.info("GUI opened - " + Vanilla.MODULES.all().size() + " modules");
        } else {
            Log.info("GUI closed");
        }
    }
    
    public void onMouseClick(int mx, int my) {
        Log.info("Mouse click at: " + mx + ", " + my);
        for (ModuleButton btn : buttons) {
            if (btn.isHovered(mx, my)) {
                btn.toggle();
                Log.info("Toggled: " + btn.module.name + " -> " + btn.module.isEnabled());
                return;
            }
        }
        Log.info("Click missed all buttons");
    }
    
    private void createButtons() {
        buttons.clear();
        int y = startY + 30;
        for (Module m : Vanilla.MODULES.all()) {
            if (buttons.size() < 15) { // Show first 15
                buttons.add(new ModuleButton(startX + 5, y, width - 10, 22, m));
                y += 24;
            }
        }
        Log.info("Created " + buttons.size() + " buttons");
    }
    
    private void render(DrawContext context) {
        MinecraftClient mc = MinecraftClient.getInstance();
        
        // Draw background
        context.fill(startX, startY, startX + width, startY + height, 0xFF202025);
        
        // Draw border
        context.drawHorizontalLine(startX, startX + width, startY, 0xFFFFFFFF);
        context.drawHorizontalLine(startX, startX + width, startY + height, 0xFFFFFFFF);
        context.drawVerticalLine(startX, startY, startY + height, 0xFFFFFFFF);
        context.drawVerticalLine(startX + width, startY, startY + height, 0xFFFFFFFF);
        
        // Draw title
        context.drawCenteredTextWithShadow(mc.textRenderer, 
            "VANILLA", startX + width/2, startY + 10, 0xFF00FF00);
        
        // Draw module count
        context.drawCenteredTextWithShadow(mc.textRenderer, 
            buttons.size() + " modules", startX + width/2, startY + 22, 0xFFAAAAAA);
        
        // Draw buttons
        for (ModuleButton btn : buttons) {
            btn.render(context, mc);
        }
        
        // Draw close hint
        context.drawCenteredTextWithShadow(mc.textRenderer, 
            "Right Shift to close", startX + width/2, startY + height - 10, 0xFFAAAAAA);
    }
    
    public void dispose() {
        isOpen = false;
    }
    
    public void render() {}
    
    class ModuleButton {
        int x, y, w, h;
        Module module;
        
        ModuleButton(int x, int y, int w, int h, Module m) {
            this.x = x; this.y = y; this.w = w; this.h = h; this.module = m;
        }
        
        boolean isHovered(int mx, int my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
        
        void toggle() {
            module.toggle();
        }
        
        void render(DrawContext context, MinecraftClient mc) {
            boolean enabled = module.isEnabled();
            int color = enabled ? 0xFF008800 : 0xFF252530;
            
            context.fill(x, y, x + w, y + h, color);
            
            String text = (enabled ? "[ON] " : "[OFF] ") + module.name;
            context.drawText(mc.textRenderer, text, x + 5, y + 5, 0xFFFFFFFF, false);
        }
    }
}
