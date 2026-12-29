package dev.lone.itemsadder.api.Events;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Compile-time API shim only. The real event is supplied by ItemsAdder at runtime.
 * Constructors and handler methods were inspected from ItemsAdder 4.0.18.
 */
public class ItemsAdderLoadDataEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    public ItemsAdderLoadDataEvent(boolean skipRecipes) { }
    public ItemsAdderLoadDataEvent(boolean skipRecipes, boolean ignored) { }
    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
