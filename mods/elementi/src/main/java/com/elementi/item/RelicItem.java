package com.elementi.item;

import com.elementi.element.Element;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** What is left of an element nobody has: whoever carries it can do that element's action. */
public class RelicItem extends Item {
    public final Element element;

    public RelicItem(Element element, Properties properties) {
        super(properties);
        this.element = element;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.elementi.reliquia_" + this.element.id).withColor(this.element.text);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
