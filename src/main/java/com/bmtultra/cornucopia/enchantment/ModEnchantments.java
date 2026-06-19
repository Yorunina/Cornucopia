package com.bmtultra.cornucopia.enchantment;

import com.bmtultra.cornucopia.Cornucopia;
import com.bmtultra.cornucopia.item.CornucopiaItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEnchantments {

    public static final DeferredRegister<Enchantment> REGISTER = DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, Cornucopia.MOD_ID);

    public static final EnchantmentCategory CORNUCOPIA_CATEGORY = EnchantmentCategory.create("cornucopia", item -> item instanceof CornucopiaItem);

    public static final RegistryObject<Enchantment> QUICK_EAT = REGISTER.register("quick_eat",
            () -> new QuickEatEnchantment(Enchantment.Rarity.UNCOMMON, CORNUCOPIA_CATEGORY, EquipmentSlot.MAINHAND));

    public static final RegistryObject<Enchantment> DEEP_POCKETS = REGISTER.register("deep_pockets",
            () -> new DeepPocketsEnchantment(Enchantment.Rarity.RARE, CORNUCOPIA_CATEGORY, EquipmentSlot.MAINHAND));
}
