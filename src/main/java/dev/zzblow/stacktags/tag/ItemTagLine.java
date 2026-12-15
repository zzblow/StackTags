package dev.zzblow.stacktags.tag;

import dev.zzblow.stacktags.StackTagsPlugin;
import dev.zzblow.stacktags.config.LineConfig;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;

final class ItemTagLine extends TagLine<ItemDisplay> {

    ItemTagLine(StackTagsPlugin plugin, LineConfig cfg) {
        super(plugin, cfg);
    }

    @Override
    protected Class<ItemDisplay> entityClass() {
        return ItemDisplay.class;
    }

    @Override
    protected void configure(ItemDisplay d) {
        d.setItemStack(new ItemStack(cfg.material));
        d.setItemDisplayTransform(cfg.itemTransform);
    }
}
