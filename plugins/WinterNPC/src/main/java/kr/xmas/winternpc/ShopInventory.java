package kr.xmas.winternpc;

import dev.lone.itemsadder.api.CustomStack;
import org.bukkit.inventory.ItemStack;
import kr.xmas.winternpc.ShopCatalog.Offer;

final class ShopInventory {
    private ShopInventory() {}

    static ItemStack[] copy(ItemStack[] items) {
        ItemStack[] copied = new ItemStack[items.length];
        for (int i = 0; i < items.length; i++) copied[i] = items[i] == null ? null : items[i].clone();
        return copied;
    }

    static ItemStack sample(Offer offer) {
        if (offer.item() == null) return offer.storedStack();
        CustomStack custom = CustomStack.getInstance(offer.item());
        return custom == null ? null : custom.getItemStack().clone();
    }

    private static boolean matches(ItemStack item, String id, ItemStack sample) {
        if (item == null || item.isEmpty()) return false;
        if (id == null) return item.isSimilar(sample);
        CustomStack custom = CustomStack.byItemStack(item);
        return custom != null && id.equals(custom.getNamespacedID());
    }

    static long count(ItemStack[] items, String id, ItemStack sample) {
        long total = 0;
        for (ItemStack item : items) if (matches(item, id, sample)) total += item.getAmount();
        return total;
    }

    static boolean remove(ItemStack[] items, String id, ItemStack sample, int amount) {
        for (int i = 0; i < items.length && amount > 0; i++) {
            ItemStack item = items[i];
            if (!matches(item, id, sample)) continue;
            int taken = Math.min(item.getAmount(), amount);
            item.setAmount(item.getAmount() - taken);
            amount -= taken;
            if (item.getAmount() == 0) items[i] = null;
        }
        return amount == 0;
    }

    static boolean add(ItemStack[] items, ItemStack template, int amount, int inventoryLimit) {
        int limit = Math.min(template.getMaxStackSize(), inventoryLimit);
        for (ItemStack stack : items) {
            if (amount == 0) return true;
            if (stack == null || !stack.isSimilar(template)) continue;
            int moved = Math.min(amount, Math.max(0, limit - stack.getAmount()));
            stack.setAmount(stack.getAmount() + moved);
            amount -= moved;
        }
        for (int i = 0; i < items.length && amount > 0; i++) {
            if (items[i] != null && !items[i].isEmpty()) continue;
            int moved = Math.min(amount, limit);
            ItemStack added = template.clone();
            added.setAmount(moved);
            items[i] = added;
            amount -= moved;
        }
        return amount == 0;
    }
}
