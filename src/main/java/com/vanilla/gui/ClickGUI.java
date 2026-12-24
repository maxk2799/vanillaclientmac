package com.vanilla.gui;

import com.vanilla.Vanilla;
import com.vanilla.loader.Log;
import com.vanilla.module.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

public final class ClickGUI {
    public boolean isOpen = false;
    private int mouseX = 0;
    private int mouseY = 0;
    private int startX = 10;
    private int startY = 10;
    private int width = 200;
    private int height = 350;
    private List<ModuleButton> buttons = new ArrayList<>();
    private int visibleStart = 0;
    private int visibleCount = 10;
    
    public boolean isOpen() { return isOpen; }
    
    public void initialise() {
        Log.info("ClickGUI ready");
        
        HudRenderCallback.EVENT.register((context, delta) -> {
            if (isOpen) {
                MinecraftClient mc = MinecraftClient.getInstance();
                try {
                    Field xField = mc.mouse.getClass().getDeclaredField("x");
                    Field yField = mc.mouse.getClass().getDeclaredField("y");
                    xField.setAccessible(true);
                    yField.setAccessible(true);
                    mouseX = (int) xField.getDouble(mc.mouse);
                    mouseY = (int) yField.getDouble(mc.mouse);
                } catch (Exception e) {
                    Log.error("Failed to get mouse pos", e);
                }
                render(context);
            }
        });
    }
    
    public void toggle() {
        isOpen = !isOpen;
        if (isOpen) {
            createButtons();
        }
        Log.info("GUI " + (isOpen ? "opened" : "closed"));
    }
    
    public void onMouseClick(int mx, int my) {
        for (ModuleButton btn : buttons) {
            if (btn.isHovered(mx, my)) {
                btn.toggle();
                Log.info("Clicked: " + btn.module.name);
                return;
            }
        }
    }
    
    private void createButtons() {
        buttons.clear();
        int y = startY + 25;
        for (Module m : Vanilla.MODULES.all()) {
            buttons.add(new ModuleButton(startX + 5, y, width - 10, 20, m));
            y += 22;
        }
        Log.info("Created " + buttons.size() + " module buttons");
    }
    
    private void render(DrawContext context) {
        MinecraftClient mc = MinecraftClient.getInstance();
        
        // Draw background
        context.fill(startX, startY, startX + width, startY + height, 0xFF1A1A20);
        
        // Draw title
        context.drawCenteredTextWithShadow(mc.textRenderer, 
            "VANILLA", startX + width/2, startY + 5, 0xFF00FF00);
        
        // Draw module count
        drawText(context, mc, buttons.size() + " modules", startX + 5, startY + 20, 0xFFAAAAAA);
        
        // Draw visible buttons
        int y = startY + 35;
        for (int i = 0; i < Math.min(10, buttons.size()); i++) {
            ModuleButton btn = buttons.get(i);
            btn.y = y;
            btn.render(context, mc);
            y += 22;
        }
        
        // Draw scroll indicator
        if (buttons.size() > 10) {
            drawText(context, mc, "↓ More modules ↓", startX + 5, startY + height - 10, 0xFFAAAAAA);
        }
    }
    
    private void drawText(DrawContext context, MinecraftClient mc, String text, int x, int y, int color) {
        try {
            Method drawMethod = DrawContext.class.getDeclaredMethod("drawText", 
                mc.textRenderer.getClass(), String.class, int.class, int.class, int.class, boolean.class);
            drawMethod.invoke(context, mc.textRenderer, text, x, y, color, false);
        } catch (Exception e) {
            Log.error("Failed to draw text", e);
        }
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
        
        boolean isHovered() {
            return isHovered(mouseX, mouseY);
        }
        
        boolean isHovered(int mx, int my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
        
        void toggle() {
            module.toggle();
        }
        
        void render(DrawContext context, MinecraftClient mc) {
            boolean hovered = isHovered();
            boolean enabled = module.isEnabled();
            int color = enabled ? 0xFF00AA00 : (hovered ? 0xFF303040 : 0xFF252530);
            
            context.fill(x, y, x + w, y + h, color);
            
            String text = (enabled ? "✓ " : "○ ") + module.name;
            drawText(context, mc, text, x + 5, y + 3, 0xFFFFFFFF);
            
            if (hovered) {
                context.fill(x, y, x + w, y + h, 0x50FFFFFF);
            }
        }
    }
}
