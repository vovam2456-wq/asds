package com.example.whisper.item;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModItems {

    public static final Item RULES_BOOK = Registry.register(
            Registries.ITEM,
            new Identifier("whisper", "rules_book"),
            new RulesBookItem(new Item.Settings().maxCount(1)));

    private ModItems() {}

    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.add(RULES_BOOK));
    }
}
