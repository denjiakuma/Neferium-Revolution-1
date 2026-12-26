package doublee;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.GenerationStep;

public class Neferium {
    public static Item INGOT;

    static Identifier id(String name) { return Identifier.fromNamespaceAndPath("doublee", name); }

    static Item item(String name, java.util.function.Function<Item.Properties, Item> make) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
        Item item = Registry.register(BuiltInRegistries.ITEM, key, make.apply(new Item.Properties().setId(key)));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS).register(e -> e.accept(item));
        return item;
    }

    static void gear(String name, java.util.function.Function<Item.Properties, Item> make) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("neferium", 1);
        item(name, p -> make.apply(p.fireResistant().rarity(Rarity.EPIC)
            .component(DataComponents.CUSTOM_DATA, CustomData.of(tag))));
    }

    static void armor(String name, ArmorType type, EquipmentSlot slot) {
        gear(name, p -> new Item(p.humanoidArmor(ArmorMaterials.NETHERITE, type)
            .component(DataComponents.EQUIPPABLE, Equippable.builder(slot)
                .setAsset(ResourceKey.create(EquipmentAssets.ROOT_ID, id("neferium")))
                .setEquipSound(SoundEvents.ARMOR_EQUIP_NETHERITE).build())));
    }

    public static void register() {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id("nefarium_ore"));
        Block ore = Registry.register(BuiltInRegistries.BLOCK, key,
            new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.ANCIENT_DEBRIS).setId(key)));
        item("nefarium_ore", p -> new BlockItem(ore, p.useBlockDescriptionPrefix()));
        INGOT = item("neferium_ingot", p -> new Item(p.fireResistant()));
        item("neferium_upgrade_smithing_template", p -> new Item(p));

        ToolMaterial metal = ToolMaterial.NETHERITE;
        gear("neferium_sword", p -> new Item(p.sword(metal, 3.0f, -2.4f)));
        gear("neferium_pickaxe", p -> new Item(p.pickaxe(metal, 1.0f, -2.8f)));
        gear("neferium_axe", p -> new AxeItem(metal, 5.0f, -3.0f, p));
        gear("neferium_shovel", p -> new ShovelItem(metal, 1.5f, -3.0f, p));
        gear("neferium_hoe", p -> new HoeItem(metal, -4.0f, 0.0f, p));
        armor("neferium_helmet", ArmorType.HELMET, EquipmentSlot.HEAD);
        armor("neferium_chestplate", ArmorType.CHESTPLATE, EquipmentSlot.CHEST);
        armor("neferium_leggings", ArmorType.LEGGINGS, EquipmentSlot.LEGS);
        armor("neferium_boots", ArmorType.BOOTS, EquipmentSlot.FEET);

        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_ORES,
            ResourceKey.create(Registries.PLACED_FEATURE, id("nefarium_ore")));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 5 != 0) return;
            for (ServerPlayer player : server.getPlayerList().getPlayers())
                for (int i = 0; i < player.getInventory().getContainerSize(); i++)
                    update(player.getInventory().getItem(i));
        });
    }

    public static boolean isGear(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().contains("neferium");
    }

    // Stats are always worked out from the plain netherite values, so they never stack up twice.
    static void update(ItemStack stack) {
        if (!isGear(stack)) return;
        int sharpness = 0, protection = 0, unbreaking = 0;
        for (Object2IntMap.Entry<Holder<Enchantment>> e : EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet()) {
            if (e.getKey().is(Enchantments.SHARPNESS)) sharpness = e.getIntValue();
            if (e.getKey().is(Enchantments.PROTECTION)) protection = e.getIntValue();
            if (e.getKey().is(Enchantments.UNBREAKING)) unbreaking = e.getIntValue();
        }
        Integer durability = stack.getItem().components().get(DataComponents.MAX_DAMAGE);
        if (durability != null) {
            int max = durability * Math.max(1, 2 * unbreaking);
            if (stack.getMaxDamage() != max) stack.set(DataComponents.MAX_DAMAGE, max);
        }
        ItemAttributeModifiers base = stack.getItem().components()
            .getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
        for (ItemAttributeModifiers.Entry entry : base.modifiers()) {
            AttributeModifier m = entry.modifier();
            double amount = m.amount();
            if (entry.attribute().equals(Attributes.ATTACK_DAMAGE))
                amount = (amount + 1) * Math.max(1, 2 * sharpness) - 1;  // +1 is the player's own damage
            else if (entry.attribute().equals(Attributes.ARMOR) || entry.attribute().equals(Attributes.ARMOR_TOUGHNESS)
                    || entry.attribute().equals(Attributes.KNOCKBACK_RESISTANCE))
                amount *= Math.max(1, 2 * protection);
            builder.add(entry.attribute(), new AttributeModifier(m.id(), amount, m.operation()), entry.slot());
        }
        ItemAttributeModifiers result = builder.build();
        if (!result.equals(stack.get(DataComponents.ATTRIBUTE_MODIFIERS)))
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, result);
    }
}
