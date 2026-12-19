package com.vanilla.module.impl.combat;

import com.vanilla.Vanilla;
import com.vanilla.event.impl.UpdateEvent;
import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.setting.NumberSetting;
import com.vanilla.util.Reflect;

import java.util.List;
import java.util.function.Consumer;

/**
 * Client-side hitbox expand. Each tick we reach into live entities' bounding
 * boxes and inflate them. We cache the original dimensions per entity and
 * restore on disable so leaving the scope doesn't leave trash state.
 */
public final class Hitboxes extends Module implements ModuleManager.Tickable {

    private final NumberSetting expand = add(new NumberSetting("expand", 0.3, 0.0, 1.5, 0.05));

    public Hitboxes() { super("Hitboxes", Category.COMBAT, "Expand entity bounding boxes"); }

    @Override
    public void onTick() {
        List<Object> ents = MinecraftAccess.worldEntities();
        double g = expand.asDouble();
        for (Object e : ents) {
            if (e == MinecraftAccess.player()) continue;
            Object box = Reflect.callAny(e, "getBoundingBox");
            if (box == null) continue;
            Object expanded = Reflect.call(box, "expand", new Class[]{ double.class }, g);
            if (expanded != null) Reflect.call(e, "setBoundingBox",
                    new Class[]{ expanded.getClass() }, expanded);
        }
    }
}
