package com.vanilla.module;

import com.vanilla.module.impl.combat.*;
import com.vanilla.module.impl.cpvp.*;
import com.vanilla.module.impl.mace.*;
import com.vanilla.module.impl.misc.*;
import com.vanilla.module.impl.movement.*;
import com.vanilla.module.impl.visual.*;

import java.util.*;

public final class ModuleManager {

    private final List<Module> modules = new ArrayList<>();

    public void initialise() {
        // combat
        add(new Killaura());
        add(new Reach());
        add(new Criticals());
        add(new AutoBlock());
        add(new Hitboxes());
        add(new Velocity());
        add(new AntiKnockback());
        add(new LeftClicker());
        add(new TriggerBot());
        add(new AutoDetap());
        add(new AutoDoubleHand());

        // cpvp
        add(new AutoCrystal());
        add(new Surround());
        add(new Burrow());
        add(new AutoTotem());
        add(new AntiCrystal());

        // mace (1.21+ wind-charge / smash mechanics)
        add(new MaceBoost());
        add(new SmashBoost());
        add(new WindCharge());

        // movement
        add(new Sprint());
        add(new Bhop());
        add(new Scaffold());
        add(new Fastbreak());

        // visual
        add(new ESP());
        add(new Tracers());
        add(new Fullbright());

        // misc
        add(new Kill());
        add(new KeyAuth());

        System.out.println("[vanilla] loaded " + modules.size() + " modules.");
    }

    public void tick() {
        for (Module m : modules) {
            if (!m.isEnabled()) continue;
            try { if (m instanceof Tickable t) t.onTick(); }
            catch (Throwable t) { System.err.println("[vanilla] " + m.name + " tick err: " + t); }
        }
    }

    public void disableAll() {
        for (Module m : modules) if (m.isEnabled()) m.setEnabled(false);
    }

    public List<Module> all() { return Collections.unmodifiableList(modules); }

    public List<Module> byCategory(Category c) {
        List<Module> out = new ArrayList<>();
        for (Module m : modules) if (m.category == c) out.add(m);
        return out;
    }

    public Module get(String name) {
        for (Module m : modules) if (m.name.equalsIgnoreCase(name)) return m;
        return null;
    }

    private void add(Module m) { modules.add(m); }

    /** Any module that wants per-tick logic implements this. Modules without
     *  tick behaviour (pure packet listeners, visuals) can skip it. */
    public interface Tickable { void onTick(); }
}
