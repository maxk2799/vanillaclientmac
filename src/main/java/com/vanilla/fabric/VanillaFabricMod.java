package com.vanilla.fabric;

import net.fabricmc.api.ModInitializer;
import com.vanilla.Vanilla;
import com.vanilla.loader.Log;

public class VanillaFabricMod implements ModInitializer {
    
    @Override
    public void onInitialize() {
        Log.init();
        Log.info("Vanilla Client " + Vanilla.VERSION + " initializing...");
        Log.info("Target: " + Vanilla.TARGET_MC);
        
        // Initialize modules
        Vanilla.MODULES.initialise();
        Log.info("Loaded " + Vanilla.MODULES.all().size() + " modules");
    }
}
