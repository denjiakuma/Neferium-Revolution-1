package doublee;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;

public class DoubleChantMenu extends GrindstoneMenu {
    private final Level level;
    private final BlockPos pos;

    // The parent gets no block access, so vanilla gives no XP for removed enchantments.
    public DoubleChantMenu(int id, Inventory inventory, Level level, BlockPos pos) {
        super(id, inventory);
        this.level = level;
        this.pos = pos;

        Slot old = slots.get(1);  // second input also takes Neferium Ingots
        Slot second = new Slot(old.container, old.getContainerSlot(), old.x, old.y) {
            @Override
            public boolean mayPlace(ItemStack s) {
                return s.is(Neferium.INGOT) || s.isDamageableItem() || EnchantmentHelper.hasAnyEnchantments(s);
            }
        };
        second.index = 1;
        slots.set(1, second);

        Slot out = slots.get(2);
        Slot result = new Slot(out.container, out.getContainerSlot(), out.x, out.y) {
            @Override
            public boolean mayPlace(ItemStack s) { return false; }

            @Override
            public void onTake(Player player, ItemStack taken) {
                ItemStack extra = getSlot(1).getItem();
                ItemStack left = ItemStack.EMPTY;
                if (extra.is(Neferium.INGOT) && extra.getCount() > 2) left = extra.copyWithCount(extra.getCount() - 2);
                getSlot(0).set(ItemStack.EMPTY);
                getSlot(1).set(left);
            }
        };
        result.index = 2;
        slots.set(2, result);
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (container != getSlot(0).container) return;
        getSlot(2).set(merge(getSlot(0).getItem(), getSlot(1).getItem()));
        broadcastChanges();
    }

    // +1 to every enchantment that is already X or higher, up to CLV (155).
    private static ItemStack ascend(ItemStack gear, ItemStack ingots) {
        if (!Neferium.isGear(gear) || ingots.getCount() < 2) return ItemStack.EMPTY;
        ItemEnchantments current = EnchantmentHelper.getEnchantmentsForCrafting(gear);
        ItemEnchantments.Mutable raised = new ItemEnchantments.Mutable(current);
        boolean changed = false;
        for (Object2IntMap.Entry<Holder<Enchantment>> e : current.entrySet()) {
            if (e.getIntValue() >= 10 && e.getIntValue() < 155) {
                raised.set(e.getKey(), e.getIntValue() + 1);
                changed = true;
            }
        }
        if (!changed) return ItemStack.EMPTY;
        ItemStack result = gear.copy();
        EnchantmentHelper.setEnchantments(result, raised.toImmutable());
        return result;
    }

    private static ItemStack merge(ItemStack a, ItemStack b) {
        if (b.is(Neferium.INGOT)) return ascend(a, b);
        if (a.isEmpty() || b.isEmpty() || !a.is(b.getItem()) || a.getCount() != 1 || b.getCount() != 1)
            return ItemStack.EMPTY;
        ItemEnchantments first = EnchantmentHelper.getEnchantmentsForCrafting(a);
        ItemEnchantments second = EnchantmentHelper.getEnchantmentsForCrafting(b);
        if (first.isEmpty() || second.isEmpty()) return ItemStack.EMPTY;

        ItemEnchantments.Mutable merged = new ItemEnchantments.Mutable(first);
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : second.entrySet()) {
            int x = merged.getLevel(entry.getKey());
            int y = entry.getIntValue();
            boolean up = x == y && x < 10 && entry.getKey().value().getMaxLevel() > 1;
            merged.set(entry.getKey(), up ? x + 1 : Math.max(x, y));
        }
        ItemStack result = a.copy();
        EnchantmentHelper.setEnchantments(result, merged.toImmutable());
        return result;
    }

    @Override
    public boolean stillValid(Player player) {
        return level.getBlockState(pos).getBlock() instanceof DoubleEBlock
            && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        clearContainer(player, getSlot(0).container);  // give unused inputs back
    }
}
