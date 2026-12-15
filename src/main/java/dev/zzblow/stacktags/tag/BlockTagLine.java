package dev.zzblow.stacktags.tag;

import dev.zzblow.stacktags.StackTagsPlugin;
import dev.zzblow.stacktags.config.LineConfig;
import org.bukkit.entity.BlockDisplay;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class BlockTagLine extends TagLine<BlockDisplay> {

    BlockTagLine(StackTagsPlugin plugin, LineConfig cfg) {
        super(plugin, cfg);
    }

    @Override
    protected Class<BlockDisplay> entityClass() {
        return BlockDisplay.class;
    }

    @Override
    protected void configure(BlockDisplay d) {
        d.setBlock(cfg.blockData);
    }

    /** Block models start at a corner. Shift by the rotated half-size so the block spins around its centre. */
    @Override
    protected void adjustTranslation(Vector3f translation, Quaternionf rotation, float sx, float sz) {
        Vector3f corner = new Vector3f(-sx * 0.5f, 0f, -sz * 0.5f);
        rotation.transform(corner);
        translation.add(corner);
    }
}
