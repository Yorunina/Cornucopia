package com.bmtultra.cornucopia.handler;


import com.bmtultra.cornucopia.Cornucopia;
import com.bmtultra.cornucopia.init.ModItems;
import com.bmtultra.cornucopia.item.CornucopiaItem;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = Cornucopia.MOD_ID,value = Dist.CLIENT,bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModClientEventHandler
{
    @SubscribeEvent
    public static void propertyOverride(FMLClientSetupEvent event)
    {
        ItemProperties.register(
                ModItems.CORNUCOPIA.get(),
                new ResourceLocation(Cornucopia.MOD_ID, "weight"),
                (stack, level, entity, seed) -> CornucopiaItem.getWeightDisplay(stack)
        );
    }

    @SubscribeEvent
    public static void buildCreativeModeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            event.accept(ModItems.CORNUCOPIA.get());
        }
    }
}
