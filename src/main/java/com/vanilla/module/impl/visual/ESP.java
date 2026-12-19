package com.vanilla.module.impl.visual;

import com.vanilla.Vanilla;
import com.vanilla.event.impl.RenderEvent;
import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.setting.ModeSetting;
import com.vanilla.util.Reflect;

import java.util.function.Consumer;

/**
 * Player ESP. On the render thread we mark every live player entity as
 * "glowing", which the vanilla outline renderer draws through walls in the
 * entity's team colour. No custom GL — the simplest, most survivable path.
 */
public final class ESP extends Module {

    private final ModeSetting target = add(new ModeSetting("target", "players", "players", "all"));

    private final Consumer<RenderEvent> listener = e -> {
        for (Object en : MinecraftAccess.worldEntities()) {
            if (en == MinecraftAccess.player()) continue;
            if (target.is("players") && !en.getClass().getSimpleName().contains("Player")) continue;
            try { en.getClass().getMethod("setGlowing", boolean.class).invoke(en, true); }
            catch (Throwable ignored) {
                // fallback: setFlag(6, true) on legacy entities
                Reflect.call(en, "setFlag",
                        new Class[]{ int.class, boolean.class }, 6, true);
            }
        }
    };

    public ESP() { super("ESP", Category.VISUAL, "Glow enemies through walls"); }

    @Override protected void onEnable()  { Vanilla.EVENTS.subscribe(RenderEvent.class, listener); }
    @Override protected void onDisable() {
        Vanilla.EVENTS.unsubscribe(RenderEvent.class, listener);
        for (Object en : MinecraftAccess.worldEntities()) {
            try { en.getClass().getMethod("setGlowing", boolean.class).invoke(en, false); } catch (Throwable ignored) {}
        }
    }
}
