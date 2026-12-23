package com.vanilla;

import com.vanilla.event.EventBus;
import com.vanilla.gui.ClickGUI;
import com.vanilla.loader.Log;
import com.vanilla.module.ModuleManager;

public final class Vanilla {
    public static final String NAME = "Vanilla";
    public static final String VERSION = "1.21.11";
    public static final String TARGET_MC = "1.21.11";
    
    public static final EventBus EVENTS = new EventBus();
    public static final ModuleManager MODULES = new ModuleManager();
    public static final ClickGUI GUI = new ClickGUI();
    
    private static volatile boolean booted = false;
    private static volatile boolean alive = true;
    
    public static void boot() {
        if (booted) return;
        booted = true;
        
        Log.info("Vanilla Client " + VERSION + " booting...");
        MODULES.initialise();
        GUI.initialise();
        
        Log.info("Loaded " + MODULES.all().size() + " modules");
        Log.info("Press Right Shift to open GUI");
    }
    
    public static void die() {
        alive = false;
        MODULES.disableAll();
        GUI.dispose();
        Log.info("Vanilla Client killed");
    }
    
    public static int tickCount;
    public static int renderCount;
    
    public static void onClientTick() {
        if (!alive) return;
        tickCount++;
        MODULES.tick();
    }
}
