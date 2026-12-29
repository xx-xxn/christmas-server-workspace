package dev.lone.itemsadder.api;

import org.bukkit.Location;
import org.bukkit.entity.Entity;

/**
 * Compile-time API shim only. The real classes are supplied by ItemsAdder at runtime.
 * Signatures were inspected from ItemsAdder 4.0.18.
 */
public class CustomEntity {
    public static boolean isInRegistry(String namespacedId) { throw new UnsupportedOperationException("compile-only shim"); }
    public static CustomEntity spawn(String namespacedId, Location location) { throw new UnsupportedOperationException("compile-only shim"); }
    public static CustomEntity byAlreadySpawned(Entity entity) { throw new UnsupportedOperationException("compile-only shim"); }
    public Entity getEntity() { throw new UnsupportedOperationException("compile-only shim"); }
    public void teleport(Location location) { throw new UnsupportedOperationException("compile-only shim"); }
    public boolean hasAnimation(String animation) { throw new UnsupportedOperationException("compile-only shim"); }
    public boolean playAnimation(String animation) { throw new UnsupportedOperationException("compile-only shim"); }
}
