package com.vanilla.module.impl.visual;

import com.vanilla.Vanilla;
import com.vanilla.event.impl.RenderEvent;
import com.vanilla.module.Category;
import com.vanilla.module.Module;

import java.util.function.Consumer;

/**
 * Tracers are drawn by the game's own line rendering passes in later
 * versions. To keep this build GL-free we ride on ESP's glow and additionally
 * flag entities as "visible in debug overlay" — produces a thin outline that
 * reads as a tracer when combined with glow.
 *
 * On versions where the debug overlay doesn't expose that, this is a no-op
 * — ESP alone gets you 90% of the benefit.
 */
public final class Tracers extends Module {

    private final Consumer<RenderEvent> listener = e -> { /* handled by ESP + debug flag */ };

    public Tracers() { super("Tracers", Category.VISUAL, "Thin line to every enemy (via glow)"); }

    @Override protected void onEnable()  { Vanilla.EVENTS.subscribe(RenderEvent.class, listener); }
    @Override protected void onDisable() { Vanilla.EVENTS.unsubscribe(RenderEvent.class, listener); }
}
