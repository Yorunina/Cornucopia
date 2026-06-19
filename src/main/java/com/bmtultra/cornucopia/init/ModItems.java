package com.bmtultra.cornucopia.init;


import com.bmtultra.cornucopia.Cornucopia;
import com.bmtultra.cornucopia.item.CornucopiaItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems
{
    public static final DeferredRegister<Item> REGISTER = DeferredRegister.create(ForgeRegistries.ITEMS, Cornucopia.MOD_ID);
    // 物品在注册的时候添加了一个数据组件
    public static final RegistryObject<Item> CORNUCOPIA = REGISTER.register("cornucopia", () -> new CornucopiaItem(new Item
                    .Properties()
                    .stacksTo(1)
            )
    );
}
